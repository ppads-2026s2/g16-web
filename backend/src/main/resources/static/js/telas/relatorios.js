// Auditório Inteligente · Relatórios (organizador): participação por sessão e lista nominal.

const filtroRelatorio = { inicio: "", fim: "", eventoId: "", organizadorId: "" };
const COLUNAS_RELATORIO = [
  ["vagas", "Vagas"], ["inscritos", "Inscritos"], ["confirmadasPresencial", "Presencial"], ["confirmadasOnline", "Online"],
  ["extras", "Extras"], ["emEspera", "Fila"], ["presentes", "Presentes"], ["naoCompareceram", "Não compar."],
  ["inscritosEad", "EaD"], ["taxaPresenca", "% Presença"], ["certificados", "Certificados"],
];

function consultaRelatorio(extra = {}) {
  const p = new URLSearchParams();
  Object.entries({ ...filtroRelatorio, ...extra }).forEach(([k, v]) => { if (v) p.append(k, v); });
  return p.toString();
}
function primeiroDiaDoMes() { const d = new Date(); return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-01`; }
function celulaNumero(chave, v) {
  if (chave === "taxaPresenca") return v === null || v === undefined ? `<span class="texto-ajuda" title="Aparece depois que a sessão termina">–</span>` : `${v}%`;
  return v ?? 0;
}

async function renderRelatorios(pagina, params, ainda) {
  if (params[0] === "sessao" && params[1]) return renderRelatorioSessao(pagina, params[1], ainda);
  if (!filtroRelatorio.inicio && !filtroRelatorio.fim) { filtroRelatorio.inicio = primeiroDiaDoMes(); }
  pagina.innerHTML = cabecalho({ titulo: "Relatórios", texto: "Inscrições, presença e certificados por sessão." }) + esqueletoTabela(2);
  const [eventos, organizadores] = await Promise.all([api("/eventos"), apiOpcional("/organizadores", [])]);
  if (!ainda()) return;
  const op = (lista, atual, rotulo) => lista.map((x) => `<option value="${x.id}" ${String(x.id) === String(atual) ? "selected" : ""}>${esc(rotulo(x))}</option>`).join("");
  pagina.innerHTML = cabecalho({
    titulo: "Relatórios",
    texto: "Inscrições, presença e certificados por sessão.",
    acoes: `<button class="btn btn-secondary" type="button" data-exportar="csv">${ic("i-baixar")}Exportar CSV</button><button class="btn btn-secondary" type="button" data-exportar="pdf">${ic("i-baixar")}Exportar PDF</button>`,
  }) + `
    <form class="filtros-relatorio painel painel-corpo" id="form-relatorio" novalidate>
      <label class="campo" for="rel-inicio">De<input id="rel-inicio" name="inicio" type="date" value="${filtroRelatorio.inicio}"></label>
      <label class="campo" for="rel-fim">Até<input id="rel-fim" name="fim" type="date" value="${filtroRelatorio.fim}"></label>
      <label class="campo" for="rel-evento">Evento<select id="rel-evento" name="eventoId"><option value="">Todos os eventos</option>${op(eventos, filtroRelatorio.eventoId, (e) => e.titulo)}</select></label>
      ${organizadores.length ? `<label class="campo" for="rel-org">Organizador<select id="rel-org" name="organizadorId"><option value="">Todos</option>${op(organizadores, filtroRelatorio.organizadorId, (o) => o.sigla ? `${o.sigla} · ${o.nome}` : o.nome)}</select></label>` : ""}
      <div class="acoes"><button class="btn btn-primary" type="submit">Aplicar</button><button class="btn btn-ghost" type="button" id="limpar-relatorio">Limpar</button></div>
    </form>
    <div id="relatorio">${esqueletoTabela(5)}</div>`;

  const alvo = pagina.querySelector("#relatorio");
  const form = pagina.querySelector("#form-relatorio");

  async function carregar() {
    alvo.innerHTML = esqueletoTabela(5);
    const r = await api(`/gestao/relatorios/sessoes?${consultaRelatorio()}`);
    if (!ainda()) return;
    const tot = r.totais || {};
    const linhas = r.sessoes || [];
    if (!linhas.length) {
      alvo.innerHTML = `<div class="painel">${vazio("Nenhuma sessão nesse período", "Mude as datas ou tire algum filtro.")}</div>`;
      return;
    }
    const ind = (rotulo, valor, detalhe) => `<div class="indicador"><span>${rotulo}</span><strong>${valor}</strong><small>${detalhe}</small></div>`;
    alvo.innerHTML = `
      <div class="indicadores indicadores-compactos">
        ${ind("Inscritos", (tot.inscritos ?? 0).toLocaleString("pt-BR"), `${plural(linhas.length, "sessão", "sessões")}`)}
        ${ind("Presentes", (tot.presentes ?? 0).toLocaleString("pt-BR"), `${tot.presentesPresencial ?? 0} presencial · ${tot.presentesOnline ?? 0} online`)}
        ${ind("Presença", tot.taxaPresenca == null ? "–" : `${tot.taxaPresenca}%`, `${tot.naoCompareceram ?? 0} não compareceram`)}
        ${ind("Certificados", (tot.certificados ?? 0).toLocaleString("pt-BR"), `${tot.voluntarios ?? 0} voluntários`)}
      </div>
      <div class="painel"><div class="tabela-rolagem"><table class="data-table tabela-relatorio">
        <thead><tr><th>Evento</th><th>Sessão</th><th>Data</th>${COLUNAS_RELATORIO.map(([, n]) => `<th class="num">${n}</th>`).join("")}</tr></thead>
        <tbody>${linhas.map((s) => `<tr class="linha-link" data-sessao-rel="${s.sessaoId}">
          <td>${esc(s.eventoTitulo)}${s.eventoCancelado ? ` ${badge("Cancelado", "neutral")}` : ""}${s.organizadorSigla ? `<small class="bloco">${esc(s.organizadorSigla)}</small>` : ""}</td>
          <td><a href="#relatorios/sessao/${s.sessaoId}"><b>${esc(s.sessaoTitulo)}</b></a><small class="bloco">${esc(ROTULO.tipoSessao[s.tipo] || s.tipo)} · ${esc(ROTULO.formato[s.espacoTipo] || "")}</small></td>
          <td class="dado">${dataBr(s.data)}<small class="bloco">${hora(s.horaInicio)}–${hora(s.horaFim)}</small></td>
          ${COLUNAS_RELATORIO.map(([k]) => `<td class="num">${celulaNumero(k, s[k])}</td>`).join("")}
        </tr>`).join("")}</tbody>
        <tfoot><tr><th colspan="3">Total</th>${COLUNAS_RELATORIO.map(([k]) => `<th class="num">${celulaNumero(k, tot[k])}</th>`).join("")}</tr></tfoot>
      </table></div></div>
      <p class="texto-ajuda">"Não compareceram" e "% Presença" só contam depois que a sessão termina. Clique numa sessão para ver a lista nominal.</p>`;
  }
  form.addEventListener("submit", (e) => {
    e.preventDefault();
    const d = lerFormulario(form);
    if (d.inicio && d.fim && d.fim < d.inicio) { avisar("A data final é antes da inicial.", "error"); return; }
    Object.assign(filtroRelatorio, { inicio: d.inicio || "", fim: d.fim || "", eventoId: d.eventoId || "", organizadorId: d.organizadorId || "" });
    carregar().catch((ex) => { alvo.innerHTML = erroTela(ex.message); });
  });
  pagina.querySelector("#limpar-relatorio").addEventListener("click", () => {
    Object.assign(filtroRelatorio, { inicio: "", fim: "", eventoId: "", organizadorId: "" });
    form.reset();
    form.querySelectorAll("input").forEach((i) => { i.value = ""; });
    form.querySelectorAll("select").forEach((s) => { s.value = ""; });
    carregar().catch((ex) => { alvo.innerHTML = erroTela(ex.message); });
  });
  alvo.addEventListener("click", (e) => {
    const linha = e.target.closest("[data-sessao-rel]");
    if (linha && !e.target.closest("a")) ir(`#relatorios/sessao/${linha.dataset.sessaoRel}`);
  });
  ligarExportacao(pagina, (formato) => `/gestao/relatorios/sessoes?${consultaRelatorio({ formato })}`, "relatorio-sessoes");
  await carregar();
}

