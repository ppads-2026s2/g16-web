# API da Sprint 4: presença, participação online, materiais, certificados e relatórios

Este documento é a referência para quem faz o front e para o app do iPhone. Todas as rotas ficam
em `/api`, recebem e devolvem JSON e usam o token do login no cabeçalho
`Authorization: Bearer <token>`, exceto as rotas públicas indicadas.

Erros seguem o formato de sempre:

```json
{ "timestamp": "2026-11-23T17:02:11Z", "status": 409, "erro": "Conflict", "mensagem": "Sala lotada: as 80 vagas desta sessão estão ocupadas." }
```

`400` = dado inválido, `403` = sem permissão, `404` = não encontrado, `409` = regra de negócio,
`502/503` = Storage fora do ar ou não configurado.

---

## 1. Regras da Sprint 4 (resumo)

| Tema | Regra |
|---|---|
| RA | Todo participante tem RA (8 dígitos, o número gravado no cartão). Obrigatório no cadastro. Quem entra pela Microsoft informa depois (`precisaInformarRa`). O RA é único. |
| EaD | Campo `modalidade` (`PRESENCIAL` ou `EAD`) da conta. Só informativo: aparece na lista de inscritos e nos relatórios. Aluno EaD pode se inscrever em qualquer sessão. |
| Presencial x online | Espaço `FISICO` aceita só presencial, `ONLINE` só online e `HIBRIDO` deixa a pessoa escolher. **Só o presencial ocupa vaga**; online não tem limite. |
| Porta | Abre **30 min antes** do início e fecha no fim. O monitor escolhe a sessão e passa o cartão ou digita o RA. Registra **entrada** (e, opcionalmente, **saída**). |
| Não inscrito na porta | Antes do início: inscreve na hora (confirmada se houver vaga, senão fila, se a pessoa quiser). Depois do início: entra como **extra** se sobrar vaga; sem vaga, "sala lotada". A fila só anda até o início. |
| Na fila e chegou | Antes do início continua na fila. Depois do início, com vaga, entra como extra. |
| RA sem conta | Depois do início, com vaga: registra como extra com **nome completo + RA**. |
| Tolerância | Opcional por sessão (`toleranciaAtiva` + `toleranciaMinutos`). Ao fim dela, quem estava confirmado no presencial e não chegou vira **AUSENTE** ("não compareceu"): perde a vaga, é avisado (sistema + e-mail) e não recebe certificado. A vaga vai para a porta. O organizador também pode liberar na hora, pelo botão. |
| Chegou depois de perder a vaga | Entra como extra só se houver vaga. |
| Online | A presença é validada por **códigos** mostrados na transmissão (ver seção 5). |
| Certificado | Por sessão. Recebem: presentes (presencial com entrada registrada, inclusive extras; online com os códigos exigidos) e voluntários marcados. **Palestrante não recebe.** Emissão manual pelo organizador depois que a sessão termina. PDF com código de verificação e QR Code; aviso por e-mail. |
| Carga horária | Campo livre na sessão (`cargaHoraria`, em horas, ex.: `1.5`). Se vazio, usa a duração da sessão arredondada a meia hora. |
| Materiais | Fotos (JPG/PNG/WebP), PDF, PPTX (até 25 MB) e notas de texto (links, referências), por sessão. Bucket **privado**. Só organizadores enviam e veem. |
| Relatórios | Inscrições, presenças e participação por sessão, com filtros por período, evento e organizador; lista nominal por sessão. JSON, CSV ou PDF. |

Status de inscrição: `CONFIRMADA`, `EM_ESPERA`, `CANCELADA` e o novo `AUSENTE` (perdeu a vaga
por atraso).

---

## 2. Conta: RA e modalidade

### POST /api/auth/cadastro (público), campos novos

```json
{ "nome": "Ana Souza", "email": "ana@aluno.mackenzie.br", "senha": "123456",
  "ra": "32145678", "modalidade": "EAD" }
```

`ra` é obrigatório (aceita `3214-5678`, guarda `32145678`). `modalidade` é opcional (padrão `PRESENCIAL`).
Erros: `400` "RA inválido…", `409` "Já existe uma conta com o RA …".

### Resposta de login / cadastro / `GET /api/auth/me`, campos novos em `usuario`

```json
{ "id": 7, "nome": "Ana Souza", "email": "…", "papel": "PARTICIPANTE", "temSenha": true,
  "contaMicrosoft": false, "ra": "32145678", "modalidade": "EAD", "precisaInformarRa": false }
```

