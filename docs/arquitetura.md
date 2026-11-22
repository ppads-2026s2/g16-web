# Arquitetura — Sistema de Gestão de Eventos e Auditórios

**Projeto:** Auditório Inteligente
**Sprint 2:** decisões técnicas gerais da solução e, em especial, banco de dados + cadastro de espaços, eventos e sessões, com gerenciamento de conflito de uso do espaço físico.
**Sprint 3:** autenticação (senha e Microsoft), permissões por papel, catálogo, inscrição por sessão, fila de espera com promoção automática, notificações/e-mail e gestão das inscrições — ver **Seção 12**.

---

## 1. Visão geral

Arquitetura **cliente-servidor**: um backend Java expõe uma **API REST**, que fala com um banco **PostgreSQL gerenciado pelo Supabase**. O frontend (protótipo Figma → aplicação web) consome essa API.

```mermaid
flowchart LR
    FE[Frontend] -- HTTP/REST --> BE[Backend Java - Spring Boot]
    BE -- JDBC --> DB[(PostgreSQL via Supabase)]
```

---

## 2. Stack tecnológica

| Camada | Escolha | Justificativa |
|---|---|---|
| Linguagem do backend | **Java 17** | LTS, maior familiaridade do grupo. |
| Framework | **Spring Boot 3** | Padrão de mercado para APIs REST em Java; Spring Data JPA reduz boilerplate. |
| Persistência / ORM | **Spring Data JPA (Hibernate)** | Mapeamento direto das classes do Modelo de Domínio (`docs/modelo-dominio.md`). |
| Banco de dados | **PostgreSQL** | Suporta `EXCLUDE CONSTRAINT` com `btree_gist`, essencial pra regra de não permitir dois eventos no mesmo espaço/horário (RN01). |
| Provedor do banco | **Supabase** | Postgres gerenciado, gratuito para o porte do projeto, painel de administração e backups prontos. |
| Controle de schema | **Flyway** | Migrações versionadas em SQL puro — evita banco divergente entre os integrantes do grupo. |
| Build | **Maven** | Padrão do ecossistema Spring. |
| Hospedagem (backend) | **Render** (ver Seção 7) | Vercel não hospeda Spring Boot — ver risco detalhado abaixo. |
| Testes | **JUnit 5 + Mockito** (unitários) e **Testcontainers** (integração com Postgres real) | Garante que a regra de conflito funciona tanto na service quanto no banco. |

---

## 3. Modelo de dados desta entrega

### 3.1 Hierarquia de espaço físico

```
Campus (Higienópolis, Campinas, ...)
  └── Prédio (31, 33, 25, ...)
        └── Espaço físico (Auditório Rui Barbosa, salas, ...)
```

Campus e Prédio são **cadastráveis** (têm CRUD próprio), decisão tomada em conjunto com o time nesta entrega — permite adicionar novos campi/prédios sem deploy de código.

### 3.2 Espaço (Online / Físico / Híbrido)

Um único conceito de **Espaço** cobre os três casos, com campos condicionais:

| Campo | Obrigatório quando | Observação |
|---|---|---|
| `nome` | sempre | |
| `tipo` | sempre | `ONLINE`, `FISICO` ou `HIBRIDO` |
| `predio_id`, `capacidade` | tipo ≠ `ONLINE` | espaço físico/híbrido precisa estar em um prédio e ter capacidade |
| `recursos` (array) | opcional | ex.: `{multimidia, notebooks}` — múltiplos recursos por espaço, por isso é array e não enum único |
| `plataforma_online`, `link_online` | tipo ≠ `FISICO` | ex.: Teams, Google Meet |
| `status` | sempre | `ATIVO` / `INATIVO` — controlado pelo admin |

**Decisão importante:** o terceiro estado que o grupo pediu ("Ocupado") **não é armazenado no banco**. Ele é **calculado em tempo real** pela aplicação: um espaço aparece como "Ocupado" na API/tela sempre que existe uma Sessão com `periodo` contendo o instante atual (`now() <@ periodo`) — sem precisar de nenhum job ou atualização manual. `Ativo`/`Inativo` continuam sendo o único estado persistido e controlado pelo admin.

### 3.3 Evento e Sessão

