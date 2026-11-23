// Auditório Inteligente · Porta do evento (monitor e organizador).
// Versão web do app do iPhone: o leitor de cartão USB "digita" o RA e dá Enter.

const PORTA = ["ASSISTENTE", "ORGANIZADOR"];
const COR_RESULTADO = { VERDE: "ok", AMARELO: "atencao", VERMELHO: "erro" };
/** Histórico das últimas leituras, por sessão (só no front, some ao recarregar a página). */
const historicoPorta = new Map();

// ===========================================================================
// Lista de sessões
// ===========================================================================

function contadoresPorta(s) {
  const itens = [];
  if (s.aceitaPresencial) itens.push(["presentes", s.presentes], ["vagas livres", s.vagasRestantes]);
  if (s.aceitaOnline) itens.push(["online", s.online]);
  if (s.aceitaPresencial) itens.push(["não vieram", s.ausentes], ["na fila", s.emEspera]);
  return `<div class="porta-numeros">${itens.map(([r, v]) => `<div><b class="dado">${v ?? 0}</b><span>${r}</span></div>`).join("")}</div>`;
}
function seloPorta(s) {
  if (s.portaAberta) return badge("Porta aberta", "success");
  return badge(ROTULO.momento[s.momento] || "Porta fechada", "neutral");
}

async function renderPorta(pagina, params, ainda) {
  if (params[0] && /^\d+$/.test(params[0])) return renderPortaSessao(pagina, params[0], ainda);
  pagina.innerHTML = cabecalho({
    titulo: "Porta do evento",
    texto: "Escolha a sessão. A porta abre 30 minutos antes do início e fecha no fim.",
    acoes: `<button class="btn btn-secondary" type="button" id="atualizar-porta">Atualizar</button>`,
  }) + `<div id="porta">${esqueletoTabela(3)}</div>`;
  const alvo = pagina.querySelector("#porta");
  async function carregar() {
    const sessoes = await api("/assistente/sessoes");
    if (!ainda()) return;
    alvo.innerHTML = sessoes.length ? `<div class="lista-porta">${sessoes.map((s) => `
      <a class="painel cartao-porta cartao-porta-link" href="#porta/${s.sessaoId}">
        <div class="cartao-porta-topo"><span class="hoje-hora dado">${hora(s.horaInicio)}–${hora(s.horaFim)}</span>${seloPorta(s)}</div>
        <span class="rotulo">${esc(s.eventoTitulo)}</span>
        <h2>${esc(s.titulo)}</h2>
        <p class="texto-ajuda">${esc(s.espacoNome || "")}${s.aceitaOnline && s.aceitaPresencial ? " · híbrida" : s.aceitaOnline ? " · online" : ""}</p>
        ${contadoresPorta(s)}
        <p class="situacao-porta texto-ajuda">${esc(s.situacao || "")}</p>
      </a>`).join("")}</div>`
      : `<div class="painel">${vazio("Nenhuma sessão hoje", "As sessões do dia aparecem aqui. A porta abre 30 minutos antes de cada uma.")}</div>`;
  }
  pagina.querySelector("#atualizar-porta").addEventListener("click", () => carregar().catch(avisarErro));
  await carregar();
}

// ===========================================================================
// Tela da sessão: leitura do RA, resultado, busca, histórico e códigos
// ===========================================================================

