# Prompt para o back-end: suporte ao front novo (Sprint 3)

> Copie tudo abaixo da linha e cole na conversa do back-end.

---

Oi! Vou trocar o front simples que hoje fica em `backend/src/main/resources/static/` por um front novo, feito numa conversa separada. Ele usa a mesma API e o mesmo login por token. Para as telas novas funcionarem, preciso de algumas mudanças no back-end. A lista está abaixo, com os nomes de campos e rotas que o front novo já espera.

## Regras para esta mudança

1. **Não quebre o site em produção.** Amanhã cedo eu gravo o vídeo da Sprint 3 com o front antigo, no Render. Todos os campos novos são **opcionais**: o front antigo continua funcionando sem mandar nada novo.
2. **Não envie nada para o repositório de deploy (`deploy`) nem para o `origin`** até eu avisar. Por enquanto é tudo local, em `C:\Dev\g10`, numa branch nova `front-novo` criada a partir da `SPRINT3`.
3. Banco: crie **uma migração nova `V4__organizadores_imagens.sql`**. Não edite V1, V2 nem V3.
4. `mvn test` e `mvn verify` continuam passando. Acrescente testes para o que for regra (validações, disponibilidade).
5. Mantenha o padrão do projeto: mensagens de erro em português, para o usuário final, no campo `mensagem` (pelo `ApiExceptionHandler`), e 409 para regra de negócio.

---

## 1. Organizadores (lista fixa no banco)

O evento passa a ter quem organiza (FCI, IAM etc.). É uma lista fixa, guardada no banco, que o organizador só escolhe.

**Banco (V4):**

```sql
create table organizador (
  id     bigserial primary key,
  sigla  varchar(20)  not null unique,
  nome   varchar(150) not null,
  ativo  boolean      not null default true,
  ordem  int          not null default 0
);

insert into organizador (sigla, nome, ordem) values
  ('FCI',      'Faculdade de Computação e Informática', 1),
  ('FCI-EXT',  'Coordenação de Extensão da FCI',        2),
  ('IAM',      'Centro Mackenzie de Inteligência Artificial', 3),
  ('LAB-FCI',  'Laboratório de Pesquisa da FCI',        4);

alter table evento add column organizador_id bigint references organizador(id);
```

Eventos que já existem ficam com `organizador_id` nulo (o front mostra "Organizador não informado").

**API:**

- `GET /api/organizadores` → `[{ id, sigla, nome }]`, só os ativos, ordenados por `ordem`. Liberado para qualquer usuário logado.
- `EventoRequest` ganha `Long organizadorId` (opcional). Se vier, precisa existir e estar ativo; senão, 400 com "Organizador não encontrado". Nulo significa "sem organizador": o front novo sempre manda o campo, inclusive nulo quando a pessoa escolhe "Não informar".
- `EventoResponse` ganha `organizadorId`, `organizadorSigla`, `organizadorNome`.

## 2. Imagens de evento e de espaço (Supabase Storage)

Cada evento e cada espaço pode ter uma foto de capa. O arquivo fica no **Supabase Storage**. O banco guarda só o endereço público.

**Banco (V4):**

```sql
alter table evento add column imagem_url varchar(500);
alter table espaco add column imagem_url varchar(500);
```

**Envio do arquivo:** `POST /api/imagens` (multipart), só **ORGANIZADOR**.

- Campos: `arquivo` (o arquivo) e `pasta` (`eventos` ou `espacos`).
- Aceitar só **JPG, PNG e WebP**, conferindo os primeiros bytes do arquivo, e não só a extensão ou o `Content-Type`. Até **5 MB**. Fora disso, 400 com "Envie uma imagem JPG, PNG ou WebP de até 5 MB."
- Nome no Storage: `{pasta}/{UUID}.{extensão}`.
- Envio pela API REST do Storage (sem SDK):
  `POST {SUPABASE_URL}/storage/v1/object/{bucket}/{caminho}`
  com os cabeçalhos `Authorization: Bearer {SUPABASE_SERVICE_ROLE_KEY}`, `apikey: {SUPABASE_SERVICE_ROLE_KEY}`, `Content-Type` do arquivo e `x-upsert: false`.
- Resposta: `201 { "url": "{SUPABASE_URL}/storage/v1/object/public/{bucket}/{caminho}" }`.
- Sem as variáveis configuradas: 503 com "O envio de imagens não está configurado neste servidor." O resto do sistema funciona normalmente.
- `spring.servlet.multipart.max-file-size` e `max-request-size` em 5MB.

**Novas variáveis de ambiente** (todas opcionais; documentar em `docs/configuracao-sprint3.md`):

| Variável | Exemplo |
|---|---|
| `SUPABASE_URL` | `https://<id-do-projeto>.supabase.co` |
| `SUPABASE_SERVICE_ROLE_KEY` | chave *service_role* (Project Settings → API). **Nunca no front nem no Git** |
| `SUPABASE_BUCKET` | `imagens` (padrão) |

Inclua no documento o passo a passo para criar o bucket **público** `imagens` no painel do Supabase (Storage → New bucket → Public).

**Gravar a imagem no evento e no espaço:**