- **Evento** é o guarda-chuva (ex.: "Semana da FCI"): tem apenas `titulo`, `descricao`, `data_inicio`/`data_fim` (o período geral) e `status`. **Não tem local próprio.**
- **Sessão** é quem tem local e horário de verdade (ex.: "Palestra de Segurança"), e agora suporta um **período completo** — `data_inicio + hora_inicio` até `data_fim + hora_fim` — para cobrir sessões que atravessam mais de um dia (ex.: hackathon de 2 dias).
- Cada Sessão tem um `tipo` (`PALESTRA`, `OFICINA`, `HACKATHON`, `SEMINARIO`, `WORKSHOP`, `VISITA_TECNICA`, `OUTRO`) — é um atributo da Sessão, não um novo nível de hierarquia.
- `nome_palestrante` e `nome_monitor` são **campos de texto livre** por enquanto (decisão desta entrega): ainda não existe cadastro formal de Pessoa/Palestrante/Monitor, e esses papéis continuam sendo extensão de escopo não validada pelos stakeholders (ver `docs/casos-de-uso.md`). Normalizar para uma FK de verdade é trabalho futuro, não bloqueante.

### 3.4 Reconciliação com o formulário já desenhado no Figma

O protótipo "Criar Novo Evento" tem, no mesmo formulário, campos de Local/Data/Horário/Vagas *e* uma seção separada para adicionar sessões extras. Para não exigir retrabalho de design, a regra combinada é:

> Ao criar um Evento pelo formulário, os campos do topo (Data, Início, Término, Local, Vagas) criam automaticamente **a primeira Sessão** do evento. A seção "Sub-events / Sessions" serve para adicionar sessões adicionais quando o evento tiver mais de uma (ex.: WTT/STI).

---

## 4. Gerenciamento de conflito de uso do espaço físico

Duas sessões não podem usar o **mesmo espaço**, com **período sobreposto** (RN01). Implementado em duas camadas:

1. **Camada de serviço (`SessaoService`)** — antes de salvar, consulta sessões existentes no mesmo espaço e rejeita (HTTP 409) se houver sobreposição de período, com mensagem amigável.
2. **Camada de banco (`EXCLUDE CONSTRAINT`)** — a migração Flyway (`V1__schema_inicial.sql`) cria uma coluna gerada `periodo` (`tstzrange`) e uma constraint `EXCLUDE USING gist` que impede fisicamente duas linhas com o mesmo `espaco_id` e `periodo` sobreposto — mesmo que a validação da service seja contornada (ex.: duas requisições simultâneas).

Espaços 100% online não entram nessa checagem (não faz sentido ter "conflito de sala" numa reunião do Teams).

---

## 5. Regra de exclusão/cancelamento de Evento

Decisão fechada com o time nesta entrega:

- **Evento sem nenhuma sessão já iniciada** (nenhuma sessão com `data_inicio+hora_inicio` no passado nem check-in registrado): pode ser excluído/cancelado.
  - **Se já existem inscrições**, a exclusão vira um **cancelamento** (soft delete: `status = CANCELADO` + `motivo_cancelamento` obrigatório + `cancelado_em`), e o sistema deve notificar todos os participantes inscritos informando o motivo. Os dados **não são apagados fisicamente**.
  - **Se não há nenhuma inscrição**, o hard delete é permitido (nada a perder).
- **Evento com alguma sessão já iniciada** (já rolou, teve check-in): a exclusão é **bloqueada**. Justificativa do próprio time: uma vez começado, não tem como ser desfeito, e apagar removeria certificados/registros de presença já vinculados.

Essa regra generaliza o antigo UC05 (Encerrar Evento) do `docs/casos-de-uso.md` — recomenda-se atualizar aquele documento para refletir esse detalhamento (motivo obrigatório + notificação + bloqueio pós-início).

---

## 6. Estrutura de camadas do backend

```
Controller  →  Service  →  Repository  →  Entidade (JPA) → Postgres
   (REST)      (regras        (Spring
              de negócio)     Data JPA)
```

Nomes de classes e campos seguem o vocabulário do `docs/modelo-dominio.md` e `docs/casos-de-uso.md`.

---

## 7. Hospedagem

**Vercel não hospeda Spring Boot** — o produto só roda funções serverless em Node.js, Python, Go e Ruby, não um servidor Java de longa duração.

**Decisão para a demo de produção:** hospedar o backend no **Render** (plano grátis). Como o Render não tem Java nativo, o build é feito pelo `backend/Dockerfile` (Maven compila e uma imagem só com o Java roda o `.jar`). O Supabase (banco) não muda independente dessa escolha. O frontend definitivo, se for uma aplicação separada (React/Next.js), pode ficar na Vercel: a API já aceita chamadas de outra origem (CORS) e o login é por token, não por cookie.

