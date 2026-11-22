# API para o front novo — exemplos de resposta

Exemplos das respostas que mudaram ou são novas. Os campos novos estão marcados com `// novo`; **os comentários não fazem parte do JSON**. Nenhum campo antigo foi removido ou renomeado.

Formatos: datas `"2026-11-24"`, horas `"19:00:00"`, instantes `"2026-11-05T22:10:00Z"` (UTC). Campos opcionais sem valor vêm como `null`.

Erros sempre neste formato:

```json
{ "timestamp": "2026-11-05T22:10:00Z", "status": 400, "erro": "Bad Request", "mensagem": "Organizador não encontrado." }
```

---

## GET /api/organizadores

Qualquer pessoa logada. Só os ativos, na ordem do campo `ordem`.

```json
[
  { "id": 1, "sigla": "FCI",     "nome": "Faculdade de Computação e Informática" },
  { "id": 2, "sigla": "FCI-EXT", "nome": "Coordenação de Extensão da FCI" },
  { "id": 3, "sigla": "IAM",     "nome": "Centro Mackenzie de Inteligência Artificial" },
  { "id": 4, "sigla": "LAB-FCI", "nome": "Laboratório de Pesquisa da FCI" }
]
```

## POST /api/imagens

Só ORGANIZADOR. `multipart/form-data` com os campos `arquivo` (o arquivo) e `pasta` (`eventos` ou `espacos`).

**201**

```json
{ "url": "https://abcd1234.supabase.co/storage/v1/object/public/imagens/eventos/0b8f7c3e-1d2a-4c5b-9e6f-7a8b9c0d1e2f.jpg" }
```

| Status | Quando | `mensagem` |
|---|---|---|
| 400 | Não é JPG/PNG/WebP (pelos primeiros bytes), vazio ou maior que 5 MB | `Envie uma imagem JPG, PNG ou WebP de até 5 MB.` |
| 400 | `pasta` diferente de `eventos`/`espacos` | `Pasta inválida. Use "eventos" ou "espacos".` |
| 502 | O Supabase Storage recusou ou não respondeu | `Não foi possível enviar a imagem agora. Tente de novo em instantes.` |
| 503 | Storage não configurado no servidor | `O envio de imagens não está configurado neste servidor.` |

Arquivos bem maiores que o limite podem ter a conexão cortada antes da resposta. Confira o tamanho no navegador antes de enviar.

## Gravar organizador e imagem: POST/PUT /api/eventos e /api/espacos

Campos novos no corpo, todos opcionais:

```json
{
  "titulo": "Semana da Computação",
  "descricao": "Palestras e oficinas",
  "dataInicio": "2026-11-24",
  "dataFim": "2026-11-26",
  "organizadorId": 1,
  "imagemUrl": "https://abcd1234.supabase.co/storage/v1/object/public/imagens/eventos/0b8f7c3e-1d2a-4c5b-9e6f-7a8b9c0d1e2f.jpg",
  "removerImagem": false
}
```

- `organizadorId` nulo deixa o evento **sem organizador** ("Não informar"). Mande sempre o campo, inclusive ao editar: se ele faltar, o evento também fica sem organizador. Inexistente ou desativado → **400** `Organizador não encontrado.`
- `imagemUrl` nulo mantém a foto atual. Só são aceitos endereços devolvidos por `POST /api/imagens` → senão **400** `Imagem inválida.`
- `removerImagem: true` tira a foto. Se vierem `imagemUrl` e `removerImagem: true`, vale a imagem nova.
- Espaço: os mesmos `imagemUrl` e `removerImagem` (não tem organizador).

## GET /api/eventos

```json
[
  {
    "id": 12,
    "titulo": "Semana da Computação",
    "descricao": "Palestras e oficinas",
    "dataInicio": "2026-11-24",
    "dataFim": "2026-11-26",
    "status": "ABERTO",
    "statusExibicao": "ABERTO",
    "motivoCancelamento": null,
    "canceladoEm": null,
    "organizadorId": 1,                                   // novo
    "organizadorSigla": "FCI",                            // novo
    "organizadorNome": "Faculdade de Computação e Informática", // novo
    "imagemUrl": "https://abcd1234.supabase.co/storage/v1/object/public/imagens/eventos/0b8f7c3e-1d2a-4c5b-9e6f-7a8b9c0d1e2f.jpg" // novo
  }
]
```

