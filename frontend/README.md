# Auditório Inteligente · front-end

Front novo do Auditório Inteligente (Mackenzie FCI). É HTML, CSS e JavaScript puro, sem build: o próprio Spring Boot do back-end serve os arquivos de `app/`.

| Pasta | O que tem |
|---|---|
| `app/` | O front de verdade (vai para `backend/src/main/resources/static/` depois do vídeo) |
| `app/css/` | `tokens.css` e `components.css` (design system) e `app.css` (telas) |
| `app/js/base.js` | API, rotas, diálogos, avisos e formatação |
| `app/js/telas/` | `participante.js` (catálogo, minhas inscrições, avisos), `gestao.js` (visão geral, eventos, sessões, inscritos), `locais.js` (locais, usuários, porta do evento) |
| `app/js/inicio.js` | Login, menu por papel e inicialização |
| `docs/prompt-backend-sprint3.md` | O que o back-end precisa mudar para o front usar tudo |
| `dev/` | Servidor com dados de exemplo, para ver as telas sem o back |
| `prototipos/` | Marca, navegação, protótipo de gestão e documentação do design system |

## Testar com o back-end em `localhost:8080`

O back serve esta pasta no lugar do `static/` antigo. O que não existir aqui (como `/demo-concorrencia.html`) continua vindo do `static/`.

```powershell
cd C:\Dev\g10\backend
$env:DB_URL="jdbc:postgresql://<host-do-session-pooler>:5432/postgres?sslmode=require"
$env:DB_USERNAME="postgres.<id-do-projeto>"
$env:DB_PASSWORD="<senha>"
$env:SPRING_WEB_RESOURCES_STATICLOCATIONS="file:C:/Dev/frontend/app/,classpath:/static/"
mvn spring-boot:run
```

Abra `http://localhost:8080`. Como o navegador pode guardar a versão antiga, use **Ctrl+F5** na primeira vez.

### O que funciona antes e depois das mudanças do back

O front funciona com a API de hoje. As partes novas aparecem sozinhas quando o back tiver as rotas do `docs/prompt-backend-sprint3.md`:

| Recurso | Com a API de hoje | Depois do prompt |
|---|---|---|
| Organizador do evento | O campo não aparece | Lista para escolher e nome no catálogo |
| Fotos de evento e espaço | Capas ilustradas; ao enviar foto, aviso de que o servidor ainda não aceita | Envio para o Supabase Storage |
| Locais livres na sessão | Lista todos os locais ativos; o conflito é checado ao salvar | Só os locais livres no horário e com a capacidade pedida |
| Prédio e campus no catálogo | Só o nome do espaço | Espaço, prédio e campus |

## Ver as telas sem o back (dados de exemplo)

```powershell
cd C:\Dev\frontend
powershell -ExecutionPolicy Bypass -File dev\servidor.ps1
```

Abra `http://localhost:5173`. Para entrar direto, rode no console do navegador `localStorage.setItem("auditorio.token","x")` e recarregue: o usuário de exemplo é organizador. Os dados ficam em `dev/mock/` (gerados por `bash dev/gerar-mock.sh`). Nada é gravado.

## Roteiro rápido de teste (com o back)

1. **Login** com e-mail e senha, **Criar conta** (entra como participante) e **Trocar senha** no menu do nome.
2. **Organizador:**
   - Visão geral: números e eventos abertos.
   - Eventos → Novo evento → salvar → Nova sessão, com local e vagas. Tente pôr duas sessões no mesmo local e horário para ver a recusa.
   - Aba Inscritos: filtros, cancelar uma inscrição e baixar o CSV.
   - Cancelar um evento com sessões, informando o motivo.
3. **Locais:** criar um campus, um prédio e um espaço (físico e online) e marcar um espaço como inativo.
4. **Usuários:** promover alguém a assistente. A pessoa recarrega a página e passa a ver a Porta do evento.
5. **Participante (janela anônima):**
   - Catálogo: filtros e "Só com vagas".
   - Inscrever-se; entrar na fila de uma sessão lotada; cancelar.
   - Minhas inscrições e o sino de avisos.
6. **Celular** (F12 → modo dispositivo): catálogo, minhas inscrições e porta do evento.

## Publicar (só depois do vídeo da Sprint 3)

Copiar o conteúdo de `app/` para `backend/src/main/resources/static/`, mantendo `demo-concorrencia.html`, e fazer o deploy de sempre. Os arquivos antigos (`js/app.js`, `js/inscricoes.js`, `js/auth.js`, `css/style.css`) podem ser apagados.