O plano grátis do Render "dorme" depois de ~15 minutos sem acesso; o primeiro acesso depois disso demora cerca de 50 segundos.

---

## 8. Configuração de ambiente

| Variável | Descrição |
|---|---|
| `DB_URL` | URL JDBC do Postgres do Supabase (Session Pooler) |
| `DB_USERNAME` | Usuário do banco |
| `DB_PASSWORD` | Senha do banco |
| `PORT` | Porta do servidor (padrão 8080; Render define automaticamente) |
| `JWT_SECRET`, `APP_URL`, `BREVO_API_KEY`, `EMAIL_REMETENTE`, `MICROSOFT_*` | Sprint 3 — ver `docs/configuracao-sprint3.md` |

Nunca commitar credenciais — sempre variáveis de ambiente.

---

## 9. Testes

- **Unitários** (`SessaoServiceTest`): validam a regra de conflito na camada de serviço, incluindo casos de borda (sessões adjacentes sem sobreposição, sessões em espaços diferentes, espaço online sem checagem).
- **Integração** (`SessaoRepositoryIT`, via Testcontainers com Postgres real): valida que a `EXCLUDE CONSTRAINT` do banco realmente rejeita um `INSERT` conflitante, mesmo pulando a camada de serviço — a defesa em profundidade.
- **Sprint 3 — unitários** (`InscricaoServiceTest`, `UsuarioServiceTest`): capacidade, fila e promoção, duplicidade, prazos (antes/depois do início, com relógio simulado), extras e "sala lotada", permissões de cancelamento, login com senha e Microsoft.
- **Sprint 3 — integração** (`InscricaoConcorrenciaIT`): 10 pessoas se inscrevendo **ao mesmo tempo** numa sessão de 3 vagas resultam em exatamente 3 confirmadas e 7 na fila; e o índice único do banco recusa inscrição duplicada.

`mvn test` roda os unitários. `mvn verify` roda também os de integração (precisa do Docker aberto).

---

## 10. Riscos e pendências

1. ~~Hospedagem no Render~~ — feita na Sprint 2 (via Docker).
2. ~~Autenticação/autorização~~ — feita na Sprint 3 (Seção 12).
3. `nome_palestrante`/`nome_monitor` como texto livre é uma simplificação temporária — normalizar para relação com Pessoa é dívida técnica conhecida, não bloqueante.
4. ~~Fila de espera~~ — feita na Sprint 3. Check-in e certificado seguem para as próximas sprints, conforme `docs/casos-de-uso.md`.
5. **Login Microsoft com contas do Mackenzie** pode exigir aprovação da TI (consentimento de administrador). Contas pessoais funcionam sem isso.
6. **Assistente não é vinculado a sessões específicas**: qualquer assistente registra extras em qualquer sessão do dia. Vincular o monitor à sessão (hoje é só um texto) fica para quando Pessoa/Monitor for formalizado.
7. **Mudança de papel** vale quando a pessoa recarrega o sistema (o token é renovado ao abrir). Até lá, o token antigo continua com o papel antigo, por no máximo 8 horas.

---

## 11. Como rodar localmente

```powershell
$env:DB_URL="jdbc:postgresql://<host-do-supabase>:5432/postgres?sslmode=require"
$env:DB_USERNAME="postgres.<id-do-projeto>"
$env:DB_PASSWORD="<senha-do-projeto-supabase>"

cd backend
mvn spring-boot:run
```

A aplicação sobe em `http://localhost:8080`; o Flyway cria as tabelas automaticamente na primeira execução.

---

## 12. Sprint 3 — autenticação, inscrições e fila de espera

### 12.1 Autenticação

- **Login por token (JWT)**, não por sessão/cookie: o front definitivo vai rodar separado do backend, e o token no cabeçalho `Authorization: Bearer ...` funciona igual para o front simples de agora e para o futuro. O token é assinado com `JWT_SECRET` (HMAC-SHA256), vale 8 horas e carrega o id, o nome e o **papel** da pessoa.
- **Senhas** guardadas com BCrypt.
- **Login Microsoft (OpenID Connect / Entra ID)**: o vai-e-volta com a Microsoft é feito pelo Spring Security. No fim, o sistema acha ou cria o usuário e emite **o mesmo token** do login por senha. Só é ativado quando `MICROSOFT_CLIENT_ID` está configurado.
- **Organizadores** são contas fixas criadas pela migração V3 (uma por integrante). Participantes se cadastram sozinhos. Assistentes são participantes promovidos por um organizador.

