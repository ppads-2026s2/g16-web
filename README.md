# Auditório Inteligente

Sistema de gestão de espaços, eventos e sessões da FCI (Faculdade de Computação e Informática).

**Sprint 2:** cadastro de Campus/Prédio/Espaço/Evento/Sessão, com gerenciamento de conflito de uso do espaço físico.

**Entrega atual (Sprint 3):** o aluno encontra atividades e reserva a vaga.
- Login com e-mail e senha ou **conta Microsoft**, e permissões por papel (organizador, assistente, participante)
- **Catálogo** de eventos e sessões com filtros (evento, tipo, formato, datas, busca, só com vagas)
- **Inscrição e cancelamento por sessão**, com controle de capacidade e sem inscrição duplicada
- **Fila de espera** com promoção automática, avisada por notificação no sistema e **e-mail**
- **Minhas inscrições** (atual, inscrito, já participei, canceladas)
- **Gestão das inscrições** por evento e sessão (dashboard, lista de inscritos, cancelamento)
- **Porta do evento**: o assistente registra "extras" pelo celular quando sobra vaga depois do início

Configuração (Brevo, Microsoft, `JWT_SECRET`): `docs/configuracao-sprint3.md`. Logins dos organizadores: mesmo documento, item 1.

Este README é o guia de onboarding técnico do grupo — leia antes de mexer no backend.

---

## 1. Pré-requisitos (versões usadas e testadas)

