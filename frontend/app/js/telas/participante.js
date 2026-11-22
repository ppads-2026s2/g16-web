// Auditório Inteligente · telas de quem participa: catálogo, evento, minhas inscrições e avisos.

const TODOS = ["PARTICIPANTE", "ASSISTENTE", "ORGANIZADOR"];

// ===========================================================================
// Catálogo (e página de um evento: #evento-publico/ID)
// ===========================================================================

const filtrosCatalogo = { texto: "", eventoId: "", tipo: "", tipoEspaco: "", dataDe: "", dataAte: "", somenteComVagas: false };

function consultaCatalogo(eventoFixo) {
  const p = new URLSearchParams();
  const f = { ...filtrosCatalogo, eventoId: eventoFixo || filtrosCatalogo.eventoId };
  Object.entries(f).forEach(([k, v]) => { if (v) p.append(k, v === true ? "true" : v); });
  return p.toString();
}

function cartaoSessao(s) {
  const minha = s.minhaSituacao;
  let selo = "";
  if (minha) selo = badgeInscricao(minha, false, s.minhaPosicaoFila).replace('class="badge', 'class="badge badge-sobre-imagem');
  else if (s.lotada) selo = `<span class="badge badge-warning badge-sobre-imagem">Lotada · fila aberta</span>`;

  const lugar = s.espacoTipo === "ONLINE"
    ? `${esc(s.espacoNome || "Online")}`
    : [s.espacoNome, s.predioNome, s.campusNome].filter(Boolean).map(esc).join(" · ");

  let vagas;
  if (s.lotada) vagas = s.emEspera ? `${plural(s.emEspera, "pessoa", "pessoas")} na fila` : "Sem vagas";
  else vagas = `<b class="dado">${s.vagasRestantes}</b> de ${s.vagas} vagas`;

  let acao;
  if (minha && minha !== "CANCELADA") acao = `<button class="btn btn-ghost btn-sm" type="button" data-cancelar="${s.minhaInscricaoId}" data-titulo="${esc(s.titulo)}">Cancelar inscrição</button>`;
  else if (s.lotada) acao = `<button class="btn btn-outline btn-sm" type="button" data-inscrever="${s.sessaoId}">Entrar na fila</button>`;
  else acao = `<button class="btn btn-primary btn-sm" type="button" data-inscrever="${s.sessaoId}">Inscrever-me</button>`;

  return `<article class="card card-sessao">
    ${capa({ imagemUrl: s.eventoImagemUrl || s.espacoImagemUrl, tipo: s.espacoTipo, nome: s.espacoNome }, { status: selo })}
    <div class="card-corpo">
      <span class="rotulo"><a class="link-discreto" href="#evento-publico/${s.eventoId}">${esc(s.eventoTitulo)}</a> · ${esc(ROTULO.tipoSessao[s.tipo] || s.tipo)}</span>
      <h3>${esc(s.titulo)}</h3>
      ${s.descricao ? `<p class="descricao">${esc(s.descricao)}</p>` : ""}
      <ul class="fatos">
        <li>${ic("i-relogio")}<span class="dado">${quandoSessao(s)}</span></li>
        <li>${ic("i-local")}<span>${lugar || "Local a definir"}</span></li>
        ${s.nomePalestrante ? `<li>${ic("i-pessoa")}<span>${esc(s.nomePalestrante)}</span></li>` : ""}
      </ul>
    </div>
    <div class="card-rodape"><span class="texto-ajuda">${vagas}</span>${acao}</div>
  </article>`;
}

