# Configuração da Sprint 3 — login, e-mail, Microsoft e imagens

Tudo aqui é configurado por **variáveis de ambiente** (no PowerShell para rodar local, e na aba **Environment** do Render para o site no ar). Nada disso vai para o Git.

O sistema **sobe sem nenhuma delas** (além das do banco): o login por e-mail e senha funciona, o e-mail fica só registrado no log e o botão da Microsoft não aparece. Cada configuração abaixo liga uma parte.

| Variável | Para quê | Obrigatória? |
|---|---|---|
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | Banco (Supabase) — as mesmas da Sprint 2 | Sim |
| `JWT_SECRET` | Segredo que assina os tokens de login | **Sim no Render** (local pode ficar sem) |
| `APP_URL` | Endereço do site, usado no link dos e-mails | Recomendada |
| `BREVO_API_KEY`, `EMAIL_REMETENTE` | Envio de e-mails (fila de espera, cancelamentos) | Opcional |
| `EMAIL_REMETENTE_NOME` | Nome que aparece como remetente (padrão: "Auditório Inteligente") | Opcional |
| `MICROSOFT_CLIENT_ID`, `MICROSOFT_CLIENT_SECRET` | Botão "Entrar com Microsoft" | Opcional |
| `MICROSOFT_TENANT` | Quais contas Microsoft podem entrar (padrão: `common`) | Opcional |
| `FRONTEND_URL` | Só quando o front definitivo rodar em outro endereço | Opcional |
| `CORS_ORIGENS` | Origens liberadas para esse front separado (padrão: todas) | Opcional |
| `SUPABASE_URL`, `SUPABASE_SERVICE_ROLE_KEY` | Envio de fotos de evento e espaço (Supabase Storage) | Opcional |
| `SUPABASE_BUCKET` | Nome do bucket das fotos (padrão: `imagens`) | Opcional |

---

## 1. Contas de organizador

A migração `V3__usuarios_e_inscricoes.sql` cria uma conta de **organizador** para cada integrante do grupo:

| Nome | Login |
|---|---|
| Henrique Storai | `henrique.storai@auditorio.local` |
| Pedro Kihara | `pedro.kihara@auditorio.local` |
| Gabriel Athia | `gabriel.athia@auditorio.local` |
| André Contarelli | `andre.contarelli@auditorio.local` |
| Gabriel Gabriel | `gabriel.gabriel@auditorio.local` |

**Senha inicial de todos: `Organizador@2026`.** Ela está no repositório, então **cada um troca no primeiro acesso** (botão "Trocar senha", no topo).

Quem não é organizador cria a própria conta na tela de login ("Criar conta") e entra como **participante**. Para transformar alguém em **assistente** (o monitor que registra extras na porta), um organizador muda o papel na aba **Usuários**.

---

## 2. `JWT_SECRET` (obrigatório no Render)

É o segredo que assina os tokens de login. Quem tiver esse segredo consegue fabricar um token de organizador, então ele **não pode** ser o valor padrão de desenvolvimento no site que está no ar.

Para gerar um valor aleatório no PowerShell:

```powershell
[Convert]::ToBase64String((1..48 | ForEach-Object { Get-Random -Maximum 256 }) -as [byte[]])
```

Copie o resultado para a variável `JWT_SECRET` no Render. Se um dia trocar esse valor, todo mundo precisa entrar de novo (os tokens antigos deixam de valer).

---

## 3. E-mail com o Brevo

Usamos a **API** do Brevo (não SMTP) porque o plano grátis do Render pode bloquear as portas de SMTP. O plano grátis do Brevo envia até 300 e-mails por dia.