`precisaInformarRa = true`: participante sem RA (ex.: entrou com Microsoft). O front deve pedir o RA.

### PUT /api/auth/perfil (logado)

```json
{ "ra": "32145678", "modalidade": "PRESENCIAL" }
```
Devolve o `usuario` atualizado. Campos nulos mantêm o valor atual.

### PUT /api/usuarios/{id}/perfil (ORGANIZADOR)
Mesmo corpo. Para corrigir o RA de alguém.

---

## 3. Sessão: campos novos

`POST /api/sessoes` e `PUT /api/sessoes/{id}` aceitam (todos opcionais; na edição, ausente = mantém):

```json
{ "...campos de antes...": "…",
  "toleranciaAtiva": true, "toleranciaMinutos": 15,
  "cargaHoraria": 1.5,
  "codigosExigidos": 2 }
```

A resposta (`SessaoResponse`) ganha:

```json
{ "toleranciaAtiva": true, "toleranciaMinutos": 15, "vagasLiberadasEm": null,
  "cargaHoraria": 1.5, "cargaHorariaEfetiva": 1.5, "codigosExigidos": 2,
  "aceitaPresencial": true, "aceitaOnline": true }
```

### PUT /api/gestao/sessoes/{id}/tolerancia (ORGANIZADOR)
```json
{ "ativa": true, "minutos": 15 }
```
Devolve a sessão. Desligar: `{ "ativa": false }`.

### POST /api/gestao/sessoes/{id}/liberar-vagas (ORGANIZADOR)
Botão "Liberar vagas de quem não chegou". Só depois do início e antes do fim.
```json
{ "vagasLiberadas": 3, "mensagem": "3 vaga(s) liberada(s). Quem não chegou foi avisado…" }
```

---

## 4. Porta do evento: monitor e app do iPhone (ASSISTENTE ou ORGANIZADOR)

### GET /api/assistente/sessoes
Sessões de hoje (e as com porta aberta agora). Campos novos em cada item:

```json
{ "sessaoId": 12, "titulo": "Abertura", "eventoTitulo": "Semana da FCI",
  "dataInicio": "2026-11-23", "horaInicio": "19:00:00", "dataFim": "2026-11-23", "horaFim": "21:00:00",
  "espacoNome": "Auditório Ruy Barbosa", "vagas": 80, "confirmadas": 72, "extras": 3,
  "vagasRestantes": 8, "momento": "EM_ANDAMENTO", "podeRegistrarExtra": true,
  "situacao": "Em andamento — 8 vaga(s) livre(s).",
  "portaAberta": true, "podeInscrever": false, "presentes": 60, "online": 25, "ausentes": 4,
  "emEspera": 0, "aceitaPresencial": true, "aceitaOnline": true, "podeGerarCodigo": true,
  "toleranciaAtiva": true, "toleranciaMinutos": 15, "fimTolerancia": "2026-11-23T19:15:00",
  "vagasLiberadas": true }
```

### POST /api/assistente/sessoes/{sessaoId}/presencas (leitura do cartão / RA digitado)

```json
{ "ra": "32145678", "tipo": "ENTRADA", "metodo": "CARTAO" }
```
- `tipo`: `ENTRADA` (padrão) ou `SAIDA`.
- `metodo`: `CARTAO` (app NFC) ou `MANUAL` (padrão).
- Em vez de `ra`, pode mandar `inscricaoId` (quando o monitor achou a pessoa pela busca).

**Sempre responde 200** com o resultado (o app pinta a tela pela `cor`):

```json
{ "resultado": "PRESENCA_REGISTRADA", "cor": "VERDE", "mensagem": "Presença registrada: Ana Souza.",
  "inscricaoId": 341, "nome": "Ana Souza", "ra": "32145678", "ead": false,
  "status": "CONFIRMADA", "modo": "PRESENCIAL", "extra": false,
  "entradaEm": "2026-11-23T21:48:03Z", "saidaEm": null, "metodo": "CARTAO", "posicaoFila": null,
  "podeRegistrarExtra": false, "podeInscrever": false, "vagasRestantes": 8 }
```

