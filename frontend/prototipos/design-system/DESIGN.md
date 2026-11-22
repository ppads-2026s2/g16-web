# Design system · Auditório Inteligente

Versão 0.1 · novembro de 2026 · grupo G10 (PPADS 2026/2)

Este documento é a regra. A página `index.html` desta pasta mostra tudo funcionando.

| Arquivo | O que é |
|---|---|
| `tokens.css` | Cores, fontes, espaços, raios, sombras e movimento, com modo claro e escuro |
| `components.css` | Componentes prontos (botões, status, campos, cards, tabela, menu, toast, modal) |
| `capas.js` | Capa ilustrada para evento ou espaço sem foto |
| `index.html` | Documentação visual |

Ordem de inclusão no `index.html` do sistema:

```html
<link rel="preconnect" href="https://fonts.googleapis.com">
<link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Source+Serif+4:opsz,wght@8..60,600;8..60,700&family=Roboto:wght@400;500;700&family=Roboto+Mono:wght@500&display=swap">
<link rel="stylesheet" href="css/tokens.css">
<link rel="stylesheet" href="css/components.css">
<script src="js/capas.js"></script>
```

---

## 1. Princípios

1. **Vermelho para a marca, não para tudo.** Cerca de 80% da tela é neutra. O vermelho aparece no item ativo do menu, no botão principal de cada tela e em "Inscrições abertas".
2. **Status nunca depende só da cor.** Todo status tem texto e, quando couber, ícone.
3. **Cancelar não é erro.** Cancelada e encerrado são cinza. Vermelho de erro só para falha real (rede, conflito, validação).
4. **Todo card tem capa.** Se não houver foto, usamos a ilustração do tipo de espaço (`capas.js`). Nunca deixe um buraco cinza.
5. **Toda lista tem três estados:** carregando (esqueleto), vazia (mensagem dizendo o que fazer) e com dados.
6. **Números alinham.** Horários, vagas, TIA e contagens usam `Roboto Mono` (`.dado`, `.num`).

## 2. Cores

Use sempre o token, nunca o hex.

| Token | Claro | Uso |
|---|---|---|
| `--cor-marca` | `#CC141D` | Marca, botão principal, item ativo |
| `--cor-marca-forte` | `#9B0B2A` | Hover e pressionado |
| `--cor-apoio` | `#05547F` | Informação, links, anel de foco |
| `--cor-dourado` | `#9E7D4A` | Certificados. Não usar em texto pequeno |
| `--cor-texto` / `-2` / `-3` | `#2B2324` / `#6B5F60` / `#9A8E8F` | Texto principal, secundário, apagado |
| `--cor-fundo` / `--cor-superficie` | `#FAF7F7` / `#FFFFFF` | Fundo da página / cards e painéis |

### Status de inscrição, evento e espaço

| Situação | Classe | Cor |
|---|---|---|
| Confirmada, ativo, presente, local livre | `.badge-success` | verde |
| Fila (com posição), lotado, conflito de horário | `.badge-warning` | âmbar |
| Acontecendo agora | `.badge-info` | azul |
| Cancelada, encerrado, rascunho, inativo, em manutenção | `.badge-neutral` | cinza |
| Inscrições abertas (convite para agir) | `.badge-brand` | vermelho sólido |
| Erro de verdade | `.badge-danger` | vermelho claro |

> **Mudança no JavaScript atual:** hoje `CANCELADO` e "Lotada" usam `danger`. Pelo sistema, `CANCELADO` → `neutral` e lotada → `warning`.

## 3. Tipografia

| Papel | Fonte | Token |
|---|---|---|
| Títulos de página, card e painel | Source Serif 4, 600–700 | `--fonte-titulo` |
| Interface e texto | Roboto, 400–500 | `--fonte-ui` |
| Dados (hora, vagas, TIA) | Roboto Mono, 500 | `--fonte-dados` |

Escala: 12 · 13 · **14 (padrão)** · 16 · 18 · 24 · 32 · 40 px. Rótulos em caixa alta usam 12px, peso 500 e `letter-spacing: .1em`.

## 4. Espaço e forma

