# Integração do app NFC (iPhone) com o back-end — guia para o André

O app passa a ser a "porta" do evento: o monitor entra com a conta dele, escolhe a sessão em que está
trabalhando e aproxima o cartão de cada aluno. O back-end responde na hora se a entrada foi registrada,
se a pessoa já tinha passado, se não está inscrita, se a sala está lotada etc. O app só mostra o resultado
com a cor que vem pronta na resposta.

Referência completa da API: [api-sprint4.md](api-sprint4.md), seção 4.

## 1. Fluxo das telas

```
Login (e-mail + senha do monitor)
   └─► Sessões de hoje  (GET /api/assistente/sessoes)
          └─► Leitura  (aproxima o cartão → POST /api/assistente/sessoes/{id}/presencas)
                 ├─ VERDE    presença registrada / saída registrada
                 ├─ AMARELO  já tinha passado / está na fila
                 └─ VERMELHO não inscrito, RA sem conta, sala lotada, porta fechada
                        └─ se "podeRegistrarExtra": botão "Registrar como extra"
                           (RA sem conta: pede o nome completo) → POST .../extras
                        └─ se "podeInscrever": botão "Inscrever agora" → POST .../inscricoes
```

Contas de teste: qualquer usuário com papel ASSISTENTE ou ORGANIZADOR. Participante recebe `403`.

## 2. Endereço da API

- Produção: `https://<serviço>.onrender.com` (o mesmo endereço do sistema; o Henrique passa o link).
- Local (simulador): `http://localhost:8080`. No iPhone físico, use o IP do computador na rede
  (ex.: `http://192.168.0.10:8080`) e libere HTTP local no `Info.plist` (só para desenvolvimento):

```xml
<key>NSAppTransportSecurity</key>
<dict>
    <key>NSAllowsLocalNetworking</key>
    <true/>
</dict>
```

O Render grátis "dorme": a primeira chamada depois de um tempo parado pode levar uns 50 segundos.
Use `timeoutInterval` de 60 s no login e mostre "Conectando ao servidor…".

## 3. Contratos usados pelo app

### Login — `POST /api/auth/login`
```json
{ "email": "monitor@auditorio.local", "senha": "…" }
```
```json
{ "token": "eyJ…", "usuario": { "id": 3, "nome": "Carla", "papel": "ASSISTENTE", "...": "…" } }
```
Guarde o `token` no Keychain e mande em todas as chamadas: `Authorization: Bearer <token>`.
O token vale 8 horas. `401` em qualquer chamada = token vencido → volte para o login.

### Sessões — `GET /api/assistente/sessoes`
Lista do dia. Mostre título, horário, espaço, `situacao` e os contadores (`presentes`, `vagasRestantes`).
`portaAberta = false` → a leitura vai responder `FORA_DO_HORARIO` (a porta abre 30 min antes do início).

### Leitura — `POST /api/assistente/sessoes/{sessaoId}/presencas`
```json
{ "ra": "32145678", "tipo": "ENTRADA", "metodo": "CARTAO" }
```
Resposta (sempre 200):
```json
{ "resultado": "PRESENCA_REGISTRADA", "cor": "VERDE", "mensagem": "Presença registrada: Ana Souza.",
  "inscricaoId": 341, "nome": "Ana Souza", "ra": "32145678", "ead": false, "status": "CONFIRMADA",
  "modo": "PRESENCIAL", "extra": false, "entradaEm": "2026-11-23T21:48:03Z", "saidaEm": null,
  "metodo": "CARTAO", "posicaoFila": null, "podeRegistrarExtra": false, "podeInscrever": false,
  "vagasRestantes": 8 }
```
Use `cor` para o fundo da tela e `mensagem` como texto principal. `400` = RA com formato errado
(o cartão não tem 8 dígitos).

Para a saída (opcional, um seletor "Entrada / Saída" na tela): `"tipo": "SAIDA"`.