| resultado | cor | quando | o que a tela oferece |
|---|---|---|---|
| `PRESENCA_REGISTRADA` | VERDE | entrada registrada (inclusive quem estava na fila / perdeu a vaga e entrou como extra) | — |
| `SAIDA_REGISTRADA` | VERDE | saída registrada | — |
| `JA_REGISTRADA` | AMARELO | o cartão já tinha passado | mostra a hora da entrada |
| `NA_FILA` | AMARELO | está na fila e a sessão ainda não começou | posição na fila |
| `SEM_ENTRADA` | VERMELHO | pediu saída sem ter entrada | — |
| `NAO_INSCRITO` | VERMELHO | tem conta mas não está inscrito | botão "Registrar extra" se `podeRegistrarExtra`; botão "Inscrever agora" se `podeInscrever` |
| `RA_NAO_CADASTRADO` | VERMELHO | RA sem conta | se `podeRegistrarExtra`: pedir **nome completo** e chamar `/extras` com o RA |
| `SALA_LOTADA` | VERMELHO | sem vaga para quem estava na fila, ausente ou inscrito online | — |
| `FORA_DO_HORARIO` | VERMELHO | porta fechada (antes de 30 min do início ou depois do fim) | — |

RA com formato errado → `400`.

### GET /api/assistente/sessoes/{sessaoId}/participantes?busca=ana
Busca por nome ou RA (sem `busca`: todos os não cancelados).
```json
[ { "inscricaoId": 341, "usuarioId": 7, "nome": "Ana Souza", "ra": "32145678", "ead": false,
    "status": "CONFIRMADA", "modo": "PRESENCIAL", "extra": false, "posicaoFila": null,
    "entradaEm": null, "saidaEm": null, "metodo": null, "presente": false } ]
```

### POST /api/assistente/sessoes/{sessaoId}/extras
Depois do início, com vaga. Já registra a entrada. Responde `201` com o mesmo formato de `presencas`.
```json
{ "ra": "32145678", "nome": "Ana Souza", "email": null, "metodo": "CARTAO" }
```
Identifica por `ra` (ou `email`). Se o RA/e-mail tiver conta, liga à conta; senão exige `nome`.

### POST /api/assistente/sessoes/{sessaoId}/inscricoes
Antes do início, para quem tem conta: confirmada se houver vaga (e a entrada já é registrada), senão fila.
```json
{ "ra": "32145678", "usuarioId": null, "modo": null }
```
Responde `201` no formato de `presencas` (`PRESENCA_REGISTRADA` ou `NA_FILA`).

### POST /api/assistente/sessoes/{sessaoId}/codigos e GET (lista)
Gera o código de presença online (seção 5). Corpo opcional: `{ "validadeMinutos": 10 }`.
```json
{ "id": 4, "sessaoId": 12, "codigo": "K7QM2X", "validoDe": "…", "validoAte": "…",
  "valeAgora": true, "usos": 0, "criadoPor": "Carla" }
```

---

## 5. Participação online (EaD ou quem escolheu online)

1. Na inscrição de sessão **híbrida**, o participante escolhe: `POST /api/inscricoes` com
   `{ "sessaoId": 12, "modo": "ONLINE" }` (ou `PRESENCIAL`, o padrão). Em sessão só online, o modo é online
   automaticamente.
2. Durante a sessão, o organizador ou o monitor gera um código (`POST /api/assistente/sessoes/{id}/codigos`)
   e ele aparece na transmissão (slide, legenda ou o apresentador fala). Cada código vale poucos minutos
   (padrão 10, de 1 a 180).
3. O participante digita o código em "Minhas inscrições":

### POST /api/inscricoes/{inscricaoId}/codigo
```json
{ "codigo": "k7qm-2x" }
```
```json
{ "inscricaoId": 341, "codigosInformados": 1, "codigosExigidos": 2, "presencaValidada": false,
  "mensagem": "Código aceito (1 de 2). Fique de olho na transmissão: faltam 1 código(s)." }
```
Erros (`409`): código inválido, expirado, já informado, inscrição presencial ou não confirmada.

4. A presença online vale quando `codigosInformados >= codigosExigidos` (configurado na sessão, padrão 1).
   Assim, quem abriu a live no começo e saiu não consegue os códigos mostrados depois.

Por que códigos e não o YouTube? O sistema não tem como saber quem está assistindo uma live do YouTube.
O código prova que a pessoa estava vendo a transmissão naquele momento, funciona com qualquer plataforma
(YouTube, Teams, TV Mackenzie) e não depende de integração externa. Uma integração futura com o Teams
(relatório de participantes) pode alimentar o mesmo campo de presença.

### Minhas inscrições: GET /api/inscricoes/minhas, campos novos
```json
{ "modo": "ONLINE", "entradaEm": "…", "saidaEm": null, "presente": true, "perdeuVaga": false,
  "codigosInformados": 1, "codigosExigidos": 1, "podeInformarCodigo": true }
```
`podeInformarCodigo`: inscrição online confirmada e sessão com a porta aberta. Mostrar o campo do código.
`perdeuVaga`: status `AUSENTE`.