- Espaços em múltiplos de 4: `--esp-1` (4) até `--esp-16` (64). Entre cards: 18px. Padding de card: 16px. Padding de página: 24px (16px no celular).
- Raios: 4 (tags), **6 (botões e campos)**, 10 (cards e painéis), pílula (status e chips).
- Sombras: `--sombra-1` em cards e painéis, `--sombra-2` no hover, `--sombra-flutuante` em toast, modal e menus.

## 5. Componentes

| Componente | Classes | Observação |
|---|---|---|
| Botão | `.btn` + `.btn-primary` / `-secondary` / `-outline` / `-ghost` / `-link`, `.btn-sm`, `.btn-block`, `.btn-icon` | Um único `.btn-primary` por área. `aria-busy="true"` mostra carregando |
| Status | `.badge` + tipo; `.badge-sobre-imagem` em cima da capa | Ver tabela acima |
| Campo | `.campo` (label) > input/select/textarea, `.campo-dica`, `.campo-erro` | `.form-card label` continua funcionando |
| Seção de formulário | `.secao-form`, `.secao-form-topo`, `.passo`, `.secao-form-corpo` | Formulários longos em etapas numeradas |
| Envio de imagem | `.envio-imagem` | Aceita clique e arrastar |
| Card | `.card`, `.card-interativo`, `.card-apagado`, `.capa`, `.card-corpo`, `.fatos`, `.card-rodape` | `.card-apagado` para encerrado ou inativo |
| Indicador | `.indicadores` > `.indicador` | Topo das telas de gestão |
| Ocupação | `.ocupacao` + `.barra > i` (`.quase` ≥ 85%, `.cheia` = 100%) | Sempre com o número `142/150` |
| Painel | `.painel`, `.painel-topo`, `.painel-corpo` | |
| Ferramentas | `.ferramentas`, `.busca`, `.chips` > `.chip`, `.segmentado` | Filtros acima de listas |
| Abas internas | `.abas` > `.aba[aria-selected]` | Minhas inscrições, Locais |
| Tabela | `.tabela-rolagem` > `.data-table`, `.pessoa`, `.avatar`, `.paginacao` | Rola na horizontal no celular |
| Estados | `.vazio`, `.esqueleto` (`-linha`, `-capa`) | |
| Aviso | `.toast-area` > `.toast` + `-success` / `-warning` / `-error` / `-info` | Mesmos tipos da função `toast()` atual |
| Modal | `<dialog class="modal">` | Cancelar evento com motivo, trocar senha |
| Estrutura | `.app-shell`, `.menu-lateral`, `.menu-item[aria-current]`, `.topo`, `.pagina`, `.migalhas`, `.cabecalho-pagina` | Organizador: menu lateral. Participante: `.app-shell.sem-menu` + `.topo-nav` |

## 6. Imagens

- **Proporção 16:9**, horizontal, até 5 MB, JPG ou PNG.
- Fotos de **pessoas e espaços reais do Mackenzie**, com luz natural. Evite banco de imagens genérico.
- Sem foto: `Capas.capaHtml({ imagemUrl, tipo, nome })` escolhe a ilustração pelo tipo e pelo nome do espaço ("Auditório…" → auditório, "Lab…" → laboratório, `ONLINE` → online, o resto → sala).
- Espaço inativo ou evento encerrado: `.card-apagado` deixa a capa em tons de cinza.

## 7. Texto da interface

- Fale com "você" e comece pelo verbo: "Inscrever-me", "Entrar na fila", "Publicar evento".
- Seja preciso: "142 de 150 vagas", não "quase lotado".
- Erro diz o que houve e o que fazer: "Você já está inscrito em outra sessão nesse horário. Cancele uma delas para continuar."
- Datas: `24/11` ou `24/11/2026`; horas: `19:00–21:00`. Nunca `2026-11-24` nem `19:00:00` na tela.

## 8. O que depende do back-end

| Dado | Situação |
|---|---|
| `imagemUrl` em evento e espaço | Não existe. Precisa de coluna nova + Supabase Storage |
| Organizador do evento | Não existe |
| Horas complementares | Não existe |
| Evento em rascunho | Não existe (evento nasce `ABERTO`) |
| TIA e vínculo do participante | Não existe |

Até lá, o front usa o que a API já entrega e mostra as capas ilustradas.