async function renderCatalogo(pagina, params, ainda) {
  const eventoFixo = params[0] && /^\d+$/.test(params[0]) ? params[0] : "";
  pagina.innerHTML = `<div id="cat-topo"></div><div id="cat-filtros"></div><div id="cat-lista">${esqueletoCards()}</div>`;

  const eventos = await api("/catalogo/eventos");
  if (!ainda()) return;
  const evento = eventoFixo ? eventos.find((e) => String(e.id) === eventoFixo) : null;

  const topo = pagina.querySelector("#cat-topo");
  if (eventoFixo) {
    topo.innerHTML = evento
      ? `<nav class="migalhas"><a href="#catalogo">Catálogo</a><span>${esc(evento.titulo)}</span></nav>
         <section class="evento-cabeca">
           ${capa({ imagemUrl: evento.imagemUrl, nome: evento.titulo }, { tipo: false })}
           <div class="evento-cabeca-texto">
             ${evento.organizadorNome ? `<span class="rotulo rotulo-marca">${esc(evento.organizadorNome)}</span>` : ""}
             <h1>${esc(evento.titulo)}</h1>
             <p class="dado">${periodoEvento(evento.dataInicio, evento.dataFim)} · ${plural(evento.sessoesDisponiveis, "sessão aberta", "sessões abertas")}</p>
             ${evento.descricao ? `<p class="evento-descricao">${esc(evento.descricao)}</p>` : ""}
           </div>
         </section>
         <h2 class="titulo-secao">Programação</h2>`
      : cabecalho({ migalhas: [["Catálogo", "#catalogo"]], titulo: "Evento sem sessões abertas", texto: "As inscrições deste evento já fecharam ou ele não está mais no catálogo." });
  } else {
    topo.innerHTML = cabecalho({ titulo: "Catálogo", texto: "Palestras, oficinas e outras atividades com inscrição aberta." });
  }

  const opEventos = eventos.map((e) => `<option value="${e.id}" ${String(e.id) === filtrosCatalogo.eventoId ? "selected" : ""}>${esc(e.titulo)}</option>`).join("");
  const op = (mapa, atual) => Object.entries(mapa).map(([k, v]) => `<option value="${k}" ${k === atual ? "selected" : ""}>${esc(v)}</option>`).join("");
  pagina.querySelector("#cat-filtros").innerHTML = `
    <form class="filtros-catalogo" id="form-filtros" role="search">
      <label class="busca">${ic("i-busca")}<input id="f-texto" name="texto" type="search" placeholder="Buscar por título, palestrante ou local" value="${esc(filtrosCatalogo.texto)}" aria-label="Buscar"></label>
      ${eventoFixo ? "" : `<select class="seletor" id="f-evento" name="eventoId" aria-label="Evento"><option value="">Todos os eventos</option>${opEventos}</select>`}
      <select class="seletor" id="f-tipo" name="tipo" aria-label="Tipo de atividade"><option value="">Todos os tipos</option>${op(ROTULO.tipoSessao, filtrosCatalogo.tipo)}</select>
      <select class="seletor" id="f-formato" name="tipoEspaco" aria-label="Formato"><option value="">Presencial e online</option>${op(ROTULO.formato, filtrosCatalogo.tipoEspaco)}</select>
      <span class="filtro-datas"><label for="f-de">De</label><input class="seletor" id="f-de" name="dataDe" type="date" value="${filtrosCatalogo.dataDe}"><label for="f-ate">até</label><input class="seletor" id="f-ate" name="dataAte" type="date" value="${filtrosCatalogo.dataAte}"></span>
      <label class="chip-check" for="f-vagas"><input id="f-vagas" name="somenteComVagas" type="checkbox" ${filtrosCatalogo.somenteComVagas ? "checked" : ""}>Só com vagas</label>
    </form>`;

  const lista = pagina.querySelector("#cat-lista");
  let controle = null;
  async function carregar() {
    controle && controle.abort();
    controle = new AbortController();
    lista.innerHTML = esqueletoCards(3);
    try {
      const sessoes = await api("/catalogo/sessoes?" + consultaCatalogo(eventoFixo), { sinal: controle.signal });
      if (!ainda()) return;
      const temFiltro = filtrosCatalogo.texto || filtrosCatalogo.tipo || filtrosCatalogo.tipoEspaco || filtrosCatalogo.dataDe || filtrosCatalogo.dataAte || filtrosCatalogo.somenteComVagas || (!eventoFixo && filtrosCatalogo.eventoId);
      lista.innerHTML = sessoes.length
        ? `<p class="contagem">${plural(sessoes.length, "atividade", "atividades")}</p><div class="grade-cards">${sessoes.map(cartaoSessao).join("")}</div>`
        : `<div class="painel">${temFiltro
            ? vazio("Nada encontrado com esses filtros", "Tente outra busca ou tire algum filtro.", `<button class="btn btn-secondary btn-sm" type="button" data-limpar-filtros>Limpar filtros</button>`)
            : vazio("Nenhuma atividade com inscrição aberta", "Quando a FCI publicar novas atividades, elas aparecem aqui.")}</div>`;
    } catch (e) {
      if (e.name !== "AbortError" && ainda()) lista.innerHTML = erroTela(e.message);
    }
  }

  const form = pagina.querySelector("#form-filtros");
  let espera = null;
  form.addEventListener("input", (e) => {
    const c = e.target;
    filtrosCatalogo[c.name] = c.type === "checkbox" ? c.checked : c.value.trim();
    clearTimeout(espera);
    espera = setTimeout(carregar, c.name === "texto" ? 300 : 0);
  });
  form.addEventListener("submit", (e) => e.preventDefault());
  // Ouvintes só em elementos recriados a cada render (#pagina é sempre o mesmo).
  lista.addEventListener("click", (e) => {
    if (e.target.closest("[data-limpar-filtros]")) {
      Object.assign(filtrosCatalogo, { texto: "", eventoId: "", tipo: "", tipoEspaco: "", dataDe: "", dataAte: "", somenteComVagas: false });
      renderizarRota();
      return;
    }
    acaoInscricao(e, carregar);
  });
  await carregar();
}