### Catálogo: GET /api/catalogo/sessoes, campos novos
`aceitaPresencial`, `aceitaOnline`, `meuModo`, `cargaHoraria`. `lotada` agora se refere só à sala:
numa sessão híbrida lotada ainda dá para se inscrever online.

---

## 6. Gestão de inscrições: campos novos

`GET /api/gestao/sessoes/{id}/inscricoes` e `GET /api/gestao/eventos/{id}/inscricoes`:
```json
{ "...campos de antes...": "…", "ra": "32145678", "ead": true, "modo": "ONLINE",
  "entradaEm": "…", "saidaEm": null, "presencaMetodo": "CODIGO_ONLINE", "codigosInformados": 1,
  "presente": true, "ausenteEm": null }
```
Filtro `?status=AUSENTE` também funciona.

`GET /api/gestao/dashboard`: cada sessão ganha `online`, `ausentes`, `comPresenca`,
`toleranciaAtiva`, `toleranciaMinutos`, `vagasLiberadas`.

---

## 7. Materiais (ORGANIZADOR)

| Método | Rota | O que faz |
|---|---|---|
| GET | `/api/gestao/sessoes/{id}/materiais` | lista |
| POST | `/api/gestao/sessoes/{id}/materiais` | `multipart/form-data`: `arquivo` (opcional), `titulo`, `anotacoes`. Sem arquivo = nota |
| PUT | `/api/gestao/materiais/{materialId}` | `{ "titulo": "…", "anotacoes": "…" }` |
| DELETE | `/api/gestao/materiais/{materialId}` | apaga registro e arquivo |
| GET | `/api/gestao/materiais/{materialId}/download` | `{ "url": "https://…signed…", "expiraEm": "…" }` (link vale 5 min) |

```json
{ "id": 9, "sessaoId": 12, "tipo": "PPTX", "titulo": "Slides da abertura", "nomeOriginal": "abertura.pptx",
  "contentType": "application/vnd.openxmlformats-officedocument.presentationml.presentation",
  "tamanhoBytes": 4821331, "anotacoes": "Gravação: https://youtu.be/…", "temArquivo": true,
  "enviadoPor": "Henrique Storai", "enviadoEm": "…" }
```
Formato conferido pelo conteúdo do arquivo (não pela extensão). Acima de 25 MB ou formato diferente → `400`.

---

## 8. Voluntários e certificados

### Voluntários (ORGANIZADOR)
- `GET /api/gestao/sessoes/{id}/voluntarios`
- `POST /api/gestao/sessoes/{id}/voluntarios` `{ "usuarioId": 15, "funcao": "Monitor de porta" }` (marca ou atualiza a função)
- `DELETE /api/gestao/sessoes/{id}/voluntarios/{usuarioId}` (não deixa se o certificado já saiu)

Para escolher a pessoa, use `GET /api/usuarios` (já existe).

### Emitir (ORGANIZADOR): POST /api/gestao/sessoes/{id}/certificados
Só depois do fim da sessão. Pode clicar de novo: só emite os que faltam.
```json
{ "participantesEmitidos": 58, "voluntariosEmitidos": 3, "jaEmitidos": 0, "semPresenca": 14,
  "mensagem": "58 certificado(s) de participação e 3 de voluntário emitido(s). As pessoas foram avisadas por e-mail." }
```
`GET /api/gestao/sessoes/{id}/certificados` lista os emitidos.

### Meus certificados (logado): GET /api/certificados/meus
```json
[ { "id": 31, "codigo": "K7QM-2XPA-9RTD", "tipo": "PARTICIPANTE", "sessaoId": 12, "nome": "Ana Souza",
    "ra": "32145678", "email": "…", "eventoTitulo": "Semana da FCI", "sessaoTitulo": "Abertura",
    "dataSessao": "2026-11-23", "cargaHoraria": 2.0, "modo": "PRESENCIAL", "funcao": null, "emitidoEm": "…",
    "pdfUrl": "/api/publico/certificados/K7QM-2XPA-9RTD/pdf",
    "validacaoUrl": "/validar-certificado.html?codigo=K7QM-2XPA-9RTD" } ]
```
`GET /api/certificados/{id}/pdf` baixa o PDF (dono ou organizador).

### Públicas (sem login)
- `GET /api/publico/certificados/{codigo}`: valida (código com ou sem hífen). `404` se não existir.
  ```json
  { "valido": true, "codigo": "K7QM-2XPA-9RTD", "tipo": "PARTICIPANTE", "nome": "Ana Souza",
    "raMascarado": "****5678", "eventoTitulo": "…", "sessaoTitulo": "…", "dataSessao": "2026-11-23",
    "cargaHoraria": 2.0, "modo": "PRESENCIAL", "funcao": null, "emitidoEm": "…" }
  ```