async function renderPortaSessao(pagina, sessaoId, ainda) {
  pagina.innerHTML = esqueletoTabela(3);
  let sessao = await buscarSessaoPorta(sessaoId);
  if (!ainda()) return;
  if (!sessao) {
    pagina.innerHTML = cabecalho({ migalhas: [["Porta do evento", "#porta"]], titulo: "Sessão fora da porta" }) +
      `<div class="painel">${vazio("Essa sessão não está na porta hoje", "A porta mostra só as sessões do dia.", `<a class="btn btn-secondary btn-sm" href="#porta">Voltar para as sessões</a>`)}</div>`;
    return;
  }
  if (!historicoPorta.has(sessaoId)) historicoPorta.set(sessaoId, []);
  let tipo = "ENTRADA";
  let ultimo = null; // última resposta da porta (para os botões de extra / inscrever)
  let ultimoRa = "";

  pagina.innerHTML = `
    <nav class="migalhas"><a href="#porta">Porta do evento</a><span>${esc(sessao.titulo)}</span></nav>
    <section class="porta-cabeca">
      <div>
        <span class="rotulo">${esc(sessao.eventoTitulo)}</span>
        <h1>${esc(sessao.titulo)}</h1>
        <p class="texto-ajuda"><span class="dado">${hora(sessao.horaInicio)}–${hora(sessao.horaFim)}</span> · ${esc(sessao.espacoNome || "")}</p>
      </div>
      <div id="porta-estado"></div>
    </section>
    <div id="porta-contadores"></div>
    <div class="porta-grade">
      <section class="painel porta-leitor" aria-labelledby="titulo-leitor">
        <div class="painel-topo">
          <h2 id="titulo-leitor">Passe o cartão ou digite o RA</h2>
          <div class="segmentado" role="group" aria-label="Tipo de registro">
            <button type="button" data-tipo="ENTRADA" aria-pressed="true">Entrada</button>
            <button type="button" data-tipo="SAIDA" aria-pressed="false">Saída</button>
          </div>
        </div>
        <form class="painel-corpo form-ra" id="form-ra" novalidate autocomplete="off">
          <label class="sr-only" for="porta-ra">RA</label>
          <input class="campo-ra-grande" id="porta-ra" name="ra" inputmode="numeric" maxlength="9" placeholder="0000-0000" autocomplete="off" spellcheck="false">
          <button class="btn btn-primary" type="submit">Registrar</button>
        </form>
        <div id="porta-resultado" class="porta-resultado" aria-live="assertive">
          <p class="texto-ajuda">O resultado de cada leitura aparece aqui.</p>
        </div>
      </section>
      <div class="porta-lateral">
        <section class="painel">
          <div class="painel-topo"><h2>Achar pelo nome</h2></div>
          <div class="painel-corpo">
            <label class="busca busca-larga">${ic("i-busca")}<input id="porta-busca" type="search" placeholder="Nome ou RA" aria-label="Buscar participante por nome ou RA"></label>
            <div id="porta-participantes" class="porta-participantes"></div>
          </div>
        </section>
        <section class="painel">
          <div class="painel-topo"><h2>Últimas leituras</h2></div>
          <ol class="historico-porta" id="porta-historico"></ol>
        </section>
      </div>
    </div>
    <div id="porta-codigos"></div>`;

  const campoRa = pagina.querySelector("#porta-ra");
  const resultado = pagina.querySelector("#porta-resultado");
  const listaBusca = pagina.querySelector("#porta-participantes");
  mascaraRa(campoRa);

  function desenharTopo() {
    pagina.querySelector("#porta-estado").innerHTML = `${seloPorta(sessao)}
      ${sessao.toleranciaAtiva && sessao.fimTolerancia ? `<p class="texto-ajuda">Tolerância até <b class="dado">${hora(sessao.fimTolerancia.split("T")[1])}</b>${sessao.vagasLiberadas ? " · vagas já liberadas" : ""}</p>` : ""}`;
    pagina.querySelector("#porta-contadores").innerHTML = contadoresPorta(sessao);
  }
  async function atualizarContadores() {
    const nova = await buscarSessaoPorta(sessaoId).catch(() => null);
    if (nova && ainda()) { sessao = nova; desenharTopo(); }
  }
  function desenharHistorico() {
    const itens = historicoPorta.get(sessaoId);
    pagina.querySelector("#porta-historico").innerHTML = itens.length
      ? itens.map((h) => `<li class="historico-${COR_RESULTADO[h.cor] || "erro"}"><span class="dado">${h.hora}</span><b>${esc(h.nome || raFormatado(h.ra) || "–")}</b><small>${esc(h.texto)}</small></li>`).join("")
      : `<li class="historico-vazio texto-ajuda">Nenhuma leitura ainda.</li>`;
  }
  function focarLeitor() { campoRa.value = ""; campoRa.focus(); }

  function mostrarResultado(r) {
    ultimo = r;
    const cls = COR_RESULTADO[r.cor] || "erro";
    const extra = [];
    if (r.resultado === "JA_REGISTRADA" && r.entradaEm) extra.push(`Entrada às ${horaDe(r.entradaEm)}`);
    if (r.posicaoFila) extra.push(`${r.posicaoFila}º na fila`);
    if (r.modo === "ONLINE") extra.push("Inscrita online");
    if (r.extra) extra.push("Extra");
    const acoes = [];
    if (r.podeRegistrarExtra) acoes.push(`<button class="btn btn-primary" type="button" data-acao-porta="extra">Registrar como extra</button>`);
    if (r.podeInscrever) acoes.push(`<button class="btn btn-secondary" type="button" data-acao-porta="inscrever">Inscrever agora</button>`);
    resultado.className = `porta-resultado resultado-${cls}`;
    resultado.innerHTML = `
      <p class="resultado-mensagem">${esc(r.mensagem)}</p>
      ${r.nome || r.ra ? `<p class="resultado-pessoa"><b>${esc(r.nome || "")}</b>${r.ra ? ` <span class="dado">RA ${esc(raFormatado(r.ra))}</span>` : ""}${r.ead ? ` ${badge("EaD", "info")}` : ""}</p>` : ""}
      ${extra.length ? `<p class="texto-ajuda">${extra.map(esc).join(" · ")}</p>` : ""}
      ${acoes.length ? `<div class="acoes">${acoes.join("")}</div>` : ""}
      <div id="porta-nome-extra"></div>`;
    const lista = historicoPorta.get(sessaoId);
    lista.unshift({ hora: new Date().toLocaleTimeString("pt-BR", { hour: "2-digit", minute: "2-digit", second: "2-digit" }), nome: r.nome, ra: r.ra || ultimoRa, cor: r.cor, texto: r.mensagem });
    lista.splice(10);
    desenharHistorico();
  }
  function mostrarErroLocal(mensagem) {
    resultado.className = "porta-resultado resultado-erro";
    resultado.innerHTML = `<p class="resultado-mensagem">${esc(mensagem)}</p>`;
  }

  async function registrar(corpo) {
    try {
      const r = await api(`/assistente/sessoes/${sessaoId}/presencas`, { method: "POST", corpo: { tipo, metodo: "MANUAL", ...corpo } });
      if (!ainda()) return;
      mostrarResultado(r);
      atualizarContadores();
      if (pagina.querySelector("#porta-busca").value.trim()) buscar();
    } catch (e) {
      mostrarErroLocal(e.message);
    }
  }

  // Leitura contínua: Enter envia, limpa e volta o foco.
  pagina.querySelector("#form-ra").addEventListener("submit", (e) => {
    e.preventDefault();
    const ra = raDigitos(campoRa.value);
    focarLeitor();
    if (ra.length !== 8) { mostrarErroLocal("O RA tem 8 números. Passe o cartão de novo ou confira o número."); return; }
    ultimoRa = ra;
    registrar({ ra });
  });
  pagina.querySelector(".segmentado").addEventListener("click", (e) => {
    const b = e.target.closest("[data-tipo]");
    if (!b) return;
    tipo = b.dataset.tipo;
    pagina.querySelectorAll("[data-tipo]").forEach((x) => x.setAttribute("aria-pressed", String(x === b)));
    pagina.querySelector("#titulo-leitor").textContent = tipo === "SAIDA" ? "Saída: passe o cartão ou digite o RA" : "Passe o cartão ou digite o RA";
    focarLeitor();
  });

  // Ações depois de uma leitura: extra ou inscrição na hora.
  resultado.addEventListener("click", async (e) => {
    const b = e.target.closest("[data-acao-porta]");
    if (!b || !ultimo) return;
    const ra = ultimo.ra || ultimoRa;
    if (b.dataset.acaoPorta === "inscrever") {
      b.disabled = true; b.setAttribute("aria-busy", "true");
      try { mostrarResultado(await api(`/assistente/sessoes/${sessaoId}/inscricoes`, { method: "POST", corpo: { ra } })); atualizarContadores(); }
      catch (ex) { avisarErro(ex); b.disabled = false; b.removeAttribute("aria-busy"); }
      focarLeitor();
      return;
    }
    // Extra: quem não tem conta precisa do nome completo.
    if (ultimo.resultado === "RA_NAO_CADASTRADO") {
      const caixa = resultado.querySelector("#porta-nome-extra");
      caixa.innerHTML = `<form class="form-nome-extra" novalidate>
        <label class="campo" for="extra-nome">Nome completo de quem chegou<input id="extra-nome" name="nome" required maxlength="150" autocomplete="off"></label>
        <button class="btn btn-primary" type="submit">Registrar extra</button></form>`;
      const f = caixa.querySelector("form");
      f.querySelector("input").focus();
      f.addEventListener("submit", async (ev) => {
        ev.preventDefault();
        const nome = f.querySelector("input").value.trim();
        if (nome.split(/\s+/).length < 2) { f.querySelector(".campo").setAttribute("aria-invalid", "true"); f.querySelector("input").focus(); return; }
        await registrarExtra(ra, nome);
      });
      return;
    }
    b.disabled = true; b.setAttribute("aria-busy", "true");
    await registrarExtra(ra, null);
  });
  async function registrarExtra(ra, nome) {
    try {
      mostrarResultado(await api(`/assistente/sessoes/${sessaoId}/extras`, { method: "POST", corpo: { ra, nome, metodo: "MANUAL" } }));
      atualizarContadores();
    } catch (ex) { mostrarErroLocal(ex.message); }
    focarLeitor();
  }

  // Busca por nome ou RA, com espera curta entre as teclas.
  let espera = null, controle = null;
  async function buscar() {
    const termo = pagina.querySelector("#porta-busca").value.trim();
    controle && controle.abort();
    controle = new AbortController();
    if (!termo) { listaBusca.innerHTML = ""; return; }
    listaBusca.innerHTML = `<p class="texto-ajuda">Buscando…</p>`;
    try {
      const lista = await api(`/assistente/sessoes/${sessaoId}/participantes?busca=${encodeURIComponent(termo)}`, { sinal: controle.signal });
      if (!ainda()) return;
      listaBusca.innerHTML = lista.length ? `<ul class="lista-participantes">${lista.map((p) => `
        <li>
          <div><b>${esc(p.nome)}</b><small>${p.ra ? `RA <span class="dado">${esc(raFormatado(p.ra))}</span> · ` : ""}${esc(ROTULO.modo[p.modo] || "")}${p.ead ? " · EaD" : ""}</small>
            <div class="linha-badges">${badgeInscricao(p.status, p.extra, p.posicaoFila)}${p.presente ? badge(`Presente${p.entradaEm ? " " + horaDe(p.entradaEm) : ""}`, "success") : ""}</div></div>
          ${!p.presente && p.modo !== "ONLINE" ? `<button class="btn btn-secondary btn-sm" type="button" data-entrada="${p.inscricaoId}">Registrar entrada</button>` : ""}
        </li>`).join("")}</ul>`
        : `<p class="texto-ajuda">Ninguém com esse nome ou RA nesta sessão. Passe o cartão para registrar como extra.</p>`;
    } catch (e) {
      if (e.name !== "AbortError") listaBusca.innerHTML = `<p class="campo-erro">${esc(e.message)}</p>`;
    }
  }
  pagina.querySelector("#porta-busca").addEventListener("input", () => { clearTimeout(espera); espera = setTimeout(buscar, 300); });
  listaBusca.addEventListener("click", (e) => {
    const b = e.target.closest("[data-entrada]");
    if (!b) return;
    const tipoAntes = tipo; tipo = "ENTRADA";
    registrar({ inscricaoId: Number(b.dataset.entrada) }).finally(() => { tipo = tipoAntes; });
  });

  desenharTopo();
  desenharHistorico();
  if (sessao.aceitaOnline) painelCodigos(pagina.querySelector("#porta-codigos"), sessaoId, ainda, { podeGerar: sessao.podeGerarCodigo !== false });
  focarLeitor();
}