1. Crie uma conta em **https://www.brevo.com** (pode ser com o Gmail do grupo).
2. Cadastre o **remetente**: menu do canto superior direito → **Senders, Domains & Dedicated IPs** → **Senders** → **Add a sender**. Use um e-mail que vocês leem (ex.: o Gmail do grupo) e confirme pelo código que chega nele.
3. Gere a **chave da API**: menu do canto superior direito → **SMTP & API** → aba **API Keys** → **Generate a new API key**. Copie a chave na hora, porque ela só aparece uma vez.
4. Configure as variáveis:
   - `BREVO_API_KEY` = a chave (começa com `xkeysib-`)
   - `EMAIL_REMETENTE` = o e-mail cadastrado no passo 2
   - `APP_URL` = `https://auditorio-inteligente.onrender.com` (no Render) ou `http://localhost:8080` (local)

Para testar: entre numa sessão de 1 vaga com dois alunos (o segundo vai para a fila), cancele a inscrição do primeiro e veja se o segundo recebe o e-mail. No log aparece `E-mail enviado para ...`. Se aparecer `[e-mail desligado]`, alguma das duas variáveis está faltando.

> Sem domínio próprio, e-mails enviados "em nome" de um Gmail costumam cair no **spam**. Para a demonstração, avise para olharem lá. A notificação dentro do sistema (o sininho) chega de qualquer jeito.

---

## 4. Login com a Microsoft

### 4.1 Registrar o app no Microsoft Entra ID (antigo Azure AD)

1. Entre em **https://entra.microsoft.com** (ou **https://portal.azure.com**) e vá em **Identity → Applications → App registrations → New registration**.
2. Preencha:
   - **Name:** `Auditório Inteligente`
   - **Supported account types:** *Accounts in any organizational directory and personal Microsoft accounts*
   - **Redirect URI:** plataforma **Web**, endereço `https://auditorio-inteligente.onrender.com/login/oauth2/code/microsoft`
3. Clique em **Register**. Na tela que abrir, copie o **Application (client) ID**.
4. Ainda no app, vá em **Authentication → Add URI** e adicione também `http://localhost:8080/login/oauth2/code/microsoft` (para testar localmente).
5. Vá em **Certificates & secrets → New client secret**, dê um nome e uma validade, e copie a coluna **Value** (não o "Secret ID"). Ela só aparece uma vez.

### 4.2 Configurar as variáveis

- `MICROSOFT_CLIENT_ID` = o Application (client) ID
- `MICROSOFT_CLIENT_SECRET` = o Value do passo 5
- `MICROSOFT_TENANT` = `common` (padrão)

Reinicie o sistema. O botão **Entrar com Microsoft** aparece na tela de login.

### 4.3 Como funciona

1. O botão leva para `/oauth2/authorization/microsoft`, que redireciona para a página de login da Microsoft.
2. Depois do login, a Microsoft volta para `/login/oauth2/code/microsoft`.
3. O sistema procura a pessoa pela conta Microsoft. Se for a primeira vez, cria um **participante** novo com o e-mail da conta Microsoft.
4. O sistema gera o **mesmo token** do login por senha e volta para a tela inicial já logado.

**Contas com o mesmo e-mail não são unidas.** Se já existe uma conta com senha usando aquele e-mail, o login Microsoft é recusado com a mensagem "Entre com e-mail e senha". É de propósito: com o tenant `common`, a Microsoft aceita contas de qualquer organização, e o e-mail declarado por uma organização qualquer não é garantido. Se o sistema unisse as contas pelo e-mail, alguém poderia criar uma organização própria no Entra ID, declarar o e-mail de outra pessoa e entrar na conta dela (ataque conhecido como *nOAuth*).

Um organizador pode entrar com a conta Microsoft dele: basta entrar uma vez pelo botão (vira uma conta de participante, separada da conta `@auditorio.local`) e outro organizador mudar o papel dessa conta na aba **Usuários**.

### 4.4 Limitações conhecidas