## GET /api/espacos

```json
[
  {
    "id": 3,
    "nome": "Auditório Ruy Barbosa",
    "tipo": "FISICO",
    "predioId": 1,
    "predioNome": "Prédio 31",
    "capacidade": 150,
    "recursos": ["multimidia", "som"],
    "plataformaOnline": null,
    "linkOnline": null,
    "status": "ATIVO",
    "statusExibicao": "ATIVO",
    "observacao": null,
    "imagemUrl": "https://abcd1234.supabase.co/storage/v1/object/public/imagens/espacos/5d1e2f3a-4b5c-4d6e-8f70-81a2b3c4d5e6.webp" // novo
  }
]
```

`statusExibicao` é `ATIVO`, `OCUPADO` (tem sessão acontecendo agora) ou `INATIVO`.

## GET /api/espacos/disponiveis

Só ORGANIZADOR.

```
/api/espacos/disponiveis?dataInicio=2026-11-24&horaInicio=19:00&dataFim=2026-11-24&horaFim=21:00&capacidadeMinima=100&ignorarSessaoId=12
```

| Parâmetro | Obrigatório | Observação |
|---|---|---|
| `dataInicio`, `dataFim` | Sim | `AAAA-MM-DD` |
| `horaInicio`, `horaFim` | Sim | `HH:mm` |
| `capacidadeMinima` | Não | Filtra físicos e híbridos. Online sempre aparece |
| `ignorarSessaoId` | Não | Ao editar uma sessão, ela não conta como conflito com ela mesma |

Resposta: lista no mesmo formato de `GET /api/espacos`, já ordenada (físicos e híbridos do menor para o maior, depois os online). **Lista vazia** é uma resposta válida: "Nenhum local livre nesse horário".

```json
[
  { "id": 3, "nome": "Auditório Ruy Barbosa", "tipo": "FISICO", "predioId": 1, "predioNome": "Prédio 31", "capacidade": 150, "recursos": [], "plataformaOnline": null, "linkOnline": null, "status": "ATIVO", "statusExibicao": "ATIVO", "observacao": null, "imagemUrl": null },
  { "id": 7, "nome": "Sala virtual - Teams", "tipo": "ONLINE", "predioId": null, "predioNome": null, "capacidade": null, "recursos": [], "plataformaOnline": "Teams", "linkOnline": "https://teams.microsoft.com/...", "status": "ATIVO", "statusExibicao": "ATIVO", "observacao": null, "imagemUrl": null }
]
```

Erros: fim antes (ou igual) ao início → **400** `Período inválido: o fim precisa ser depois do início.`; parâmetro faltando ou com formato errado → **400** `Parâmetro "horaInicio" ausente ou em formato inválido.`

## GET /api/sessoes (e a resposta de POST/PUT /api/sessoes)

```json
{
  "id": 40,
  "eventoId": 12,
  "titulo": "Abertura",
  "descricao": null,
  "tipo": "PALESTRA",
  "dataInicio": "2026-11-24",
  "horaInicio": "19:00:00",
  "dataFim": "2026-11-24",
  "horaFim": "21:00:00",
  "espacoId": 3,
  "espacoNome": "Auditório Ruy Barbosa",
  "nomePalestrante": "Profa. Ana",
  "nomeMonitor": null,
  "vagas": 120,
  "espacoTipo": "FISICO",     // novo
  "espacoCapacidade": 150     // novo (null para online)
}
```

## GET /api/catalogo/eventos

```json
[
  {
    "id": 12,
    "titulo": "Semana da Computação",
    "descricao": "Palestras e oficinas",
    "dataInicio": "2026-11-24",
    "dataFim": "2026-11-26",
    "sessoesDisponiveis": 5,
    "imagemUrl": "https://abcd1234.supabase.co/storage/v1/object/public/imagens/eventos/0b8f7c3e-1d2a-4c5b-9e6f-7a8b9c0d1e2f.jpg", // novo
    "organizadorSigla": "FCI",                                   // novo
    "organizadorNome": "Faculdade de Computação e Informática"   // novo
  }
]
```

## GET /api/catalogo/sessoes