- `GET /api/publico/certificados/{codigo}/pdf`: o PDF (link do e-mail).
- Página `/validar-certificado.html?codigo=…` (servida pelo back-end; é para onde o QR Code aponta).

O modelo do PDF fica em `backend/src/main/resources/templates/certificado.html` (XHTML + CSS 2.1,
com marcadores `{{nome}}`, `{{frase}}`, `{{codigo}}`, `{{qrCode}}` etc.; lista completa no próprio arquivo).

### Prévia do modelo (ORGANIZADOR)
- `GET /api/gestao/certificados/modelo/previa?voluntario=false`: PDF com dados de exemplo usando o modelo atual.
- `POST /api/gestao/certificados/modelo/previa?voluntario=false` com o HTML do modelo no corpo
  (`Content-Type: text/html`): PDF de um modelo novo, sem precisar publicar. Serve para o design iterar.

---

## 9. Relatórios (ORGANIZADOR)

### GET /api/gestao/relatorios/sessoes
Parâmetros (todos opcionais): `inicio`, `fim` (`AAAA-MM-DD`, pela data da sessão), `eventoId`,
`organizadorId`, `formato` = `json` (padrão) | `csv` | `pdf`.

```json
{ "inicio": "2026-11-01", "fim": "2026-11-30", "eventoId": null, "organizadorId": 1,
  "sessoes": [ { "sessaoId": 12, "eventoId": 3, "eventoTitulo": "Semana da FCI", "eventoCancelado": false,
      "organizadorSigla": "FCI", "organizadorNome": "…", "sessaoTitulo": "Abertura", "tipo": "PALESTRA",
      "data": "2026-11-23", "horaInicio": "19:00:00", "horaFim": "21:00:00", "espacoNome": "…",
      "espacoTipo": "HIBRIDO", "momento": "ENCERRADA", "vagas": 80, "inscritos": 104,
      "confirmadasPresencial": 76, "confirmadasOnline": 24, "extras": 6, "emEspera": 3, "canceladas": 5,
      "presentesPresencial": 70, "presentesOnline": 20, "presentes": 90, "naoCompareceram": 14,
      "inscritosEad": 18, "taxaPresenca": 87, "voluntarios": 3, "certificados": 93 } ],
  "totais": { "...mesmos campos, somados...": 0 } }
```

- `inscritos` = confirmadas (presencial + online, com extras) + ausentes.
- `naoCompareceram` = ausentes + confirmados sem presença (estes só contam depois do fim da sessão).
- `taxaPresenca` = presentes ÷ (presentes + não compareceram), em %; `null` antes do fim.

### GET /api/gestao/relatorios/sessoes/{sessaoId}/participantes
Lista nominal (`formato` = `json` | `csv` | `pdf`): `{ "sessao": {linha acima}, "participantes": [...], "voluntarios": [...] }`.
Cada participante: `nome`, `email`, `ra`, `ead`, `temConta`, `status`, `modo`, `extra`, `inscritoEm`,
`entradaEm`, `saidaEm`, `metodo`, `codigosInformados`, `presente`, `certificadoCodigo`.

CSV: separado por `;`, UTF-8 com BOM (abre direto no Excel em português). PDF: A4 paisagem.
O nome do arquivo vem em `Content-Disposition` (liberado no CORS). Para baixar no front:
`fetch` com o token → `blob()` → link temporário.

---

## 10. Configuração (variáveis de ambiente novas)

| Variável | Padrão | Para quê |
|---|---|---|
| `SUPABASE_BUCKET_MATERIAIS` | `materiais` | bucket **privado** dos materiais |
| `TOLERANCIA_AGENDADOR` | `true` | liga a liberação automática de vagas (a leitura na porta também confere) |

As de antes continuam (`SUPABASE_URL`, `SUPABASE_SERVICE_ROLE_KEY`, `APP_URL` etc.). `APP_URL` é usado nos
links do e-mail e no QR Code do certificado: precisa ser o endereço público do back-end.

O bucket privado é criado uma vez no Supabase (Storage → New bucket → `materiais`, **Public desligado**,
limite de 25 MB), ou por SQL:

```sql
insert into storage.buckets (id, name, public, file_size_limit)
values ('materiais', 'materiais', false, 26214400)
on conflict (id) do nothing;
```