### Extra — `POST /api/assistente/sessoes/{sessaoId}/extras`
```json
{ "ra": "32145678", "nome": "Nome Completo (só se o RA não tiver conta)", "metodo": "CARTAO" }
```
Responde 201 no mesmo formato da leitura (já registra a entrada).

### Inscrever na hora — `POST /api/assistente/sessoes/{sessaoId}/inscricoes`
```json
{ "ra": "32145678" }
```
Antes do início: confirmada (com entrada) ou fila (`NA_FILA`).

## 4. Código Swift

Os arquivos abaixo substituem o `APIClient.swift` e acrescentam modelos e telas. Eles usam `async/await`
(iOS 15+). O `NFCManager` atual continua sendo usado para ler o cartão.

### Model/Porta.swift
```swift
import Foundation

struct LoginResposta: Decodable {
    let token: String
    let usuario: UsuarioResumo
}

struct UsuarioResumo: Decodable {
    let id: Int64
    let nome: String
    let papel: String
}

struct SessaoPorta: Decodable, Identifiable {
    var id: Int64 { sessaoId }
    let sessaoId: Int64
    let titulo: String
    let eventoTitulo: String
    let horaInicio: String
    let horaFim: String
    let espacoNome: String?
    let vagas: Int
    let vagasRestantes: Int64
    let presentes: Int64
    let situacao: String
    let portaAberta: Bool
}

struct ResultadoPorta: Decodable {
    let resultado: String
    let cor: String            // VERDE | AMARELO | VERMELHO
    let mensagem: String
    let inscricaoId: Int64?
    let nome: String?
    let ra: String?
    let ead: Bool
    let extra: Bool
    let posicaoFila: Int?
    let podeRegistrarExtra: Bool
    let podeInscrever: Bool
    let vagasRestantes: Int64
}

struct ErroApi: Decodable, Error {
    let status: Int
    let mensagem: String
}
```

### Service/APIClient.swift
```swift
import Foundation

enum ApiErro: LocalizedError {
    case naoAutenticado
    case servidor(String)
    case rede(String)

    var errorDescription: String? {
        switch self {
        case .naoAutenticado: return "Sua sessão expirou. Entre de novo."
        case .servidor(let m): return m
        case .rede(let m): return "Sem conexão com o servidor (\(m))."
        }
    }
}

final class APIClient {
    static let shared = APIClient()
    private init() {}

    /// Troque pelo endereço do Render (ou o IP do computador em desenvolvimento).
    var baseURL = URL(string: "https://SEU-SERVICO.onrender.com")!
    var token: String?

    private let decoder = JSONDecoder()

    // MARK: - Chamadas

    func login(email: String, senha: String) async throws -> LoginResposta {
        let r: LoginResposta = try await enviar("POST", "/api/auth/login",
                                                corpo: ["email": email, "senha": senha], autenticado: false)
        token = r.token
        return r
    }

    func sessoesDoDia() async throws -> [SessaoPorta] {
        try await enviar("GET", "/api/assistente/sessoes")
    }

    /// Leitura do cartão (ou RA digitado).
    func registrarPresenca(sessaoId: Int64, ra: String, saida: Bool = false, cartao: Bool = true) async throws -> ResultadoPorta {
        try await enviar("POST", "/api/assistente/sessoes/\(sessaoId)/presencas",
                         corpo: ["ra": ra, "tipo": saida ? "SAIDA" : "ENTRADA", "metodo": cartao ? "CARTAO" : "MANUAL"])
    }

    /// Extra (depois do início, com vaga). nome só é exigido quando o RA não tem conta.
    func registrarExtra(sessaoId: Int64, ra: String, nome: String?) async throws -> ResultadoPorta {
        var corpo: [String: String] = ["ra": ra, "metodo": "CARTAO"]
        if let nome, !nome.isEmpty { corpo["nome"] = nome }
        return try await enviar("POST", "/api/assistente/sessoes/\(sessaoId)/extras", corpo: corpo)
    }

    /// Antes do início: inscreve na hora (confirmada ou fila).
    func inscreverNaPorta(sessaoId: Int64, ra: String) async throws -> ResultadoPorta {
        try await enviar("POST", "/api/assistente/sessoes/\(sessaoId)/inscricoes", corpo: ["ra": ra])
    }

    // MARK: - Base

    private func enviar<T: Decodable>(_ metodo: String, _ caminho: String,
                                      corpo: [String: String]? = nil,
                                      autenticado: Bool = true) async throws -> T {
        var req = URLRequest(url: baseURL.appendingPathComponent(caminho))
        req.httpMethod = metodo
        req.timeoutInterval = 60 // o Render grátis pode estar "acordando"
        req.setValue("application/json", forHTTPHeaderField: "Accept")
        if let corpo {
            req.setValue("application/json", forHTTPHeaderField: "Content-Type")
            req.httpBody = try JSONSerialization.data(withJSONObject: corpo)
        }
        if autenticado, let token {
            req.setValue("Bearer \(token)", forHTTPHeaderField: "Authorization")
        }
        let (dados, resposta): (Data, URLResponse)
        do {
            (dados, resposta) = try await URLSession.shared.data(for: req)
        } catch {
            throw ApiErro.rede(error.localizedDescription)
        }
        let status = (resposta as? HTTPURLResponse)?.statusCode ?? 0
        if status == 401 { throw ApiErro.naoAutenticado }
        guard (200...299).contains(status) else {
            let msg = (try? decoder.decode(ErroApi.self, from: dados).mensagem) ?? "Erro \(status)"
            throw ApiErro.servidor(msg)
        }
        return try decoder.decode(T.self, from: dados)
    }
}
```