### 12.2 Permissões (quem acessa o quê)

| Rota da API | Público | Participante | Assistente | Organizador |
|---|:-:|:-:|:-:|:-:|
| `/api/auth/login`, `/api/auth/cadastro`, `/api/auth/microsoft` | ✅ | ✅ | ✅ | ✅ |
| `/api/catalogo/**`, `/api/inscricoes/**`, `/api/notificacoes/**`, `/api/auth/me`, `/api/auth/senha`, `/api/auth/renovar` | | ✅ | ✅ | ✅ |
| `/api/assistente/**` (porta do evento) | | | ✅ | ✅ |
| `/api/campi`, `/api/predios`, `/api/espacos`, `/api/eventos`, `/api/sessoes` (cadastros) | | | | ✅ |
| `/api/gestao/**` (dashboard, inscritos), `/api/usuarios/**` (papéis) | | | | ✅ |

Esconder abas no front é só conveniência; **quem barra é a API** (`SecurityConfig`). Além do papel, a service confere a dona da inscrição: um participante só cancela a própria.

### 12.3 Principais rotas novas

| Método e rota | O que faz |
|---|---|
| `POST /api/auth/cadastro` · `POST /api/auth/login` | Cria conta de participante / entra. Devolvem `{ token, usuario }` |
| `GET /api/catalogo/eventos` | Eventos com sessões abertas para inscrição |
| `GET /api/catalogo/sessoes?eventoId&tipo&tipoEspaco&dataDe&dataAte&texto&somenteComVagas` | Catálogo filtrável, com vagas restantes e a situação de quem está vendo |
| `POST /api/inscricoes` `{ sessaoId }` | Inscreve: confirma se há vaga, senão coloca na fila |
| `DELETE /api/inscricoes/{id}` | Cancela a própria inscrição (até a sessão começar) |
| `GET /api/inscricoes/minhas` | Minhas inscrições, com o momento (futura / em andamento / encerrada) e a posição na fila |
| `GET /api/gestao/dashboard` | Totais por evento e por sessão (confirmadas, extras, fila, canceladas, ocupação) |
| `GET /api/gestao/sessoes/{id}/inscricoes?status` · `GET /api/gestao/eventos/{id}/inscricoes?status` | Lista de inscritos |
| `DELETE /api/gestao/inscricoes/{id}` | Organizador cancela a inscrição de alguém (a pessoa é avisada) |
| `GET /api/assistente/sessoes` · `POST /api/assistente/sessoes/{id}/extras` `{ email, nome }` | Sessões do dia e registro de extra na porta |
| `GET /api/notificacoes` · `GET /api/notificacoes/nao-lidas` | Avisos da pessoa logada |
| `GET /api/usuarios` · `PUT /api/usuarios/{id}/papel` | Lista usuários e muda papéis |

### 12.4 Regras de inscrição e como são garantidas

| Regra | Onde é garantida |
|---|---|
| Nunca mais confirmados que vagas (RN03) | `InscricaoService` trava a linha da sessão (`SELECT ... FOR UPDATE`, via `SessaoRepository.findComBloqueioById`) antes de contar. Inscrições simultâneas esperam uma pela outra; a segunda já vê a contagem atualizada. Testado em `InscricaoConcorrenciaIT` |
| Sem inscrição duplicada (RN06) | Na service (mensagem amigável) **e** no banco: índices únicos parciais `uk_inscricao_ativa_usuario` / `uk_inscricao_ativa_externo` (inscrições canceladas não contam) |
| Sem inscrição em sessões concomitantes | Na service: antes de inscrever, compara o horário da sessão com as inscrições ativas (confirmadas ou na fila) da pessoa. A linha da pessoa é travada (`UsuarioRepository.findComBloqueioById`), então dois pedidos simultâneos dela para sessões no mesmo horário passam um de cada vez |
| Fila anda por ordem de chegada (RN05) | Inscrição `EM_ESPERA` ordenada por `criada_em`. Ao cancelar uma confirmada, ou ao aumentar as vagas, os primeiros da fila são confirmados na mesma transação e avisados |
| Inscrever/cancelar só até a sessão começar | `Sessao.jaComecou(agora)` com o relógio da aplicação (`Clock`) |
| Não reduzir vagas abaixo dos confirmados (US05) | `SessaoService.atualizar`, com a sessão travada |
| Extra só com a sessão em andamento e vaga livre | `InscricaoService.registrarExtra`: antes do início → recusado; sem vaga → "Sala lotada". Depois que a sessão começa, a fila não anda mais: vaga que sobra fica para quem está na porta |
| Evento cancelado cancela as inscrições | `EventoService.excluirOuCancelar` → `InscricaoService.cancelarTodasDoEvento`, avisando cada pessoa com o motivo |