async function acaoInscricao(e, depois) {
  const inscrever = e.target.closest("[data-inscrever]");
  const cancelar = e.target.closest("[data-cancelar]");
  if (inscrever) {
    inscrever.disabled = true;
    inscrever.setAttribute("aria-busy", "true");
    try {
      const r = await api("/inscricoes", { method: "POST", corpo: { sessaoId: Number(inscrever.dataset.inscrever) } });
      avisar(r.mensagem || (r.status === "CONFIRMADA" ? "Inscrição confirmada." : "Você entrou na fila."), r.status === "CONFIRMADA" ? "success" : "warning");
      await depois();
      atualizarSino();
    } catch (ex) {
      avisarErro(ex);
      inscrever.disabled = false;
      inscrever.removeAttribute("aria-busy");
    }
  } else if (cancelar) {
    const ok = await confirmar({
      titulo: "Cancelar inscrição?",
      texto: `Você sai de <b>${esc(cancelar.dataset.titulo || "esta sessão")}</b>. Se houver fila, a vaga vai para a próxima pessoa.`,
      confirmar: "Cancelar inscrição",
      perigo: true,
    });
    if (!ok) return;
    try {
      await api(`/inscricoes/${cancelar.dataset.cancelar}`, { method: "DELETE" });
      avisar("Inscrição cancelada.");
      await depois();
    } catch (ex) { avisarErro(ex); }
  }
}

registrarRota("catalogo", { papeis: TODOS, titulo: "Catálogo", render: renderCatalogo });
registrarRota("evento-publico", { papeis: TODOS, titulo: "Evento", menu: "catalogo", render: renderCatalogo });

// ===========================================================================
// Minhas inscrições
// ===========================================================================

const ABAS_MINHAS = [
  ["FUTURA", "Próximas", "Você não tem inscrições em atividades futuras.", true],
  ["EM_ANDAMENTO", "Acontecendo", "Nenhuma atividade sua acontecendo agora.", false],
  ["ENCERRADA", "Já participei", "Você ainda não participou de nenhuma atividade.", false],
  ["CANCELADAS", "Canceladas", "Nenhuma inscrição cancelada.", false],
];
let abaMinhas = null;

function filtrarMinhas(lista, aba) {
  if (aba === "CANCELADAS") return lista.filter((i) => i.status === "CANCELADA");
  if (aba === "ENCERRADA") return lista.filter((i) => i.momento === "ENCERRADA" && i.status === "CONFIRMADA");
  return lista.filter((i) => i.momento === aba && i.status !== "CANCELADA");
}

function linhaInscricao(i) {
  const aviso = i.eventoCancelado
    ? `<p class="aviso-linha">${ic("i-alerta")}Evento cancelado${i.motivoCancelamentoEvento ? `: ${esc(i.motivoCancelamentoEvento)}` : ""}</p>` : "";
  return `<article class="item-inscricao">
    ${blocoData(i.dataInicio)}
    <div class="item-inscricao-texto">
      <span class="rotulo">${esc(i.eventoTitulo)} · ${esc(ROTULO.tipoSessao[i.tipo] || i.tipo)}</span>
      <h3>${esc(i.sessaoTitulo)}</h3>
      <p class="texto-ajuda"><span class="dado">${quandoSessao(i)}</span> · ${esc(i.espacoNome || "Local a definir")}</p>
      ${aviso}
    </div>
    <div class="item-inscricao-acoes">
      ${badgeInscricao(i.status, i.extra, i.posicaoFila)}
      ${i.podeCancelar ? `<button class="btn btn-ghost btn-sm" type="button" data-cancelar="${i.inscricaoId}" data-titulo="${esc(i.sessaoTitulo)}">Cancelar</button>` : ""}
    </div>
  </article>`;
}