```json
[
  {
    "sessaoId": 40,
    "eventoId": 12,
    "eventoTitulo": "Semana da Computação",
    "titulo": "Abertura",
    "descricao": null,
    "tipo": "PALESTRA",
    "dataInicio": "2026-11-24",
    "horaInicio": "19:00:00",
    "dataFim": "2026-11-24",
    "horaFim": "21:00:00",
    "espacoNome": "Auditório Ruy Barbosa",
    "espacoTipo": "FISICO",
    "nomePalestrante": "Profa. Ana",
    "vagas": 120,
    "vagasRestantes": 37,
    "emEspera": 0,
    "lotada": false,
    "minhaInscricaoId": null,
    "minhaSituacao": null,
    "minhaPosicaoFila": null,
    "eventoImagemUrl": "https://abcd1234.supabase.co/storage/v1/object/public/imagens/eventos/0b8f7c3e-1d2a-4c5b-9e6f-7a8b9c0d1e2f.jpg", // novo
    "espacoImagemUrl": null,                                     // novo
    "organizadorNome": "Faculdade de Computação e Informática",  // novo
    "predioNome": "Prédio 31",                                   // novo (null para online)
    "campusNome": "Campus Higienópolis"                          // novo (null para online)
  }
]
```

`minhaSituacao` é `CONFIRMADA`, `EM_ESPERA` ou `null` (ainda não se inscreveu).

## GET /api/gestao/dashboard

```json
[
  {
    "eventoId": 12,
    "titulo": "Semana da Computação",
    "dataInicio": "2026-11-24",
    "dataFim": "2026-11-26",
    "statusExibicao": "ABERTO",
    "totalSessoes": 2,
    "vagas": 150,
    "confirmadas": 113,
    "extras": 2,
    "emEspera": 7,
    "canceladas": 4,
    "ocupacaoPercentual": 75,
    "sessoes": [
      {
        "sessaoId": 40,
        "titulo": "Abertura",
        "tipo": "PALESTRA",
        "dataInicio": "2026-11-24",
        "horaInicio": "19:00:00",
        "dataFim": "2026-11-24",
        "horaFim": "21:00:00",
        "espacoNome": "Auditório Ruy Barbosa",
        "vagas": 120,
        "confirmadas": 83,
        "extras": 2,
        "emEspera": 7,
        "canceladas": 4,
        "vagasRestantes": 37,
        "momento": "FUTURA"
      }
    ],
    "imagemUrl": "https://abcd1234.supabase.co/storage/v1/object/public/imagens/eventos/0b8f7c3e-1d2a-4c5b-9e6f-7a8b9c0d1e2f.jpg", // novo
    "organizadorNome": "Faculdade de Computação e Informática"  // novo
  }
]
```

`momento` é `FUTURA`, `EM_ANDAMENTO` ou `ENCERRADA`.

## GET /api/inscricoes/minhas

```json
[
  {
    "inscricaoId": 501,
    "status": "CONFIRMADA",
    "extra": false,
    "momento": "FUTURA",
    "posicaoFila": null,
    "podeCancelar": true,
    "criadaEm": "2026-11-05T22:10:00Z",
    "canceladaEm": null,
    "sessaoId": 40,
    "sessaoTitulo": "Abertura",
    "tipo": "PALESTRA",
    "dataInicio": "2026-11-24",
    "horaInicio": "19:00:00",
    "dataFim": "2026-11-24",
    "horaFim": "21:00:00",
    "espacoNome": "Auditório Ruy Barbosa",
    "eventoId": 12,
    "eventoTitulo": "Semana da Computação",
    "eventoCancelado": false,
    "motivoCancelamentoEvento": null,
    "eventoImagemUrl": "https://abcd1234.supabase.co/storage/v1/object/public/imagens/eventos/0b8f7c3e-1d2a-4c5b-9e6f-7a8b9c0d1e2f.jpg", // novo
    "espacoImagemUrl": null   // novo
  }
]
```

`status` é `CONFIRMADA`, `EM_ESPERA` ou `CANCELADA`.

---

## Para quem faz o front

- **Login Microsoft:** depois do login, o servidor volta para `FRONTEND_URL` (ou para este mesmo servidor) com o token no endereço: `/#login-microsoft=<token>`, ou `/#login-erro=<mensagem>` se der errado. O front novo precisa ler esse trecho depois do `#` ao abrir.
- **Rotas do próprio front:** servido pelo Spring Boot, só existem os arquivos da pasta. Um endereço como `/eventos/12` daria 404 ao recarregar a página. Use navegação por `#` (ex.: `/#/eventos/12`) ou páginas `.html` separadas.