/** Botões [data-exportar="csv|pdf"]: baixa com o token e o nome do Content-Disposition. */
function ligarExportacao(pagina, montarCaminho, nomeBase) {
  pagina.querySelectorAll("[data-exportar]").forEach((b) => b.addEventListener("click", async () => {
    const formato = b.dataset.exportar;
    b.disabled = true; b.setAttribute("aria-busy", "true");
    try { await baixarDaApi(montarCaminho(formato), `${nomeBase}.${formato}`); }
    catch (ex) { avisarErro(ex); }
    finally { b.disabled = false; b.removeAttribute("aria-busy"); }
  }));
}

async function renderRelatorioSessao(pagina, sessaoId, ainda) {
  pagina.innerHTML = esqueletoTabela(4);
  const r = await api(`/gestao/relatorios/sessoes/${sessaoId}/participantes`);
  if (!ainda()) return;
  const s = r.sessao || {};
  const participantes = r.participantes || [];
  const voluntarios = r.voluntarios || [];
  const filtro = { texto: "", status: "" };
  pagina.innerHTML = cabecalho({
    migalhas: [["Relatórios", "#relatorios"], [s.sessaoTitulo || "Sessão"]],
    titulo: s.sessaoTitulo || "Lista nominal",
    texto: `${esc(s.eventoTitulo || "")} · <span class="dado">${dataBr(s.data)} ${hora(s.horaInicio)}–${hora(s.horaFim)}</span> · ${esc(s.espacoNome || "")}`,
    acoes: `<button class="btn btn-secondary" type="button" data-exportar="csv">${ic("i-baixar")}Exportar CSV</button><button class="btn btn-secondary" type="button" data-exportar="pdf">${ic("i-baixar")}Exportar PDF</button>`,
  }) + `
    <div class="indicadores indicadores-compactos">
      <div class="indicador"><span>Inscritos</span><strong>${s.inscritos ?? 0}</strong><small>${s.confirmadasPresencial ?? 0} presencial · ${s.confirmadasOnline ?? 0} online</small></div>
      <div class="indicador"><span>Presentes</span><strong>${s.presentes ?? 0}</strong><small>${s.extras ?? 0} extras na porta</small></div>
      <div class="indicador"><span>Presença</span><strong>${s.taxaPresenca == null ? "–" : `${s.taxaPresenca}%`}</strong><small>${s.naoCompareceram ?? 0} não compareceram</small></div>
      <div class="indicador"><span>Certificados</span><strong>${s.certificados ?? 0}</strong><small>${s.voluntarios ?? 0} voluntários</small></div>
    </div>
    <div class="ferramentas">
      <label class="busca">${ic("i-busca")}<input id="busca-nominal" type="search" placeholder="Nome, e-mail ou RA" aria-label="Buscar participante"></label>
      <select class="seletor" id="status-nominal" aria-label="Situação"><option value="">Todas as situações</option><option value="presentes">Presentes</option><option value="ausentes">Não compareceram</option><option value="EM_ESPERA">Na fila</option><option value="CANCELADA">Canceladas</option></select>
    </div>
    <div id="nominal"></div>
    ${voluntarios.length ? `<h2 class="titulo-secao">Voluntários</h2><div class="painel"><div class="tabela-rolagem"><table class="data-table"><thead><tr><th>Pessoa</th><th>RA</th><th>Função</th><th>Certificado</th></tr></thead>
      <tbody>${voluntarios.map((v) => `<tr><td><b>${esc(v.nome)}</b></td><td class="dado">${v.ra ? esc(raFormatado(v.ra)) : "–"}</td><td>${esc(v.funcao || "–")}</td><td>${v.certificadoEmitido || v.certificadoCodigo ? badge("Emitido", "success") : badge("Ainda não", "neutral")}</td></tr>`).join("")}</tbody></table></div></div>` : ""}`;

  const alvo = pagina.querySelector("#nominal");
  function desenhar() {
    const t = filtro.texto.toLowerCase(), d = raDigitos(filtro.texto);
    const lista = participantes.filter((p) => {
      if (filtro.status === "presentes" && !p.presente) return false;
      if (filtro.status === "ausentes" && (p.presente || !["AUSENTE", "CONFIRMADA"].includes(p.status))) return false;
      if (["EM_ESPERA", "CANCELADA"].includes(filtro.status) && p.status !== filtro.status) return false;
      return !t || `${p.nome} ${p.email || ""}`.toLowerCase().includes(t) || (d && (p.ra || "").includes(d));
    });
    alvo.innerHTML = lista.length ? `<div class="painel"><div class="tabela-rolagem"><table class="data-table">
      <thead><tr><th>Participante</th><th>RA</th><th>Modo</th><th>Situação</th><th>Inscrição</th><th>Entrada</th><th>Saída</th><th>Presente</th><th>Certificado</th></tr></thead>
      <tbody>${lista.map((p) => `<tr>
        <td><b>${esc(p.nome)}</b><small class="bloco">${esc(p.email || "")}${p.temConta ? "" : " · sem conta"}</small></td>
        <td class="dado">${p.ra ? esc(raFormatado(p.ra)) : "–"} ${p.ead ? badge("EaD", "info") : ""}</td>
        <td>${esc(ROTULO.modo[p.modo] || "–")}</td>
        <td>${badgeInscricao(p.status, p.extra, null)}</td>
        <td class="dado">${dataHora(p.inscritoEm)}</td>
        <td class="dado">${p.entradaEm ? horaDe(p.entradaEm) : "–"}${p.metodo ? `<small class="bloco">${esc(ROTULO.metodo[p.metodo] || "")}</small>` : ""}</td>
        <td class="dado">${p.saidaEm ? horaDe(p.saidaEm) : "–"}</td>
        <td>${p.presente ? `<span class="presente-sim">${ic("i-check")}Sim</span>` : `<span class="texto-ajuda">Não</span>`}</td>
        <td class="dado">${p.certificadoCodigo ? esc(p.certificadoCodigo) : "–"}</td>
      </tr>`).join("")}</tbody></table></div>
      <div class="paginacao"><span>${plural(lista.length, "pessoa", "pessoas")}${lista.length !== participantes.length ? ` de ${participantes.length}` : ""}</span></div></div>`
      : `<div class="painel">${vazio(participantes.length ? "Ninguém com esse filtro" : "Nenhuma inscrição nesta sessão")}</div>`;
  }
  pagina.querySelector("#busca-nominal").addEventListener("input", (e) => { filtro.texto = e.target.value.trim(); desenhar(); });
  pagina.querySelector("#status-nominal").addEventListener("change", (e) => { filtro.status = e.target.value; desenhar(); });
  ligarExportacao(pagina, (formato) => `/gestao/relatorios/sessoes/${sessaoId}/participantes?formato=${formato}`, `lista-sessao-${sessaoId}`);
  desenhar();
}

registrarRota("relatorios", { papeis: ["ORGANIZADOR"], titulo: "Relatórios", render: renderRelatorios });