Guarde o token no Keychain se quiser manter o login entre aberturas do app (com o `token` só em memória, o
monitor faz login a cada abertura, o que também é aceitável).

### ViewModel/PortaViewModel.swift
```swift
import Foundation
import Combine

@MainActor
final class PortaViewModel: ObservableObject {
    @Published var sessoes: [SessaoPorta] = []
    @Published var sessaoAtual: SessaoPorta?
    @Published var ultimo: ResultadoPorta?
    @Published var ultimoRA: String?
    @Published var erro: String?
    @Published var carregando = false
    @Published var modoSaida = false

    let nfc = NFCViewModel()
    private var cancellables = Set<AnyCancellable>()

    init() {
        // Cada cartão lido vira uma chamada à API.
        nfc.$student
            .compactMap { $0 }
            .sink { [weak self] aluno in
                Task { await self?.ler(ra: aluno.ra, cartao: true) }
            }
            .store(in: &cancellables)
    }

    func carregarSessoes() async {
        carregando = true
        defer { carregando = false }
        do { sessoes = try await APIClient.shared.sessoesDoDia() }
        catch { erro = error.localizedDescription }
    }

    func ler(ra: String, cartao: Bool) async {
        guard let sessao = sessaoAtual else { return }
        ultimoRA = ra
        do {
            ultimo = try await APIClient.shared.registrarPresenca(sessaoId: sessao.sessaoId, ra: ra,
                                                                 saida: modoSaida, cartao: cartao)
        } catch { erro = error.localizedDescription }
    }

    func registrarExtra(nome: String?) async {
        guard let sessao = sessaoAtual, let ra = ultimoRA else { return }
        do { ultimo = try await APIClient.shared.registrarExtra(sessaoId: sessao.sessaoId, ra: ra, nome: nome) }
        catch { erro = error.localizedDescription }
    }

    func inscreverAgora() async {
        guard let sessao = sessaoAtual, let ra = ultimoRA else { return }
        do { ultimo = try await APIClient.shared.inscreverNaPorta(sessaoId: sessao.sessaoId, ra: ra) }
        catch { erro = error.localizedDescription }
    }
}
```