- **Contas do Mackenzie (`@mackenzista.com.br`):** a TI do Mackenzie pode exigir **aprovação de administrador** para apps externos. Se aparecer "Precisa de aprovação do administrador", o login com conta pessoal (outlook/hotmail) continua funcionando. Liberar as contas do Mackenzie depende da TI.
- **Registrar o app:** se a sua conta não tiver permissão para criar app registrations, tente com uma conta pessoal da Microsoft.
- **Só contas do Mackenzie:** com o ID do tenant do Mackenzie em `MICROSOFT_TENANT` (em vez de `common`), só contas da instituição entram. Isso também precisa da TI.

---

## 4A. Fotos de evento e espaço (Supabase Storage)

As fotos ficam no **Storage** do mesmo projeto Supabase do banco. Sem estas variáveis, o envio de foto responde "O envio de imagens não está configurado neste servidor." e o resto funciona normalmente.

### 4A.1 Criar o bucket

1. No painel do Supabase, abra o projeto e vá em **Storage**.
2. Clique em **New bucket**.
3. **Name:** `imagens`. Ligue a opção **Public bucket**. Se aparecerem as opções de limite, use **5 MB** e os tipos `image/jpeg, image/png, image/webp`.
4. Clique em **Create bucket**.

"Público" quer dizer que qualquer pessoa com o endereço consegue **ver** a foto, o que é o esperado para capas de evento. **Enviar** e **apagar** continuam exigindo a chave do servidor.

### 4A.2 Pegar a URL e a chave

1. Em **Project Settings → API** (ou **Data API**), copie a **Project URL**, no formato `https://<id-do-projeto>.supabase.co`.
2. Em **Project Settings → API Keys**, copie a chave **service_role** (aba *Legacy API keys*, começa com `eyJ`) ou uma **secret key** nova (começa com `sb_secret_`). As duas funcionam.

> Essa chave ignora todas as regras de acesso do Supabase. Ela fica **só** nas variáveis do servidor: nunca no front, nunca no Git, nunca colada em conversa.

### 4A.3 Configurar as variáveis

| Variável | Valor |
|---|---|
| `SUPABASE_URL` | `https://<id-do-projeto>.supabase.co` |
| `SUPABASE_SERVICE_ROLE_KEY` | a chave do passo 4A.2 |
| `SUPABASE_BUCKET` | `imagens` (só precisa se usar outro nome) |

Para testar: entre como organizador e envie uma foto pelo front novo. O arquivo aparece em **Storage → imagens → eventos** (ou `espacos`).

---

## 5. Render

Na aba **Environment** do serviço, além das três variáveis do banco, adicione pelo menos:

- `JWT_SECRET` (gerado no passo 2)
- `APP_URL` = `https://auditorio-inteligente.onrender.com`

E, se configurou: `BREVO_API_KEY`, `EMAIL_REMETENTE`, `MICROSOFT_CLIENT_ID`, `MICROSOFT_CLIENT_SECRET`.

O fuso horário do servidor já é fixado em `America/Sao_Paulo` pelo próprio sistema. Sem isso, como o Render roda em UTC, "a sessão já começou?" erraria em 3 horas.

---

## 6. Rodar localmente (PowerShell)

```powershell
cd C:\Dev\g10\backend
$env:DB_URL="jdbc:postgresql://aws-0-us-east-1.pooler.supabase.com:5432/postgres?sslmode=require"
$env:DB_USERNAME="postgres.wxpefjekoksalxmlmrwx"
$env:DB_PASSWORD="sua-senha"
# opcionais:
# $env:BREVO_API_KEY="xkeysib-..."
# $env:EMAIL_REMETENTE="grupo@gmail.com"
# $env:MICROSOFT_CLIENT_ID="..."
# $env:MICROSOFT_CLIENT_SECRET="..."
# $env:SUPABASE_URL="https://<id-do-projeto>.supabase.co"
# $env:SUPABASE_SERVICE_ROLE_KEY="..."
mvn spring-boot:run
```

Na primeira vez, o Flyway aplica a `V3` sozinho e cria as tabelas `usuario`, `inscricao` e `notificacao` no Supabase.