- `EventoRequest` e `EspacoRequest` ganham `String imagemUrl` e `Boolean removerImagem` (os dois opcionais).
  - `imagemUrl` preenchido: só aceite endereços que comecem com `{SUPABASE_URL}/storage/v1/object/public/{bucket}/`. Outro endereço → 400 "Imagem inválida.". Isso evita gravar link de qualquer site.
  - `imagemUrl` nulo **mantém a imagem atual**. É o que garante que o front antigo, que não manda o campo, não apague a foto ao editar.
  - `removerImagem: true` → grava nulo.
- (Opcional, se for simples) ao trocar ou remover, apagar o arquivo antigo do Storage com `DELETE {SUPABASE_URL}/storage/v1/object/{bucket}/{caminho}`. Uma falha aqui só gera log; nunca impede salvar.
- `EventoResponse` e `EspacoResponse` ganham `imagemUrl`.

## 3. Consulta de disponibilidade de locais (F03 da visão e escopo)

Hoje o organizador só descobre o conflito de horário ao salvar a sessão. A visão e escopo pede consultar antes (F03 e Fluxo A: "cadastra um local, consulta sua disponibilidade, cria um evento...").

`GET /api/espacos/disponiveis?dataInicio=2026-11-24&horaInicio=19:00&dataFim=2026-11-24&horaFim=21:00&capacidadeMinima=100&ignorarSessaoId=12`, só **ORGANIZADOR**.

- Devolve os espaços **ATIVOS** sem sessão com período sobreposto, usando a mesma regra de sobreposição da `SessaoService` e do `EXCLUDE`.
- `capacidadeMinima` (opcional): filtra físicos e híbridos por `capacidade >= capacidadeMinima`. Espaço **ONLINE** sempre aparece, porque não tem conflito nem limite físico.
- `ignorarSessaoId` (opcional): ao editar uma sessão, não contar ela mesma como conflito.
- Ordem: físicos e híbridos por capacidade crescente (o menor que serve primeiro), depois os online.
- Resposta: lista de `EspacoResponse`, que já inclui `imagemUrl`. Lista vazia é resposta válida: o front mostra "Nenhum local livre nesse horário".
- Período inválido (fim antes do início) → 400.

## 4. Campos extras nas respostas que o front novo usa

Só acrescentar campos. Nada é removido nem renomeado.

| DTO | Campos novos |
|---|---|
| `CatalogoEventoResponse` | `imagemUrl`, `organizadorSigla`, `organizadorNome` |
| `CatalogoSessaoResponse` | `eventoImagemUrl`, `espacoImagemUrl`, `organizadorNome`, `predioNome`, `campusNome` (nulos para espaço online) |
| `DashboardEventoResponse` | `imagemUrl`, `organizadorNome` |
| `MinhaInscricaoResponse` | `eventoImagemUrl`, `espacoImagemUrl` |
| `SessaoResponse` | `espacoTipo`, `espacoCapacidade` (para o formulário mostrar o limite do local) |

Cuidado com consultas N+1 ao montar o catálogo e o dashboard: se precisar, use `join fetch` em espaço, prédio, campus e organizador.

## 5. Servir o front novo em `localhost:8080` (sem mudar código)

Hoje à noite vou testar o front novo localmente, servido pelo próprio Spring Boot. Ele fica em `C:\Dev\frontend\app`. Para não copiar arquivos a cada mudança, vou subir o back com esta variável:

```powershell
$env:SPRING_WEB_RESOURCES_STATICLOCATIONS="file:C:/Dev/frontend/app/,classpath:/static/"
```

A pasta do front vem primeiro, então o `index.html` novo vence o antigo. O que não existir lá (por exemplo, `/demo-concorrencia.html`) continua vindo do `static/` original.

Por favor, confirme que nada no `SecurityConfig` ou em outro lugar impede isso. Hoje está `permitAll` para as páginas e a API barra por papel. Se precisar, ajuste o `SecurityConfig` para continuar liberando qualquer arquivo estático. **Não** mova o front para o `static/` agora: isso fica para depois do vídeo.

## 6. Documentação

- `docs/arquitetura.md`: novas rotas (`/api/organizadores`, `/api/imagens`, `/api/espacos/disponiveis`), a tabela `organizador` e a decisão do Storage, na seção da Sprint 3 ou numa "12.7".
- `docs/configuracao-sprint3.md`: variáveis do Supabase Storage e como criar o bucket.
- `README.md`: citar o front novo e a variável `SPRING_WEB_RESOURCES_STATICLOCATIONS` para desenvolvimento.

## 7. Fica para a etapa final (não fazer agora)

Horas complementares, evento em rascunho, TIA e vínculo do participante, mudanças em e-mail/SMS (Brevo), login Microsoft e tudo de check-in e certificação.

## Ao terminar, me devolva

1. O resumo do que mudou, arquivo por arquivo.
2. O **JSON de exemplo** de cada resposta que mudou: `GET /api/eventos`, `GET /api/espacos`, `GET /api/catalogo/eventos`, `GET /api/catalogo/sessoes`, `GET /api/gestao/dashboard`, `GET /api/inscricoes/minhas`, `GET /api/organizadores`, `GET /api/espacos/disponiveis`, `POST /api/imagens`. Vou repassar ao front para conferir os nomes.
3. O resultado de `mvn test` (e de `mvn verify`, se o Docker estiver aberto).
4. Os comandos PowerShell para subir local com as variáveis novas.