### View/LeituraView.swift (resumo da tela principal)
```swift
import SwiftUI

struct LeituraView: View {
    @ObservedObject var vm: PortaViewModel
    @State private var nomeExtra = ""
    @State private var raDigitado = ""

    var body: some View {
        VStack(spacing: 16) {
            Text(vm.sessaoAtual?.titulo ?? "").font(.headline)
            Picker("", selection: $vm.modoSaida) {
                Text("Entrada").tag(false)
                Text("Saída").tag(true)
            }.pickerStyle(.segmented)

            if let r = vm.ultimo {
                VStack(spacing: 8) {
                    Text(r.mensagem).font(.title3).multilineTextAlignment(.center)
                    if let nome = r.nome { Text(nome).font(.title2).bold() }
                    if r.ead { Text("Aluno EaD").font(.caption) }
                }
                .frame(maxWidth: .infinity, minHeight: 160)
                .background(cor(r.cor))
                .foregroundColor(.white)
                .cornerRadius(16)

                if r.podeRegistrarExtra {
                    if r.resultado == "RA_NAO_CADASTRADO" {
                        TextField("Nome completo", text: $nomeExtra).textFieldStyle(.roundedBorder)
                    }
                    Button("Registrar como extra") { Task { await vm.registrarExtra(nome: nomeExtra) } }
                        .buttonStyle(.borderedProminent)
                }
                if r.podeInscrever {
                    Button("Inscrever agora") { Task { await vm.inscreverAgora() } }
                        .buttonStyle(.borderedProminent)
                }
            }

            Button("Ler cartão") { vm.nfc.startScan() }
                .buttonStyle(.borderedProminent)
                .font(.title2)

            HStack {
                TextField("Ou digite o RA", text: $raDigitado).keyboardType(.numberPad).textFieldStyle(.roundedBorder)
                Button("Enviar") { Task { await vm.ler(ra: raDigitado, cartao: false); raDigitado = "" } }
            }
        }
        .padding()
    }

    private func cor(_ nome: String) -> Color {
        switch nome {
        case "VERDE": return .green
        case "AMARELO": return .orange
        default: return .red
        }
    }
}
```

A tela de login (`TextField` e-mail, `SecureField` senha, botão que chama `APIClient.shared.login`) e a lista de
sessões (`List(vm.sessoes)` que define `vm.sessaoAtual` e abre a `LeituraView`) seguem o mesmo padrão.

## 5. Ajustes no NFCManager

1. **Idioma do registro de texto.** Hoje o código pula sempre 3 bytes (`payload.advanced(by: 3)`), o que só funciona
   se o idioma gravado tiver 2 letras ("en"). O jeito certo é ler o tamanho no primeiro byte:
   ```swift
   let status = payload[0]
   let tamanhoIdioma = Int(status & 0x3F)
   let texto = payload.subdata(in: (1 + tamanhoIdioma)..<payload.count)
   ```
2. **Ler vários cartões seguidos.** Com `invalidateAfterFirstRead: true` o monitor toca no botão a cada aluno.
   Para fila de porta, dá para abrir a sessão com `invalidateAfterFirstRead: false` (ela fica ativa por até 60 s)
   e, a cada `didDetectNDEFs`, publicar o RA e chamar `session.alertMessage = "Lido! Próximo cartão…"`.
3. **Só dígitos.** O back-end aceita "1234-5678" e guarda "12345678", mas é melhor limpar no app
   (`ra.filter(\.isNumber)`) e avisar se não tiver 8 dígitos antes de chamar a API.
4. O nome gravado no cartão não é usado pela API (o nome vem do cadastro). Ele pode servir só de pré-preenchimento
   no campo "Nome completo" quando o RA não tem conta.

## 6. Testar sem cartão

- No simulador: variável de ambiente `SIMULATE_NFC=1` (o RA simulado é `12345678`).
- O Henrique cadastra no banco de teste um aluno com esse RA inscrito numa sessão de hoje, e uma sessão sem esse
  aluno, para testar o verde e o vermelho.
- Também dá para testar a API sem o app, pelo navegador/Postman, com os mesmos JSONs acima.