### 12.5 Notificações e e-mail

A notificação é gravada na mesma transação da regra (se a operação falhar, ela some junto). O e-mail é enviado pelo **Brevo** (API HTTPS, porque o Render grátis pode bloquear SMTP) **depois do commit** e em segundo plano (`@TransactionalEventListener(AFTER_COMMIT)` + `@Async`). Uma falha no e-mail nunca desfaz a inscrição. Sem `BREVO_API_KEY`, o e-mail só vai para o log.

### 12.6 Fuso horário

As datas e horas das sessões são guardadas sem fuso, no horário de São Paulo. O servidor do Render roda em UTC, então a aplicação fixa o fuso padrão em `America/Sao_Paulo` ao iniciar (`AuditorioInteligenteApplication`). Isso também corrigiu, nas telas da Sprint 2, o status "Ocupado" no Render, que estava 3 horas adiantado.

### 12.7 Suporte ao front novo — organizadores, imagens e disponibilidade de locais

Mudanças só de acréscimo: nenhum campo foi removido ou renomeado, e todo campo novo de entrada é opcional. O front antigo continua funcionando sem enviar nada novo.

`organizadorId` nulo quer dizer "sem organizador" (o front novo sempre manda o campo, nulo quando a pessoa escolhe "Não informar"). Consequência: editar pelo front antigo, que não conhece o campo, tira o organizador do evento. A foto não tem esse problema: `imagemUrl` nulo mantém a atual.

**Banco (`V4__organizadores_imagens.sql`):**

| Mudança | Para quê |
|---|---|
| Tabela `organizador` (`sigla`, `nome`, `ativo`, `ordem`) com FCI, FCI-EXT, IAM e LAB-FCI | Lista fixa de quem organiza o evento. O sistema só lê; o organizador escolhe |
| `evento.organizador_id` (opcional) | Eventos antigos ficam sem ("Organizador não informado" no front) |
| `evento.imagem_url` e `espaco.imagem_url` (opcionais) | Endereço público da foto de capa |

**Rotas novas:**

| Rota | Quem | O que faz |
|---|---|---|
| `GET /api/organizadores` | Qualquer pessoa logada | Organizadores ativos, na ordem do campo `ordem` |
| `POST /api/imagens` (multipart: `arquivo`, `pasta`) | ORGANIZADOR | Manda a foto para o Supabase Storage e devolve `{ "url": ... }` |
| `GET /api/espacos/disponiveis` | ORGANIZADOR | Locais livres num período (F03 da visão e escopo) |

**Imagens no Supabase Storage.** O arquivo vai para um bucket **público** pela API REST do Storage, sem SDK, usando a chave *service_role*, que fica só no servidor. No banco fica só o endereço. Decisões:

- O formato é conferido pelos **primeiros bytes** do arquivo (JPG, PNG ou WebP), não pela extensão nem pelo `Content-Type`, que quem envia controla. Limite de 5 MB.
- O nome no Storage é sempre gerado pelo servidor: `{pasta}/{UUID}.{extensão}`.
- Ao gravar `imagemUrl` num evento ou espaço, só são aceitos endereços deste bucket com caminho nesse formato. Isso impede gravar link de qualquer site.
- `imagemUrl` nulo mantém a foto atual (o front antigo não apaga nada ao editar); `removerImagem: true` tira a foto; `imagemUrl` tem prioridade se vierem os dois.
- Ao trocar ou remover, o arquivo antigo é apagado do Storage **depois do commit**. Uma falha aqui só gera log.
- Sem as variáveis do Storage, `POST /api/imagens` responde 503 e o resto do sistema funciona.

**Disponibilidade de locais.** `GET /api/espacos/disponiveis?dataInicio=&horaInicio=&dataFim=&horaFim=&capacidadeMinima=&ignorarSessaoId=` devolve os espaços **ATIVOS** sem sessão sobreposta. A consulta usa SQL nativo sobre a coluna `periodo` com o operador `&&`, a **mesma regra do `EXCLUDE`** do banco (intervalo semiaberto: uma sessão que termina às 19h não conflita com outra que começa às 19h). Espaço online sempre aparece, porque não tem conflito nem limite físico. A ordem é físicos e híbridos do menor para o maior (o menor que serve primeiro), depois os online. `ignorarSessaoId` serve para a tela de edição não acusar conflito da sessão com ela mesma.

