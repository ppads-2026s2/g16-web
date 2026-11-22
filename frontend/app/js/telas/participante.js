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

/** Sessões do catálogo carregadas por último (para o diálogo da híbrida saber se a sala lotou). */
let sessoesDoCatalogo = [];

function cartaoSessao(s) {
  const minha = s.minhaSituacao;
  const hibrida = s.aceitaPresencial && s.aceitaOnline;
  const soOnline = s.aceitaOnline && !s.aceitaPresencial;
  let selo = "";
  if (minha && minha !== "CANCELADA") {
    selo = badgeInscricao(minha, false, s.minhaPosicaoFila).replace('class="badge', 'class="badge badge-sobre-imagem');
    if (s.meuModo === "ONLINE") selo = selo.replace(/>([^<]+)<\/span>$/, ">$1 · online</span>");
  } else if (s.lotada && !hibrida) selo = `<span class="badge badge-warning badge-sobre-imagem">Lotada · fila aberta</span>`;
  else if (s.lotada && hibrida) selo = `<span class="badge badge-warning badge-sobre-imagem">Sala lotada · online aberto</span>`;

  const lugar = s.espacoTipo === "ONLINE"
    ? `${esc(s.espacoNome || "Online")}`
    : [s.espacoNome, s.predioNome, s.campusNome].filter(Boolean).map(esc).join(" · ");

  let vagas;
  if (soOnline) vagas = "Online · sem limite de vagas";
  else if (s.lotada) vagas = s.emEspera ? `Sala lotada · ${plural(s.emEspera, "pessoa", "pessoas")} na fila` : "Sala lotada";
  else vagas = `<b class="dado">${s.vagasRestantes}</b> de ${s.vagas} lugares${hibrida ? " · ou online" : ""}`;

  let acao;
  const dados = `data-inscrever="${s.sessaoId}" data-titulo="${esc(s.titulo)}"`;
  if (minha && minha !== "CANCELADA") acao = `<button class="btn btn-ghost btn-sm" type="button" data-cancelar="${s.minhaInscricaoId}" data-titulo="${esc(s.titulo)}">Cancelar inscrição</button>`;
  else if (s.lotada && !hibrida) acao = `<button class="btn btn-outline btn-sm" type="button" ${dados}>Entrar na fila</button>`;
  else acao = `<button class="btn btn-primary btn-sm" type="button" ${dados}>Inscrever-me</button>`;
  const formato = formatoSessao(s);

  return `<article class="card card-sessao">
    ${capa({ imagemUrl: s.eventoImagemUrl || s.espacoImagemUrl, tipo: s.espacoTipo, nome: s.espacoNome }, { status: selo })}
    <div class="card-corpo">
      <span class="rotulo"><a class="link-discreto" href="#evento-publico/${s.eventoId}">${esc(s.eventoTitulo)}</a> · ${esc(ROTULO.tipoSessao[s.tipo] || s.tipo)}</span>
      <h3>${esc(s.titulo)}</h3>
      ${s.descricao ? `<p class="descricao">${esc(s.descricao)}</p>` : ""}
      <div class="linha-badges">${badge(formato.texto, formato.tipo)}${s.cargaHoraria ? `<span class="tag">${horas(s.cargaHoraria)}</span>` : ""}</div>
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
      sessoesDoCatalogo = sessoes;
      const temFiltro =filtrosCatalogo.texto || filtrosCatalogo.tipo || filtrosCatalogo.tipoEspaco || filtrosCatalogo.dataDe || filtrosCatalogo.dataAte || filtrosCatalogo.somenteComVagas || (!eventoFixo && filtrosCatalogo.eventoId);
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
    const sessaoId = Number(inscrever.dataset.inscrever);
    const s = sessoesDoCatalogo.find((x) => x.sessaoId === sessaoId);
    const enviar = async (modo) => {
      const corpo = { sessaoId };
      if (modo) corpo.modo = modo;
      const r = await api("/inscricoes", { method: "POST", corpo });
      avisar(r.mensagem || (r.status === "CONFIRMADA" ? "Inscrição confirmada." : "Você entrou na fila."), r.status === "CONFIRMADA" ? "success" : "warning");
      await depois();
      atualizarSino();
    };
    // Híbrida: a pessoa escolhe como vai assistir. Só o presencial ocupa vaga.
    if (s && s.aceitaPresencial && s.aceitaOnline) {
      escolherModo(s, enviar);
      return;
    }
    inscrever.disabled = true;
    inscrever.setAttribute("aria-busy", "true");
    try {
      await enviar(null);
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

function escolherModo(s, enviar) {
  const presencialTexto = s.lotada
    ? `A sala está lotada: você entra na <b>fila de espera</b> e é avisado se abrir vaga.`
    : `<b class="dado">${s.vagasRestantes}</b> de ${s.vagas} lugares livres. Sua presença é registrada na porta, pelo cartão.`;
  abrirDialogo({
    titulo: "Como você vai assistir?",
    texto: `<b>${esc(s.titulo)}</b> · ${esc(quandoSessao(s))}`,
    confirmar: s.lotada ? "Confirmar" : "Inscrever-me",
    corpo: `<fieldset class="opcoes-modo">
      <legend class="sr-only">Forma de participação</legend>
      <label class="opcao-modo" for="modo-online">
        <input type="radio" id="modo-online" name="modo" value="ONLINE" ${s.lotada ? "checked" : ""}>
        <span><b>Online</b>${s.lotada ? ` ${badge("Vaga na hora", "success")}` : ""}<small>Sem limite de vagas. A presença vale quando você digita os códigos mostrados na transmissão.</small></span>
      </label>
      <label class="opcao-modo" for="modo-presencial">
        <input type="radio" id="modo-presencial" name="modo" value="PRESENCIAL" ${s.lotada ? "" : "checked"}>
        <span><b>Presencial</b>${s.lotada ? ` ${badge("Fila de espera", "warning")}` : ""}<small>${presencialTexto}</small></span>
      </label>
    </fieldset>`,
    aoConfirmar: async (d, form) => {
      const marcado = form.querySelector('input[name="modo"]:checked');
      await enviar(marcado ? marcado.value : "PRESENCIAL");
    },
  });
}

registrarRota("catalogo", { papeis: TODOS, titulo: "Catálogo", render: renderCatalogo });
registrarRota("evento-publico", { papeis: TODOS, titulo: "Evento", menu: "catalogo", render: renderCatalogo });

// ===========================================================================
// Minhas inscrições
// ===========================================================================

const ABAS_MINHAS = [
  ["FUTURA", "Próximas", "Você não tem inscrições em atividades futuras.", true],
  ["EM_ANDAMENTO", "Acontecendo", "Nenhuma atividade sua acontecendo agora.", false],
  ["ENCERRADA", "Encerradas", "Nenhuma atividade sua terminou ainda.", false],
  ["CANCELADAS", "Canceladas", "Nenhuma inscrição cancelada.", false],
];
let abaMinhas = null;

function filtrarMinhas(lista, aba) {
  if (aba === "CANCELADAS") return lista.filter((i) => i.status === "CANCELADA");
  if (aba === "ENCERRADA") return lista.filter((i) => i.momento === "ENCERRADA" && (i.status === "CONFIRMADA" || i.status === "AUSENTE"));
  return lista.filter((i) => i.momento === aba && i.status !== "CANCELADA");
}

/** Linha de presença: presencial pela porta, online pelos códigos. */
function situacaoPresenca(i) {
  if (i.perdeuVaga) return `<p class="presenca presenca-perdida">${ic("i-alerta")}Não compareceu. A vaga foi liberada.</p>`;
  if (i.status !== "CONFIRMADA") return "";
  if (i.modo === "ONLINE") {
    const exigidos = i.codigosExigidos || 1;
    if (i.presente) return `<p class="presenca presenca-ok">${ic("i-check")}Presença online confirmada.</p>`;
    if (i.codigosInformados || i.podeInformarCodigo) return `<p class="presenca"><b class="dado">${i.codigosInformados} de ${exigidos}</b> ${exigidos === 1 ? "código informado" : "códigos informados"}.</p>`;
    return "";
  }
  if (i.entradaEm) return `<p class="presenca presenca-ok">${ic("i-check")}Presença registrada às <span class="dado">${horaDe(i.entradaEm)}</span>${i.saidaEm ? ` · saída às <span class="dado">${horaDe(i.saidaEm)}</span>` : ""}.</p>`;
  return "";
}

function formCodigo(i) {
  if (!i.podeInformarCodigo) return "";
  return `<form class="form-codigo" data-codigo-inscricao="${i.inscricaoId}" novalidate>
    <label class="campo" for="cod-${i.inscricaoId}">Código da transmissão
      <input id="cod-${i.inscricaoId}" name="codigo" autocomplete="off" autocapitalize="characters" spellcheck="false" maxlength="12" required placeholder="Ex.: K7QM-2X">
      <span class="campo-dica">Digite o código que aparece na transmissão. Ele muda a cada poucos minutos.</span>
      <span class="campo-erro" data-erro-codigo hidden></span>
    </label>
    <button class="btn btn-primary" type="submit">Enviar</button>
  </form>`;
}

function linhaInscricao(i) {
  const aviso = i.eventoCancelado
    ? `<p class="aviso-linha">${ic("i-alerta")}Evento cancelado${i.motivoCancelamentoEvento ? `: ${esc(i.motivoCancelamentoEvento)}` : ""}</p>` : "";
  const modo = i.modo && i.status !== "CANCELADA" ? badge(ROTULO.modo[i.modo] || i.modo, i.modo === "ONLINE" ? "info" : "neutral") : "";
  return `<article class="item-inscricao">
    ${blocoData(i.dataInicio)}
    <div class="item-inscricao-texto">
      <span class="rotulo">${esc(i.eventoTitulo)} · ${esc(ROTULO.tipoSessao[i.tipo] || i.tipo)}</span>
      <h3>${esc(i.sessaoTitulo)}</h3>
      <p class="texto-ajuda"><span class="dado">${quandoSessao(i)}</span> · ${esc(i.modo === "ONLINE" ? "Online" : i.espacoNome || "Local a definir")}</p>
      ${aviso}
      ${situacaoPresenca(i)}
      ${formCodigo(i)}
    </div>
    <div class="item-inscricao-acoes">
      <div class="linha-badges">${badgeInscricao(i.status, i.extra, i.posicaoFila)}${modo}</div>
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
  // Código da transmissão (participação online).
  alvo.addEventListener("submit", async (e) => {
    const form = e.target.closest("[data-codigo-inscricao]");
    if (!form) return;
    e.preventDefault();
    const erro = form.querySelector("[data-erro-codigo]");
    const campo = form.querySelector('[name="codigo"]');
    erro.hidden = true; campo.closest(".campo").removeAttribute("aria-invalid");
    const codigo = campo.value.trim();
    if (!codigo) { campo.focus(); return; }
    const botao = form.querySelector('[type="submit"]');
    botao.disabled = true; botao.setAttribute("aria-busy", "true");
    try {
      const r = await api(`/inscricoes/${form.dataset.codigoInscricao}/codigo`, { method: "POST", corpo: { codigo } });
      avisar(r.mensagem || "Código aceito.", r.presencaValidada ? "success" : "info");
      await carregar();
    } catch (ex) {
      erro.textContent = ex.message; erro.hidden = false;
      campo.closest(".campo").setAttribute("aria-invalid", "true");
      campo.select();
      botao.disabled = false; botao.removeAttribute("aria-busy");
    }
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

// ===========================================================================
// Meus certificados
// ===========================================================================

async function renderCertificados(pagina, params, ainda) {
  pagina.innerHTML = cabecalho({ titulo: "Meus certificados" }) + `<div id="certs">${esqueletoTabela(3)}</div>`;
  const lista = await api("/certificados/meus");
  if (!ainda()) return;
  const alvo = pagina.querySelector("#certs");
  if (!lista.length) {
    alvo.innerHTML = `<div class="painel">${vazio("Nenhum certificado ainda", "Seus certificados aparecem aqui depois que a organização emitir os certificados das sessões em que você esteve presente.")}</div>`;
    return;
  }
  const total = lista.reduce((t, c) => t + Number(c.cargaHoraria || 0), 0);
  alvo.innerHTML = `
    <p class="contagem">${plural(lista.length, "certificado", "certificados")} · <b class="dado">${horas(total)}</b> no total</p>
    <div class="lista-certificados">${lista.map((c) => `
      <article class="item-certificado">
        <span class="selo-certificado" aria-hidden="true">${ic("i-certificado", 22)}</span>
        <div class="item-certificado-texto">
          <span class="rotulo">${esc(c.eventoTitulo)}</span>
          <h3>${esc(c.sessaoTitulo)}</h3>
          <p class="texto-ajuda"><span class="dado">${dataBr(c.dataSessao)}</span> · ${horas(c.cargaHoraria)} · ${esc(ROTULO.tipoCertificado[c.tipo] || c.tipo)}${c.funcao ? ` (${esc(c.funcao)})` : ""}${c.modo ? ` · ${esc((ROTULO.modo[c.modo] || "").toLowerCase())}` : ""}</p>
          <p class="codigo-certificado">Código <span class="dado">${esc(c.codigo)}</span></p>
        </div>
        <div class="item-certificado-acoes">
          <a class="btn btn-primary btn-sm" href="${esc(c.pdfUrl)}" target="_blank" rel="noopener">${ic("i-baixar")}Baixar PDF</a>
          <a class="btn btn-link btn-sm" href="${esc(c.validacaoUrl)}" target="_blank" rel="noopener">Como validar</a>
        </div>
      </article>`).join("")}
    </div>`;
}
registrarRota("certificados", { papeis: TODOS, titulo: "Meus certificados", render: renderCertificados });

// ===========================================================================
// Meu perfil (RA e modalidade)
// ===========================================================================

async function renderPerfil(pagina, params, ainda) {
  pagina.innerHTML = cabecalho({ titulo: "Meu perfil" }) + esqueletoTabela(2);
  const u = await api("/auth/me");
  if (!ainda()) return;
  estado.usuario = { ...estado.usuario, ...u };
  pagina.innerHTML = cabecalho({ titulo: "Meu perfil" }) + `
    <div class="perfil">
      <section class="painel painel-corpo perfil-resumo">
        <span class="avatar avatar-grande">${esc(iniciais(u.nome))}</span>
        <div>
          <h2>${esc(u.nome)}</h2>
          <p class="texto-ajuda">${esc(u.email)} · ${esc(ROTULO.papel[u.papel] || u.papel)}</p>
          <p class="texto-ajuda">Entra com ${[u.temSenha ? "e-mail e senha" : null, u.contaMicrosoft ? "Microsoft" : null].filter(Boolean).join(" e ") || "–"}</p>
        </div>
      </section>
      <form class="secao-form" id="form-perfil" novalidate>
        <div class="secao-form-topo"><div><h2>Dados de aluno</h2><p>O RA é o número do seu cartão. A porta usa esse número para registrar sua presença.</p></div></div>
        <div class="secao-form-corpo">
          <div class="linha-campos">
            ${campoRa("pf-ra", u.ra)}
            <label class="campo" for="pf-mod">Você estuda<select id="pf-mod" name="modalidade">${Object.entries(ROTULO.modalidade).map(([k, v]) => `<option value="${k}" ${k === (u.modalidade || "PRESENCIAL") ? "selected" : ""}>${v}</option>`).join("")}</select></label>
          </div>
          <div class="acoes acoes-form"><button class="btn btn-primary" type="submit">Salvar</button></div>
        </div>
      </form>
    </div>`;
  const form = pagina.querySelector("#form-perfil");
  mascaraRa(form.querySelector("#pf-ra"));
  form.addEventListener("submit", async (e) => {
    e.preventDefault();
    limparErroRa(form);
    const d = lerFormulario(form);
    const ra = raDigitos(d.ra);
    if (ra.length !== 8) { erroNoCampoRa(form, new Error("O RA tem 8 números.")); return; }
    const botao = form.querySelector('[type="submit"]');
    botao.disabled = true; botao.setAttribute("aria-busy", "true");
    try {
      estado.usuario = { ...estado.usuario, ...(await api("/auth/perfil", { method: "PUT", corpo: { ra, modalidade: d.modalidade } })) };
      avisar("Perfil atualizado.");
    } catch (ex) {
      if (!erroNoCampoRa(form, ex)) avisarErro(ex);
    } finally {
      botao.disabled = false; botao.removeAttribute("aria-busy");
    }
  });
}
registrarRota("perfil", { papeis: TODOS, titulo: "Meu perfil", menu: "", render: renderPerfil });