| Ferramenta | Versão usada nesta entrega | Onde baixar |
|---|---|---|
| **JDK** | 21 (também funciona com 17+, o projeto só exige 17 mínimo) | [Eclipse Temurin](https://adoptium.net/temurin/releases/) |
| **Maven** | 3.9.16 | [maven.apache.org](https://maven.apache.org/download.cgi) |
| **VS Code** | qualquer versão recente | [code.visualstudio.com](https://code.visualstudio.com/) |
| **Extensões VS Code** | "Extension Pack for Java" + "Spring Boot Extension Pack" | Aba Extensions do VS Code |
| **Docker Desktop** | só necessário pra rodar o teste de integração `SessaoRepositoryIT` (opcional para o dia a dia) | [docker.com](https://www.docker.com/products/docker-desktop/) |

---

## 2. Instalando o ambiente do zero

### 2.1 Instalar o JDK
- **Windows:** baixe o instalador do Temurin 17 ou 21 e siga o assistente.
- Confirme com `java -version` num terminal **novo**.

### 2.2 Instalar o Maven
1. Baixe o "Binary zip archive" (Windows) ou "Binary tar.gz archive" (Mac/Linux) em maven.apache.org.
2. Extraia num local sem espaço/acento no caminho (ex.: `C:\Program Files\Apache\maven`).
   - **Atenção:** o zip do Maven normalmente cria uma subpasta com o nome da versão dentro da pasta de destino (ex.: `...\maven\apache-maven-3.9.16\bin`). Confirme o caminho real do `bin` antes do próximo passo.
3. Adicione a pasta `bin` do Maven na variável de ambiente `Path`:
   - Windows: menu Iniciar → "Editar as variáveis de ambiente do sistema" → "Variáveis de Ambiente" → em **Variáveis do usuário**, edite `Path` → **Novo** → cole o caminho até e incluindo `\bin`.
   - **Importante:** feche **todas** as janelas de terminal (e o VS Code inteiro, se estiver aberto) depois de mudar o `Path` — programas já abertos não enxergam a mudança.
4. Confirme com `mvn -v` num terminal novo. Deve aparecer `Apache Maven 3.9.16` e a versão do Java.

### 2.3 Abrir o projeto
1. `File → Open Folder` no VS Code, aponte para a pasta **`backend`** (não a raiz do repositório).
2. Espere o VS Code indexar (ícone de carregamento no canto inferior direito).
3. Abra um terminal integrado (`` Ctrl+` ``) e rode:
   ```bash
   mvn clean compile
   ```
   Deve terminar com `BUILD SUCCESS`.

---

## 3. Configuração do banco (Supabase)

O banco já está criado e com o schema aplicado (ver `backend/src/main/resources/db/migration/V1__schema_inicial.sql`). Você só precisa da connection string pra conectar sua instância local nele.

### 3.1 Pegando a connection string certa
No painel do Supabase: **Project Settings → Database → Connection string → aba JDBC → Session pooler** (não use "Direct connection" nem "Transaction pooler" — ver seção 6 "Problemas comuns" pra entender por quê).

Vai aparecer algo assim:
```
host: aws-0-<sua-região>.pooler.supabase.com
user: postgres.<referência-do-projeto>
```
**A região varia por projeto** — não copie de exemplos prontos, sempre confira a região exibida na sua própria tela do Supabase.

### 3.2 Rodando localmente com essas credenciais

**PowerShell (Windows):**
```powershell
$env:DB_URL="jdbc:postgresql://aws-0-<sua-regiao>.pooler.supabase.com:5432/postgres?sslmode=require"
$env:DB_USERNAME="postgres.<referencia-do-projeto>"
$env:DB_PASSWORD="a-senha-do-banco"
mvn spring-boot:run
```

**bash/zsh (Mac/Linux):**
```bash
export DB_URL="jdbc:postgresql://aws-0-<sua-regiao>.pooler.supabase.com:5432/postgres?sslmode=require"
export DB_USERNAME="postgres.<referencia-do-projeto>"
export DB_PASSWORD="a-senha-do-banco"
mvn spring-boot:run
```

Se aparecer `Started AuditorioInteligenteApplication` no final do log, a aplicação subiu e conectou no banco. A API fica em `http://localhost:8080`.

⚠️ **Nunca commite suas credenciais reais** em nenhum arquivo do repositório.

---

## 4. Testando a API

**PowerShell** (não use `curl` puro — no Windows ele é um apelido de `Invoke-WebRequest` com sintaxe diferente do curl de Linux):
```powershell
Invoke-RestMethod http://localhost:8080/api/eventos

Invoke-RestMethod -Uri "http://localhost:8080/api/campi" -Method Post -ContentType "application/json" -Body '{"nome":"Campus Higienopolis","cidade":"Sao Paulo"}'
```

**bash/zsh (Mac/Linux):**
```bash
curl http://localhost:8080/api/eventos

curl -X POST http://localhost:8080/api/campi -H "Content-Type: application/json" -d '{"nome":"Campus Higienopolis","cidade":"Sao Paulo"}'
```

### Testando o front novo localmente

O front novo (em desenvolvimento, fora deste repositório) usa esta mesma API. Para servi-lo pelo próprio Spring Boot em `http://localhost:8080`, sem copiar arquivos a cada mudança, aponte a pasta dele antes do `mvn spring-boot:run`:

```powershell
$env:SPRING_WEB_RESOURCES_STATICLOCATIONS="file:C:/Dev/frontend/app/,classpath:/static/"
```

A pasta do front novo vem primeiro, então o `index.html` dele vence o antigo. O que não existir lá (como `/demo-concorrencia.html`) continua vindo de `static/`. Sem a variável, o sistema serve o front antigo, como sempre.

### Rodando os testes automatizados

```bash
mvn test
```
Roda os testes unitários (`SessaoServiceTest`, `InscricaoServiceTest`, `UsuarioServiceTest`, `ImagemServiceTest`, `OrganizadorServiceTest`, `EspacoDisponibilidadeTest`) — não precisa de banco nem Docker, usa mocks.

```bash
mvn verify
```
Também roda os testes de integração (`SessaoRepositoryIT`, `InscricaoConcorrenciaIT` — 10 pessoas disputando 3 vagas ao mesmo tempo — e `FrontNovoIT`, que confere a V4 e a consulta de locais livres), que sobem um Postgres real via Testcontainers — **precisa do Docker Desktop instalado e aberto** na sua máquina. Se não tiver Docker, pule esse comando (não é obrigatório para o dia a dia, só uma segunda camada de confiança).

---

## 5. O que estudar no código (por ordem de importância)

| Arquivo | Por quê estudar |
|---|---|
| `docs/arquitetura.md` | Visão geral das decisões técnicas — leia primeiro. |
| `docs/modelo-dominio.md` | Entender os conceitos (Evento vs Sessão vs Espaço) antes de mexer no código. |
| `model/Sessao.java` | Onde vive a lógica de período (`sobrepoeCom`, `jaComecou`) usada na regra de conflito. |
| `service/SessaoService.java` | **O coração da regra de negócio principal** (RN01 — conflito de horário/espaço). Camada 1 de defesa. |
| `db/migration/V1__schema_inicial.sql` | A `EXCLUDE CONSTRAINT` (`excl_sessao_conflito_espaco`) — camada 2 de defesa, direto no banco. |
| `service/EventoService.java` | Regra de exclusão/cancelamento de evento (bloqueia se sessão já começou; cancela com motivo se tem sessão; exclui se não tem nenhuma). |
| `service/EspacoService.java` | Validações condicionais (Físico precisa de prédio+capacidade; Online precisa de plataforma) e cálculo do status "Ocupado" em tempo real. |
| `controller/*.java` | Os endpoints REST — mapeamento simples de HTTP para as services. |
| `controller/ApiExceptionHandler.java` | Como os erros de negócio viram respostas HTTP (409, 404, 400). |
| `test/.../SessaoServiceTest.java` | Os cenários de teste da regra de conflito — bom pra entender casos de borda (sessões adjacentes, sessão de 2 dias, etc.). |
| **Sprint 3** | |
| `docs/diagrama-de-classes.md` | As classes novas e o ciclo de vida da inscrição, em diagrama. |
| `service/InscricaoService.java` | **O coração da Sprint 3**: capacidade, fila de espera, promoção, cancelamento, extras. Note o `travarSessao` antes de contar as vagas. |
| `db/migration/V3__usuarios_e_inscricoes.sql` | Tabelas novas e os índices que impedem inscrição duplicada direto no banco. |
| `security/SecurityConfig.java` | Quem pode acessar cada rota da API, por papel. |
| `security/LoginMicrosoftSucessoHandler.java` | O que acontece quando alguém volta do login da Microsoft. |
| `test/.../InscricaoServiceTest.java` | As regras de inscrição em forma de teste, com relógio simulado (antes/depois do início da sessão). |

---

## 6. Problemas comuns (e como resolver)

| Sintoma | Causa | Solução |
|---|---|---|
| `mvn` não é reconhecido | Maven não está no `Path`, ou terminal/VS Code aberto antes da mudança | Confira o caminho exato até `\bin`; feche e reabra **todos** os terminais/VS Code |
| `generation expression is not immutable` ao criar a tabela `sessao` | Postgres não aceita `::timestamptz` (depende do fuso) numa coluna gerada | Já corrigido na migração atual — usa `tsrange` (sem timezone) em vez de `tstzrange` |
| `FATAL: (ENOTFOUND) tenant/user ... not found` | Região errada na connection string do Supabase (cada projeto tem sua própria região) | Copie a região exata da tela do Supabase, não reaproveite de exemplos |
| `Invoke-WebRequest : Não é possível associar o parâmetro 'Headers'` no PowerShell | `curl -H`/`-d` é sintaxe de Linux; no PowerShell o `curl` é outro comando | Use `Invoke-RestMethod -Method Post -ContentType ... -Body ...` |
| Aviso "Risco de Execução de Script" no PowerShell ao usar `curl` | `curl` do PowerShell (`Invoke-WebRequest`) analisa a resposta como HTML por padrão | Use `Invoke-RestMethod` no lugar (não tem esse aviso e já devolve JSON) |

---

## 7. Fluxo de commits

Sprint 3: ver `docs/plano-de-commits-sprint3.md` (branch `SPRINT3`, conserto da `main`, deploy e tag). A instalação do Git e o passo a passo básico estão em `docs/plano-de-commits-sprint2.md`.

**Antes de commitar sua parte:** revise e entenda o código que está assinando (não só aceite pronto) — o professor pode perguntar sobre qualquer trecho na apresentação.

---

## 8. Hospedagem (Render)

Ver `docs/arquitetura.md`, seção "Hospedagem". Resumo:
- **Runtime:** Docker (o `backend/Dockerfile` compila com Maven e roda o `.jar`)
- **Root Directory:** `backend`
- **Env vars:** `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` (mesmas do item 3), mais `JWT_SECRET` e `APP_URL` na Sprint 3 (ver `docs/configuracao-sprint3.md`)
- O Render publica a partir do repositório de hospedagem `auditorio-inteligente-deploy`. Para atualizar: `git push deploy refs/heads/SPRINT3:refs/heads/main`
- ⚠️ Plano free "dorme" após ~15 min sem uso — acesse a URL uns minutos antes de qualquer apresentação pra "acordar" o serviço.

---

## 9. Documentos do projeto

- `docs/arquitetura.md` — decisões de arquitetura completas
- `docs/modelo-dominio.md` — modelo de domínio (Larman)
- `docs/casos-de-uso.md` — casos de uso
- `docs/spec-tela-gestao-de-eventos.md` — spec da tela pedida pelo professor
- `docs/plano-de-commits-sprint2.md` — divisão de commits entre os 5 membros (Sprint 2)
- `docs/diagrama-de-classes.md` — diagrama de classes e ciclo de vida da inscrição (Sprint 3)
- `docs/configuracao-sprint3.md` — contas, JWT, e-mail (Brevo) e login Microsoft
- `docs/plano-de-testes-sprint3.md` — roteiro de testes manuais da Sprint 3
- `docs/plano-de-commits-sprint3.md` — commits, conserto da `main`, deploy e tag da Sprint 3
- `docs/api-front-novo.md` — exemplos de JSON das rotas usadas pelo front novo (organizadores, imagens, locais livres)
- `docs/guia-de-passagem.md` — como o grupo monta a própria estrutura (Supabase, Render, Brevo, Microsoft)
- `docs/roteiro-video-sprint3.md` — roteiro do vídeo de demonstração (concorrência, sessões concomitantes e fila)
- `/demo-concorrencia.html` (no site) — página de apoio ao vídeo: dispara inscrições simultâneas