**Campos novos nas respostas:** `EventoResponse` (`organizadorId`, `organizadorSigla`, `organizadorNome`, `imagemUrl`), `EspacoResponse` (`imagemUrl`), `SessaoResponse` (`espacoTipo`, `espacoCapacidade`), `CatalogoEventoResponse` (`imagemUrl`, `organizadorSigla`, `organizadorNome`), `CatalogoSessaoResponse` (`eventoImagemUrl`, `espacoImagemUrl`, `organizadorNome`, `predioNome`, `campusNome`), `DashboardEventoResponse` (`imagemUrl`, `organizadorNome`) e `MinhaInscricaoResponse` (`eventoImagemUrl`, `espacoImagemUrl`). O catálogo e o dashboard carregam evento, organizador, espaço, prédio e campus numa consulta só (`join fetch`), sem N+1.

**Front servido de outra pasta (desenvolvimento).** A cadeia de segurança das páginas libera qualquer arquivo estático (`permitAll`), venha ele de `classpath:/static/` ou de outra pasta configurada em `spring.web.resources.static-locations`. Quem protege os dados é a API.

## 13. Sprint 4 — presença, participação online, materiais, certificados e relatórios

Detalhes de cada rota em [api-sprint4.md](api-sprint4.md). Migração: `V5__presenca_materiais_certificados.sql`.

### 13.1 Modelo
- `usuario`: `ra` (8 dígitos, único) e `modalidade` (`PRESENCIAL`/`EAD`).
- `inscricao`: `modo` (`PRESENCIAL`/`ONLINE`), `entrada_em`, `saida_em`, `presenca_metodo` (`CARTAO`, `MANUAL`,
  `CODIGO_ONLINE`), `presenca_registrada_por_id`, `ra_externo` (extra sem conta), `ausente_em`,
  `codigos_informados`; status novo `AUSENTE`.
- `sessao`: `tolerancia_ativa`, `tolerancia_minutos`, `vagas_liberadas_em`, `carga_horaria`, `codigos_exigidos`.
- Tabelas novas: `codigo_presenca`, `presenca_codigo`, `material`, `voluntario_sessao`, `certificado`.

### 13.2 Como as regras são garantidas
| Regra | Onde |
|---|---|
| Só o presencial ocupa vaga | `InscricaoService.contarVagasOcupadas` (conta `CONFIRMADA` + `PRESENCIAL`) |
| Duas leituras na porta não pegam a mesma vaga | `PresencaService` trava a linha da sessão (`findComBloqueioById`), como nas inscrições |
| Mesmo código não conta duas vezes | trava da inscrição + `uk_presenca_codigo` no banco |
| Um RA por conta; um extra por RA na sessão | `uk_usuario_ra`, `uk_inscricao_ativa_ra_externo` |
| Certificado não duplica | checagem na emissão + `uk_certificado_participante` / `uk_certificado_voluntario` |
| Tolerância | `ToleranciaAgendador` (a cada minuto) **e** conferência a cada leitura na porta, então não depende só do agendador (o Render grátis "dorme") |
| Arquivo enviado é o que diz ser | `FormatoMaterial` lê a assinatura (PDF, PNG/JPG/WebP, ZIP com `ppt/presentation.xml`) |
| Materiais privados | bucket privado + link assinado de 5 minutos |

### 13.3 Certificados e relatórios em PDF
`openhtmltopdf` (XHTML + CSS 2.1 → PDF, sobre PDFBox) e `zxing` (QR Code). O modelo do certificado é um arquivo
HTML com marcadores (`templates/certificado.html`): trocar o visual não exige mexer em Java. Os dados impressos
são copiados para a tabela `certificado` na emissão, então o certificado continua igual e verificável mesmo se a
sessão mudar depois.

### 13.4 Permissões novas
- ASSISTENTE/ORGANIZADOR: `/api/assistente/**` (porta, extras, inscrição na hora, busca, códigos online).
- ORGANIZADOR: `/api/gestao/**` (tolerância, liberar vagas, materiais, voluntários, emissão, relatórios),
  `PUT /api/usuarios/{id}/perfil`.
- Logado: `PUT /api/auth/perfil`, `POST /api/inscricoes/{id}/codigo`, `/api/certificados/**`.
- Público: `GET /api/publico/**` (validação e PDF do certificado) e a página `/validar-certificado.html`.