async function renderMinhas(pagina, params, ainda) {
  pagina.innerHTML = cabecalho({ titulo: "Minhas inscrições", acoes: `<a class="btn btn-secondary" href="#catalogo">${ic("i-busca")}Ver catálogo</a>` }) + `<div id="minhas">${esqueletoTabela(3)}</div>`;
  const alvo = pagina.querySelector("#minhas");

  async function carregar() {
    const lista = await api("/inscricoes/minhas");
    if (!ainda()) return;
    if (!abaMinhas) abaMinhas = filtrarMinhas(lista, "EM_ANDAMENTO").length ? "EM_ANDAMENTO" : "FUTURA";
    const abas = ABAS_MINHAS.map(([id, nome]) => `<button class="aba" type="button" role="tab" aria-selected="${id === abaMinhas}" data-aba="${id}">${nome} <span class="contador-aba">${filtrarMinhas(lista, id).length}</span></button>`).join("");
    const itens = filtrarMinhas(lista, abaMinhas);
    const [, , textoVazio, comLink] = ABAS_MINHAS.find(([id]) => id === abaMinhas);
    alvo.innerHTML = `<div class="abas" role="tablist">${abas}</div>
      <div class="lista-inscricoes">${itens.length ? itens.map(linhaInscricao).join("") : `<div class="painel">${vazio(textoVazio, "", comLink ? `<a class="btn btn-primary btn-sm" href="#catalogo">Ver o que está aberto</a>` : "")}</div>`}</div>`;
  }
  alvo.addEventListener("click", (e) => {
    const aba = e.target.closest("[data-aba]");
    if (aba) { abaMinhas = aba.dataset.aba; carregar().catch(avisarErro); return; }
    acaoInscricao(e, carregar);
  });
  await carregar();
}
registrarRota("minhas", { papeis: TODOS, titulo: "Minhas inscrições", render: renderMinhas });

// ===========================================================================
// Avisos (notificações)
// ===========================================================================

async function renderAvisos(pagina, params, ainda) {
  pagina.innerHTML = cabecalho({ titulo: "Avisos", acoes: `<button class="btn btn-secondary" type="button" id="marcar-todas">Marcar todos como lidos</button>` }) + `<div id="avisos">${esqueletoTabela(3)}</div>`;
  const alvo = pagina.querySelector("#avisos");
  async function carregar() {
    const lista = await api("/notificacoes");
    if (!ainda()) return;
    pagina.querySelector("#marcar-todas").hidden = !lista.some((n) => !n.lida);
    alvo.innerHTML = lista.length
      ? `<div class="painel lista-avisos">${lista.map((n) => `
          <article class="aviso ${n.lida ? "" : "nao-lido"}" ${n.lida ? "" : `data-aviso="${n.id}" tabindex="0" role="button" aria-label="Marcar como lido"`}>
            <div class="aviso-topo"><strong>${esc(n.titulo)}</strong><span class="texto-ajuda" title="${esc(dataHora(n.criadaEm))}">${tempoRelativo(n.criadaEm)}</span></div>
            <p>${esc(n.mensagem).replace(/\n/g, "<br>")}</p>
          </article>`).join("")}</div>`
      : `<div class="painel">${vazio("Nenhum aviso", "Aqui aparecem confirmações de vaga, saída da fila e cancelamentos.")}</div>`;
    atualizarSino();
  }
  async function marcar(el) {
    try {
      await api(`/notificacoes/${el.dataset.aviso}/lida`, { method: "POST" });
      el.classList.remove("nao-lido"); el.removeAttribute("data-aviso"); el.removeAttribute("role"); el.removeAttribute("tabindex");
      atualizarSino();
    } catch (e) { avisarErro(e); }
  }
  alvo.addEventListener("click", (e) => { const el = e.target.closest("[data-aviso]"); if (el) marcar(el); });
  alvo.addEventListener("keydown", (e) => { const el = e.target.closest("[data-aviso]"); if (el && (e.key === "Enter" || e.key === " ")) { e.preventDefault(); marcar(el); } });
  pagina.querySelector("#marcar-todas").addEventListener("click", async () => {
    try { await api("/notificacoes/lidas", { method: "POST" }); await carregar(); } catch (e) { avisarErro(e); }
  });
  await carregar();
}
registrarRota("avisos", { papeis: TODOS, titulo: "Avisos", render: renderAvisos });