async function buscarSessaoPorta(sessaoId) {
  const sessoes = await api("/assistente/sessoes");
  return sessoes.find((s) => String(s.sessaoId) === String(sessaoId)) || null;
}

// ===========================================================================
// Códigos da transmissão (presença online). Usado na porta e em Gerenciar sessão.
// ===========================================================================

function contagemRegressiva(ate) {
  const seg = Math.max(0, Math.round((new Date(ate).getTime() - Date.now()) / 1000));
  return `${String(Math.floor(seg / 60)).padStart(2, "0")}:${String(seg % 60).padStart(2, "0")}`;
}
/** "K7QM2X" → "K7QM-2X" para ler em voz alta e projetar. */
function codigoLegivel(c) { return String(c || "").replace(/(.{4})(?=.)/g, "$1-"); }

function painelCodigos(alvo, sessaoId, ainda, { podeGerar = true } = {}) {
  alvo.innerHTML = `
    <section class="painel painel-codigos">
      <div class="painel-topo">
        <div><h2>Códigos da transmissão</h2><p class="texto-ajuda">Quem assiste online digita o código em Minhas inscrições. Mostre na tela ou leia em voz alta.</p></div>
        ${podeGerar ? `<form class="gerar-codigo" novalidate>
          <label class="sr-only" for="validade-${sessaoId}">Validade</label>
          <select class="seletor" id="validade-${sessaoId}" name="validade">${[5, 10, 15, 30].map((m) => `<option value="${m}" ${m === 10 ? "selected" : ""}>Vale ${m} min</option>`).join("")}</select>
          <button class="btn btn-primary" type="submit">Gerar código</button>
        </form>` : ""}
      </div>
      <div class="painel-corpo">
        <div class="codigo-atual" data-codigo-atual><p class="texto-ajuda">Nenhum código valendo agora.</p></div>
        <div data-lista-codigos></div>
      </div>
    </section>`;
  const atual = alvo.querySelector("[data-codigo-atual]");
  const listaEl = alvo.querySelector("[data-lista-codigos]");
  let timer = null;

  function mostrarAtual(c) {
    clearInterval(timer);
    if (!c || !c.valeAgora) { atual.innerHTML = `<p class="texto-ajuda">Nenhum código valendo agora.</p>`; return; }
    atual.innerHTML = `
      <div class="codigo-grande" data-codigo-tela tabindex="-1">
        <span class="rotulo">Código para a presença online</span>
        <strong class="dado">${esc(codigoLegivel(c.codigo))}</strong>
        <span class="codigo-tempo">Vale por mais <b class="dado" data-tempo>${contagemRegressiva(c.validoAte)}</b></span>
      </div>
      <button class="btn btn-secondary btn-sm" type="button" data-tela-cheia>${ic("i-tela-cheia")}Tela cheia</button>`;
    timer = setInterval(() => {
      const t = atual.querySelector("[data-tempo]");
      if (!t || !ainda()) { clearInterval(timer); return; }
      t.textContent = contagemRegressiva(c.validoAte);
      if (new Date(c.validoAte) <= new Date()) { clearInterval(timer); carregar().catch(() => {}); }
    }, 1000);
  }
  async function carregar() {
    const codigos = await api(`/assistente/sessoes/${sessaoId}/codigos`);
    if (!ainda()) return;
    const valendo = codigos.filter((c) => c.valeAgora).sort((a, b) => new Date(b.validoAte) - new Date(a.validoAte))[0];
    mostrarAtual(valendo);
    listaEl.innerHTML = codigos.length ? `<div class="tabela-rolagem"><table class="data-table">
      <thead><tr><th>Código</th><th>Vale de</th><th>Até</th><th class="num">Usos</th><th>Situação</th></tr></thead>
      <tbody>${codigos.map((c) => `<tr><td class="dado">${esc(codigoLegivel(c.codigo))}</td><td class="dado">${horaDe(c.validoDe)}</td><td class="dado">${horaDe(c.validoAte)}</td><td class="num">${c.usos}</td><td>${c.valeAgora ? badge("Valendo", "success") : badge("Expirado", "neutral")}</td></tr>`).join("")}</tbody>
    </table></div>` : "";
  }
  const form = alvo.querySelector(".gerar-codigo");
  if (form) form.addEventListener("submit", async (e) => {
    e.preventDefault();
    const botao = form.querySelector("button");
    botao.disabled = true; botao.setAttribute("aria-busy", "true");
    try {
      await api(`/assistente/sessoes/${sessaoId}/codigos`, { method: "POST", corpo: { validadeMinutos: Number(form.querySelector("select").value) } });
      await carregar();
      avisar("Código gerado. Mostre na transmissão.");
    } catch (ex) { avisarErro(ex); }
    finally { botao.disabled = false; botao.removeAttribute("aria-busy"); }
  });
  atual.addEventListener("click", (e) => {
    if (!e.target.closest("[data-tela-cheia]")) return;
    const tela = atual.querySelector("[data-codigo-tela]");
    if (tela.requestFullscreen) tela.requestFullscreen().catch(() => avisar("O navegador não deixou abrir em tela cheia.", "error"));
  });
  carregar().catch((e) => { listaEl.innerHTML = `<p class="campo-erro">${esc(e.message)}</p>`; });
}

registrarRota("porta", { papeis: PORTA, titulo: "Porta do evento", render: renderPorta });
