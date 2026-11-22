// Auditório Inteligente · gestão: visão geral, eventos, sessões e inscritos.

const ORG = ["ORGANIZADOR"];

/** Junta /eventos com os totais do /gestao/dashboard. */
async function eventosComTotais() {
  const [eventos, painel] = await Promise.all([api("/eventos"), api("/gestao/dashboard")]);
  const porId = new Map(painel.map((p) => [p.eventoId, p]));
  return eventos.map((e) => ({ ...e, totais: porId.get(e.id) || null }));
}
/** Para a capa ilustrada de um evento sem foto: o nome do primeiro local das sessões. */
function localDoEvento(totais) {
  return totais && totais.sessoes && totais.sessoes[0] ? totais.sessoes[0].espacoNome : "";
}
function capaEvento(e, status = "") {
  return capa({ imagemUrl: e.imagemUrl, nome: localDoEvento(e.totais) || e.titulo }, { status, tipo: false });
}

// ===========================================================================
// Visão geral
// ===========================================================================

async function renderVisao(pagina, params, ainda) {
  const hoje = new Date().toLocaleDateString("pt-BR", { weekday: "long", day: "numeric", month: "long" });
  pagina.innerHTML = cabecalho({
    titulo: "Visão geral",
    texto: hoje.charAt(0).toUpperCase() + hoje.slice(1),
    acoes: `<a class="btn btn-primary" href="#evento-novo">${ic("i-mais")}Novo evento</a>`,
  }) + `<div id="visao">${esqueletoTabela(4)}</div>`;

  const [painel, sessoesHoje] = await Promise.all([api("/gestao/dashboard"), api("/assistente/sessoes").catch(() => [])]);
  if (!ainda()) return;
  const abertos = painel.filter((e) => e.statusExibicao === "ABERTO");
  const soma = (lista, campo) => lista.reduce((t, x) => t + (x[campo] || 0), 0);
  const lotadas = abertos.flatMap((e) => e.sessoes).filter((s) => s.momento === "FUTURA" && s.vagasRestantes <= 0);

  const indicador = (rotulo, valor, detalhe, icone) => `<div class="indicador"><div class="indicador-topo"><span>${rotulo}</span><span class="indicador-icone">${ic(icone, 18)}</span></div><strong>${valor}</strong><small>${detalhe}</small></div>`;

  const linhas = abertos.length ? abertos.map((e) => `
    <tr class="linha-link" data-ir="#evento/${e.eventoId}">
      <td><div class="pessoa"><div class="miniatura">${Capas.capaHtml({ imagemUrl: e.imagemUrl, nome: localDoEvento(e) || e.titulo })}</div><div><a href="#evento/${e.eventoId}"><b>${esc(e.titulo)}</b></a><small>${esc(e.organizadorNome || plural(e.totalSessoes, "sessão", "sessões"))}</small></div></div></td>
      <td class="dado">${periodoEvento(e.dataInicio, e.dataFim)}</td>
      <td>${ocupacao(e.confirmadas, e.vagas)}</td>
      <td class="num">${e.emEspera || "–"}</td>
    </tr>`).join("") : `<tr class="empty-row"><td colspan="4">Nenhum evento aberto. <a href="#evento-novo">Criar um evento</a></td></tr>`;

  const hojeLista = sessoesHoje.length ? sessoesHoje.map((s) => `
    <li class="hoje-item">
      <span class="hoje-hora dado">${hora(s.horaInicio)}</span>
      <div><b>${esc(s.titulo)}</b><small>${esc(s.espacoNome || "")} · ${s.confirmadas}/${s.vagas} confirmadas</small></div>
      ${s.momento === "EM_ANDAMENTO" ? badge("Agora", "info") : s.momento === "ENCERRADA" ? badge("Encerrada", "neutral") : ""}
    </li>`).join("") : `<li class="texto-ajuda">Nenhuma sessão hoje.</li>`;

  pagina.querySelector("#visao").innerHTML = `
    <div class="indicadores">
      ${indicador("Eventos abertos", abertos.length, `${plural(soma(abertos, "totalSessoes"), "sessão", "sessões")}`, "i-agenda")}
      ${indicador("Inscrições confirmadas", soma(abertos, "confirmadas").toLocaleString("pt-BR"), `de ${soma(abertos, "vagas").toLocaleString("pt-BR")} vagas`, "i-pessoas")}
      ${indicador("Na fila de espera", soma(abertos, "emEspera"), lotadas.length ? `${plural(lotadas.length, "sessão lotada", "sessões lotadas")}` : "nenhuma sessão lotada", "i-ampulheta")}
      ${indicador("Extras na porta", soma(abertos, "extras"), "registrados pelos assistentes", "i-porta")}
    </div>
    <div class="colunas">
      <section class="painel">
        <div class="painel-topo"><h2>Eventos abertos</h2><a class="btn btn-link btn-sm" href="#eventos">Todos os eventos</a></div>
        <div class="tabela-rolagem"><table class="data-table"><thead><tr><th>Evento</th><th>Período</th><th>Ocupação</th><th class="num">Fila</th></tr></thead><tbody>${linhas}</tbody></table></div>
      </section>
      <section class="painel">
        <div class="painel-topo"><h2>Hoje</h2><a class="btn btn-link btn-sm" href="#porta">Porta do evento</a></div>
        <ul class="hoje">${hojeLista}</ul>
      </section>
    </div>`;
  pagina.querySelector("#visao").addEventListener("click", (e) => {
    const linha = e.target.closest("[data-ir]");
    if (linha && !e.target.closest("a")) ir(linha.dataset.ir);
  });
}
registrarRota("visao", { papeis: ORG, titulo: "Visão geral", render: renderVisao });

// ===========================================================================
// Eventos (lista)
// ===========================================================================

const filtroEventos = { texto: "", status: "ABERTO" };

async function renderEventos(pagina, params, ainda) {
  pagina.innerHTML = cabecalho({ titulo: "Eventos", acoes: `<a class="btn btn-primary" href="#evento-novo">${ic("i-mais")}Novo evento</a>` }) + `<div id="eventos">${esqueletoCards(3)}</div>`;
  const eventos = await eventosComTotais();
  if (!ainda()) return;
  const alvo = pagina.querySelector("#eventos");
  const contar = (st) => eventos.filter((e) => !st || e.statusExibicao === st).length;
  const chips = [["ABERTO", "Abertos"], ["ENCERRADO", "Encerrados"], ["CANCELADO", "Cancelados"], ["", "Todos"]];

  function desenhar() {
    const t = filtroEventos.texto.toLowerCase();
    const lista = eventos
      .filter((e) => !filtroEventos.status || e.statusExibicao === filtroEventos.status)
      .filter((e) => !t || `${e.titulo} ${e.organizadorNome || ""}`.toLowerCase().includes(t))
      .sort((a, b) => (filtroEventos.status === "ABERTO" ? a.dataInicio.localeCompare(b.dataInicio) : b.dataInicio.localeCompare(a.dataInicio)));
    alvo.querySelector("#lista-eventos").innerHTML = lista.length
      ? `<div class="grade-cards">${lista.map(cartaoEvento).join("")}</div>`
      : `<div class="painel">${eventos.length ? vazio("Nenhum evento aqui", "Troque o filtro ou a busca.") : vazio("Nenhum evento cadastrado", "Comece criando o primeiro evento da FCI.", `<a class="btn btn-primary btn-sm" href="#evento-novo">Novo evento</a>`)}</div>`;
  }
  alvo.innerHTML = `
    <div class="ferramentas">
      <label class="busca">${ic("i-busca")}<input id="busca-eventos" type="search" placeholder="Buscar evento" value="${esc(filtroEventos.texto)}" aria-label="Buscar evento"></label>
      <div class="chips" role="group" aria-label="Situação">${chips.map(([st, nome]) => `<button class="chip" type="button" data-status="${st}" aria-pressed="${filtroEventos.status === st}">${nome}<span class="contador">${contar(st)}</span></button>`).join("")}</div>
    </div>
    <div id="lista-eventos"></div>`;
  alvo.querySelector("#busca-eventos").addEventListener("input", (e) => { filtroEventos.texto = e.target.value.trim(); desenhar(); });
  alvo.addEventListener("click", (e) => {
    const chip = e.target.closest("[data-status]");
    if (chip) {
      filtroEventos.status = chip.dataset.status;
      alvo.querySelectorAll("[data-status]").forEach((c) => c.setAttribute("aria-pressed", String(c === chip)));
      desenhar();
      return;
    }
    const excluir = e.target.closest("[data-excluir-evento]");
    if (excluir) excluirEvento(eventos.find((x) => String(x.id) === excluir.dataset.excluirEvento), () => renderizarRota());
  });
  desenhar();
}

function cartaoEvento(e) {
  const t = e.totais;
  const status = e.statusExibicao === "ABERTO" ? "" : `<span class="badge badge-sobre-imagem badge-neutral">${esc(ROTULO.statusEvento[e.statusExibicao] || e.statusExibicao)}</span>`;
  const apagado = e.statusExibicao !== "ABERTO" ? " card-apagado" : "";
  return `<article class="card card-interativo${apagado}">
    <a class="card-link" href="#evento/${e.id}" aria-label="Abrir ${esc(e.titulo)}"></a>
    ${capaEvento(e, status)}
    <div class="card-corpo">
      ${e.organizadorNome ? `<span class="rotulo rotulo-marca">${esc(e.organizadorNome)}</span>` : ""}
      <h3>${esc(e.titulo)}</h3>
      <ul class="fatos">
        <li>${ic("i-agenda")}<span class="dado">${periodoEvento(e.dataInicio, e.dataFim)}</span></li>
        <li>${ic("i-relogio")}<span>${t ? plural(t.totalSessoes, "sessão", "sessões") : "Sem sessões"}</span></li>
      </ul>
      ${t && t.vagas ? ocupacao(t.confirmadas, t.vagas) : ""}
      ${e.statusExibicao === "CANCELADO" && e.motivoCancelamento ? `<p class="texto-ajuda">Motivo: ${esc(e.motivoCancelamento)}</p>` : ""}
    </div>
    <div class="card-rodape">
      <span class="texto-ajuda">${t && t.emEspera ? `${t.emEspera} na fila` : t ? `${t.confirmadas} inscritos` : ""}</span>
      <span class="acoes-icone">
        <a class="btn-icon" href="#evento/${e.id}/editar" aria-label="Editar ${esc(e.titulo)}">${ic("i-lapis")}</a>
        ${e.statusExibicao !== "CANCELADO" ? `<button class="btn-icon danger" type="button" data-excluir-evento="${e.id}" aria-label="Excluir ou cancelar ${esc(e.titulo)}">${ic("i-lixo")}</button>` : ""}
      </span>
    </div>
  </article>`;
}
registrarRota("eventos", { papeis: ORG, titulo: "Eventos", render: renderEventos });

/** Spec da gestão de eventos: sem sessões → exclui; com sessões → cancela com motivo; já começou → a API recusa. */
async function excluirEvento(evento, depois) {
  const temSessoes = evento.totais ? evento.totais.totalSessoes > 0 : true;
  if (!temSessoes) {
    const ok = await confirmar({ titulo: `Excluir "${evento.titulo}"?`, texto: "O evento não tem sessões e será apagado.", confirmar: "Excluir evento", perigo: true });
    if (!ok) return;
    try { await api(`/eventos/${evento.id}`, { method: "DELETE" }); avisar("Evento excluído."); depois(); }
    catch (e) { avisarErro(e); }
    return;
  }
  abrirDialogo({
    titulo: `Cancelar "${evento.titulo}"?`,
    texto: "O evento já tem sessões, então ele não é apagado: fica como cancelado, e todos os inscritos recebem o motivo por aviso e e-mail. Se alguma sessão já começou, não é possível cancelar.",
    corpo: `<label class="campo" for="motivo">Motivo do cancelamento <span class="obrigatorio">*</span><textarea id="motivo" name="motivo" required maxlength="500" placeholder="Ex.: o palestrante não poderá comparecer e a nova data ainda será definida."></textarea></label>`,
    confirmar: "Cancelar evento",
    cancelar: "Voltar",
    perigo: true,
    aoConfirmar: async (d) => {
      await api(`/eventos/${evento.id}?motivo=${encodeURIComponent(d.motivo)}`, { method: "DELETE" });
      avisar("Evento cancelado. Os inscritos foram avisados.");
      depois();
    },
  });
}

// ===========================================================================
// Evento (detalhe): sessões e inscritos
// ===========================================================================

async function renderEvento(pagina, params, ainda) {
  const id = params[0];
  if (params[1] === "editar") return renderFormEvento(pagina, params, ainda);
  const aba = params[1] === "inscritos" ? "inscritos" : "sessoes";
  pagina.innerHTML = esqueletoTabela(4);

  const [evento, painel, sessoes] = await Promise.all([api(`/eventos/${id}`), api("/gestao/dashboard"), api(`/sessoes?eventoId=${id}`)]);
  if (!ainda()) return;
  const totais = painel.find((p) => String(p.eventoId) === String(id)) || { sessoes: [], vagas: 0, confirmadas: 0, emEspera: 0, extras: 0, canceladas: 0, totalSessoes: 0 };
  evento.totais = totais;
  const aberto = evento.statusExibicao === "ABERTO";

  pagina.innerHTML = `
    <nav class="migalhas"><a href="#eventos">Eventos</a><span>${esc(evento.titulo)}</span></nav>
    <section class="evento-cabeca evento-cabeca-gestao">
      ${capaEvento(evento)}
      <div class="evento-cabeca-texto">
        <div class="linha-status">${badgeEvento(evento.statusExibicao)}${evento.organizadorNome ? `<span class="rotulo rotulo-marca">${esc(evento.organizadorNome)}</span>` : ""}</div>
        <h1>${esc(evento.titulo)}</h1>
        <p class="dado">${dataBr(evento.dataInicio)}${evento.dataFim !== evento.dataInicio ? ` a ${dataBr(evento.dataFim)}` : ""}</p>
        ${evento.descricao ? `<p class="evento-descricao">${esc(evento.descricao)}</p>` : ""}
        ${evento.statusExibicao === "CANCELADO" && evento.motivoCancelamento ? `<p class="aviso-linha">${ic("i-alerta")}Cancelado: ${esc(evento.motivoCancelamento)}</p>` : ""}
        <div class="acoes">
          <a class="btn btn-secondary btn-sm" href="#evento/${id}/editar">${ic("i-lapis")}Editar dados</a>
          ${evento.statusExibicao !== "CANCELADO" ? `<button class="btn btn-ghost btn-sm" type="button" id="excluir-evento">${ic("i-lixo")}${totais.totalSessoes ? "Cancelar evento" : "Excluir"}</button>` : ""}
        </div>
      </div>
    </section>
    <div class="indicadores indicadores-compactos">
      <div class="indicador"><span>Vagas</span><strong>${totais.vagas}</strong><small>${plural(totais.totalSessoes, "sessão", "sessões")}</small></div>
      <div class="indicador"><span>Confirmadas</span><strong>${totais.confirmadas}</strong><small>${totais.vagas ? `${totais.ocupacaoPercentual}% ocupado` : "–"}</small></div>
      <div class="indicador"><span>Fila de espera</span><strong>${totais.emEspera}</strong><small>sobe sozinha quando abre vaga</small></div>
      <div class="indicador"><span>Extras na porta</span><strong>${totais.extras}</strong><small>${totais.canceladas} canceladas</small></div>
    </div>
    <div class="abas" role="tablist">
      <a class="aba" role="tab" href="#evento/${id}" aria-selected="${aba === "sessoes"}">Sessões <span class="contador-aba">${sessoes.length}</span></a>
      <a class="aba" role="tab" href="#evento/${id}/inscritos" aria-selected="${aba === "inscritos"}">Inscritos <span class="contador-aba">${totais.confirmadas + totais.emEspera}</span></a>
    </div>
    <div id="conteudo-aba"></div>`;

  const excluir = pagina.querySelector("#excluir-evento");
  if (excluir) excluir.addEventListener("click", () => excluirEvento(evento, () => renderizarRota()));

  const alvo = pagina.querySelector("#conteudo-aba");
  if (aba === "sessoes") desenharSessoes(alvo, evento, sessoes, totais, aberto);
  else await desenharInscritos(alvo, evento, sessoes, ainda, params[2]);
}

function desenharSessoes(alvo, evento, sessoes, totais, aberto) {
  const porId = new Map(totais.sessoes.map((s) => [s.sessaoId, s]));
  const ordenadas = [...sessoes].sort((a, b) => `${a.dataInicio}${a.horaInicio}`.localeCompare(`${b.dataInicio}${b.horaInicio}`));
  const linhas = ordenadas.map((s) => {
    const t = porId.get(s.id);
    const momento = t ? t.momento : "FUTURA";
    const presenca = t ? [
      `<b class="dado">${t.comPresenca ?? 0}</b> presentes`,
      t.online ? `${t.online} online` : "",
      t.ausentes ? `${t.ausentes} não vieram` : "",
    ].filter(Boolean).join(" · ") : "–";
    return `<tr>
      <td><a class="link-discreto" href="#sessao/${evento.id}/${s.id}"><b>${esc(s.titulo)}</b></a><small class="bloco">${esc(ROTULO.tipoSessao[s.tipo] || s.tipo)}${s.nomePalestrante ? ` · ${esc(s.nomePalestrante)}` : ""}</small></td>
      <td><span class="dado">${quandoSessao(s)}</span><small class="bloco">${esc(ROTULO.momento[momento])}</small></td>
      <td>${esc(s.espacoNome || "–")}</td>
      <td>${t ? ocupacao(t.confirmadas, t.vagas) : ocupacao(0, s.vagas)}${t && t.emEspera ? `<small class="bloco">${t.emEspera} na fila</small>` : ""}</td>
      <td><span class="texto-ajuda">${presenca}</span></td>
      <td class="actions">
        <a class="btn btn-secondary btn-sm" href="#sessao/${evento.id}/${s.id}">Gerenciar</a>
        <button class="btn-icon" type="button" data-editar-sessao="${s.id}" aria-label="Editar ${esc(s.titulo)}">${ic("i-lapis")}</button>
        <button class="btn-icon danger" type="button" data-excluir-sessao="${s.id}" aria-label="Excluir ${esc(s.titulo)}">${ic("i-lixo")}</button>
      </td>
    </tr>`;
  }).join("");

  alvo.innerHTML = `
    <div class="ferramentas ferramentas-fim">
      ${aberto ? `<button class="btn btn-primary" type="button" id="nova-sessao">${ic("i-mais")}Nova sessão</button>` : `<span class="texto-ajuda">Evento ${esc((ROTULO.statusEvento[evento.statusExibicao] || "").toLowerCase())}: não recebe sessões novas.</span>`}
    </div>
    ${sessoes.length
      ? `<div class="painel"><div class="tabela-rolagem"><table class="data-table"><thead><tr><th>Sessão</th><th>Quando</th><th>Local</th><th>Ocupação</th><th>Presença</th><th></th></tr></thead><tbody>${linhas}</tbody></table></div></div>`
      : `<div class="painel">${vazio("Nenhuma sessão ainda", "Cada sessão tem horário, local e vagas próprios. É ela que aparece no catálogo.", aberto ? `<button class="btn btn-primary btn-sm" type="button" data-nova-sessao>Criar a primeira sessão</button>` : "")}</div>`}`;

  alvo.addEventListener("click", async (e) => {
    if (e.target.closest("#nova-sessao, [data-nova-sessao]")) { formSessao(evento, null); return; }
    const editar = e.target.closest("[data-editar-sessao]");
    if (editar) { formSessao(evento, sessoes.find((s) => String(s.id) === editar.dataset.editarSessao)); return; }
    const excluir = e.target.closest("[data-excluir-sessao]");
    if (excluir) {
      const s = sessoes.find((x) => String(x.id) === excluir.dataset.excluirSessao);
      const ok = await confirmar({ titulo: `Excluir "${s.titulo}"?`, texto: "A sessão sai do catálogo. Se já tiver inscritos, a API pode recusar.", confirmar: "Excluir sessão", perigo: true });
      if (!ok) return;
      try { await api(`/sessoes/${s.id}`, { method: "DELETE" }); avisar("Sessão excluída."); renderizarRota(); }
      catch (ex) { avisarErro(ex); }
    }
  });
}

async function desenharInscritos(alvo, evento, sessoes, ainda, sessaoInicial) {
  const estadoInscritos = { sessao: sessaoInicial || "", status: "", texto: "" };
  const opSessoes = sessoes.map((s) => `<option value="${s.id}" ${String(s.id) === estadoInscritos.sessao ? "selected" : ""}>${esc(s.titulo)} · ${dataCurta(s.dataInicio)}</option>`).join("");
  alvo.innerHTML = `
    <div class="ferramentas">
      <label class="busca">${ic("i-busca")}<input id="busca-inscritos" type="search" placeholder="Buscar por nome ou e-mail" aria-label="Buscar inscrito"></label>
      <select class="seletor" id="filtro-sessao" aria-label="Sessão"><option value="">Todas as sessões</option>${opSessoes}</select>
      <select class="seletor" id="filtro-status" aria-label="Situação"><option value="">Todas as situações</option><option value="CONFIRMADA">Confirmadas</option><option value="EM_ESPERA">Na fila</option><option value="CANCELADA">Canceladas</option></select>
      <button class="btn btn-secondary" type="button" id="baixar-csv" style="margin-left:auto">${ic("i-baixar")}Baixar lista (CSV)</button>
    </div>
    <div id="tabela-inscritos">${esqueletoTabela(4)}</div>`;
  const tabela = alvo.querySelector("#tabela-inscritos");
  let atuais = [];

  function desenhar() {
    const t = estadoInscritos.texto.toLowerCase();
    const lista = atuais.filter((i) => !t || `${i.nome} ${i.email}`.toLowerCase().includes(t));
    const mostrarSessao = !estadoInscritos.sessao;
    tabela.innerHTML = lista.length ? `<div class="painel"><div class="tabela-rolagem"><table class="data-table">
      <thead><tr><th>Participante</th>${mostrarSessao ? "<th>Sessão</th>" : ""}<th>Situação</th><th>Desde</th><th></th></tr></thead>
      <tbody>${lista.map((i) => `<tr>
        <td><div class="pessoa"><span class="avatar avatar-sm">${esc(iniciais(i.nome))}</span><div><b>${esc(i.nome)}</b><small>${esc(i.email)}${i.temConta ? "" : " · sem conta"}</small></div></div></td>
        ${mostrarSessao ? `<td>${esc(i.sessaoTitulo)}</td>` : ""}
        <td>${badgeInscricao(i.status, i.extra, i.posicaoFila)}${i.registradaPor ? `<small class="bloco">na porta, por ${esc(i.registradaPor)}</small>` : ""}</td>
        <td class="dado">${dataHora(i.status === "CANCELADA" ? i.canceladaEm : i.criadaEm)}</td>
        <td class="actions">${i.status !== "CANCELADA" ? `<button class="btn btn-ghost btn-sm" type="button" data-cancelar-inscricao="${i.inscricaoId}" data-nome="${esc(i.nome)}">Cancelar</button>` : ""}</td>
      </tr>`).join("")}</tbody></table></div>
      <div class="paginacao"><span>${plural(lista.length, "inscrição", "inscrições")}${lista.length !== atuais.length ? ` de ${atuais.length}` : ""}</span></div></div>`
      : `<div class="painel">${vazio(atuais.length ? "Ninguém com essa busca" : "Nenhuma inscrição", atuais.length ? "" : "Quando alguém se inscrever pelo catálogo, aparece aqui.")}</div>`;
  }
  async function carregar() {
    const q = estadoInscritos.status ? `?status=${estadoInscritos.status}` : "";
    const caminho = estadoInscritos.sessao ? `/gestao/sessoes/${estadoInscritos.sessao}/inscricoes${q}` : `/gestao/eventos/${evento.id}/inscricoes${q}`;
    tabela.innerHTML = esqueletoTabela(4);
    atuais = await api(caminho);
    if (ainda()) desenhar();
  }

  alvo.querySelector("#busca-inscritos").addEventListener("input", (e) => { estadoInscritos.texto = e.target.value.trim(); desenhar(); });
  alvo.querySelector("#filtro-sessao").addEventListener("change", (e) => { estadoInscritos.sessao = e.target.value; carregar().catch(avisarErro); });
  alvo.querySelector("#filtro-status").addEventListener("change", (e) => { estadoInscritos.status = e.target.value; carregar().catch(avisarErro); });
  alvo.querySelector("#baixar-csv").addEventListener("click", () => {
    const situacao = (i) => i.status === "CONFIRMADA" ? (i.extra ? "Confirmada (extra)" : "Confirmada") : i.status === "EM_ESPERA" ? `Fila (${i.posicaoFila || "-"}º)` : "Cancelada";
    baixarCsv(`inscritos-${evento.titulo.toLowerCase().replace(/[^a-z0-9]+/gi, "-")}.csv`,
      ["Nome", "E-mail", "Sessão", "Situação", "Inscrito em", "Cancelado em"],
      atuais.map((i) => [i.nome, i.email, i.sessaoTitulo, situacao(i), dataHora(i.criadaEm), dataHora(i.canceladaEm)]));
  });
  tabela.addEventListener("click", async (e) => {
    const b = e.target.closest("[data-cancelar-inscricao]");
    if (!b) return;
    const ok = await confirmar({ titulo: `Cancelar a inscrição de ${b.dataset.nome}?`, texto: "A pessoa recebe um aviso. Se houver fila, a vaga vai para a próxima pessoa.", confirmar: "Cancelar inscrição", perigo: true });
    if (!ok) return;
    try { await api(`/gestao/inscricoes/${b.dataset.cancelarInscricao}`, { method: "DELETE" }); avisar("Inscrição cancelada."); await carregar(); }
    catch (ex) { avisarErro(ex); }
  });
  await carregar();
}
registrarRota("evento", { papeis: ORG, titulo: "Evento", menu: "eventos", render: renderEvento });

// ===========================================================================
// Formulário de sessão (diálogo)
// ===========================================================================

let cacheEspacos = null;
async function espacosAtivos() {
  if (!cacheEspacos) cacheEspacos = (await api("/espacos")).filter((e) => e.status !== "INATIVO");
  return cacheEspacos;
}
function rotuloEspaco(e) {
  if (e.tipo === "ONLINE") return `${e.nome} · online`;
  return `${e.nome}${e.predioNome ? ` · ${e.predioNome}` : ""} · ${e.capacidade} lugares`;
}

async function formSessao(evento, sessao) {
  let espacos;
  try { espacos = await espacosAtivos(); } catch (e) { avisarErro(e); return; }
  const s = sessao || { tipo: "PALESTRA", dataInicio: evento.dataInicio, dataFim: evento.dataInicio };
  const opTipos = Object.entries(ROTULO.tipoSessao).map(([k, v]) => `<option value="${k}" ${k === s.tipo ? "selected" : ""}>${v}</option>`).join("");

  abrirDialogo({
    titulo: sessao ? "Editar sessão" : "Nova sessão",
    texto: `Em <b>${esc(evento.titulo)}</b>. O sistema não deixa duas sessões no mesmo local e horário.`,
    largo: true,
    confirmar: sessao ? "Salvar sessão" : "Criar sessão",
    corpo: `
      <label class="campo" for="s-titulo">Título <span class="obrigatorio">*</span><input id="s-titulo" name="titulo" required maxlength="200" value="${esc(s.titulo || "")}" placeholder="Ex.: Palestra de abertura"></label>
      <div class="linha-campos">
        <label class="campo" for="s-tipo">Tipo<select id="s-tipo" name="tipo">${opTipos}</select></label>
        <label class="campo" for="s-palestrante">Palestrante<input id="s-palestrante" name="nomePalestrante" maxlength="200" value="${esc(s.nomePalestrante || "")}"></label>
        <label class="campo" for="s-monitor">Monitor<input id="s-monitor" name="nomeMonitor" maxlength="200" value="${esc(s.nomeMonitor || "")}"></label>
      </div>
      <label class="campo" for="s-desc">Descrição<textarea id="s-desc" name="descricao" rows="3" placeholder="O que vai acontecer e para quem é.">${esc(s.descricao || "")}</textarea></label>
      <div class="linha-campos">
        <label class="campo" for="s-di">Início <span class="obrigatorio">*</span><input id="s-di" name="dataInicio" type="date" required value="${s.dataInicio || ""}" min="${evento.dataInicio}" max="${evento.dataFim}"></label>
        <label class="campo" for="s-hi">Hora <span class="obrigatorio">*</span><input id="s-hi" name="horaInicio" type="time" required value="${hora(s.horaInicio)}"></label>
        <label class="campo" for="s-df">Fim <span class="obrigatorio">*</span><input id="s-df" name="dataFim" type="date" required value="${s.dataFim || ""}" min="${evento.dataInicio}" max="${evento.dataFim}"></label>
        <label class="campo" for="s-hf">Hora <span class="obrigatorio">*</span><input id="s-hf" name="horaFim" type="time" required value="${hora(s.horaFim)}"></label>
      </div>
      <div class="linha-campos linha-local">
        <label class="campo" for="s-vagas">Vagas <span class="obrigatorio">*</span><input id="s-vagas" name="vagas" type="number" min="1" required value="${s.vagas || ""}"></label>
        <label class="campo" for="s-espaco">Local <span class="obrigatorio">*</span><select id="s-espaco" name="espacoId" required></select><span class="campo-dica" id="s-espaco-dica">Preencha data e horário para ver os locais livres.</span></label>
      </div>
      <fieldset class="grupo-campos">
        <legend>Presença e certificado</legend>
        <div class="linha-campos">
          <label class="campo" for="s-carga">Carga horária (horas)<input id="s-carga" name="cargaHoraria" inputmode="decimal" placeholder="Ex.: 1,5" value="${s.cargaHoraria != null ? String(s.cargaHoraria).replace(".", ",") : ""}"><span class="campo-dica">Se vazio, usa a duração da sessão.</span></label>
          <label class="campo" for="s-codigos" data-so-online>Códigos para presença online<input id="s-codigos" name="codigosExigidos" type="number" min="1" max="10" value="${s.codigosExigidos || 1}"><span class="campo-dica">Quantos códigos a pessoa precisa digitar.</span></label>
        </div>
        <div class="linha-tolerancia">
          <label class="interruptor" for="s-tol"><input id="s-tol" name="toleranciaAtiva" type="checkbox" role="switch" ${s.toleranciaAtiva ? "checked" : ""}><span>Tolerância de atraso</span></label>
          <label class="campo campo-minutos" for="s-tolmin">Minutos<input id="s-tolmin" name="toleranciaMinutos" type="number" min="1" max="240" value="${s.toleranciaMinutos || 15}"></label>
        </div>
        <p class="campo-dica">Passado esse tempo depois do início, quem não chegou perde a vaga e não recebe certificado.</p>
      </fieldset>`,
    aoAbrir: (form) => {
      const sel = form.querySelector("#s-espaco");
      const dica = form.querySelector("#s-espaco-dica");
      const vagas = form.querySelector("#s-vagas");
      let lista = espacos;
      const preencher = (itens, aviso) => {
        const atual = sel.value || (s.espacoId ? String(s.espacoId) : "");
        lista = itens;
        sel.innerHTML = `<option value="">Escolha o local</option>` + itens.map((e) => `<option value="${e.id}">${esc(rotuloEspaco(e))}</option>`).join("");
        if (itens.some((e) => String(e.id) === atual)) sel.value = atual;
        dica.textContent = aviso;
        conferirCapacidade();
      };
      // Códigos só fazem sentido se o local aceita online (online ou híbrido).
      const ajustarOnline = () => {
        const e = lista.find((x) => String(x.id) === sel.value) || espacos.find((x) => String(x.id) === sel.value);
        const temOnline = !e || e.tipo !== "FISICO";
        form.querySelector("[data-so-online]").hidden = !temOnline;
      };
      const ajustarTolerancia = () => { form.querySelector("#s-tolmin").disabled = !form.querySelector("#s-tol").checked; };
      form.querySelector("#s-tol").addEventListener("change", ajustarTolerancia);
      ajustarTolerancia();
      const conferirCapacidade = () => {
        ajustarOnline();
        const e = lista.find((x) => String(x.id) === sel.value);
        const v = Number(vagas.value);
        const campo = sel.closest(".campo");
        campo.removeAttribute("aria-invalid");
        if (e && e.tipo !== "ONLINE" && v > e.capacidade) {
          dica.textContent = `${e.nome} tem ${e.capacidade} lugares. Reduza as vagas ou escolha um local maior.`;
          campo.setAttribute("aria-invalid", "true");
        }
      };
      async function buscarLivres() {
        const d = lerFormulario(form);
        if (!d.dataInicio || !d.horaInicio || !d.dataFim || !d.horaFim) { preencher(espacos, "Preencha data e horário para ver os locais livres."); return; }
        const q = new URLSearchParams({ dataInicio: d.dataInicio, horaInicio: d.horaInicio, dataFim: d.dataFim, horaFim: d.horaFim });
        if (d.vagas) q.append("capacidadeMinima", d.vagas);
        if (sessao) q.append("ignorarSessaoId", sessao.id);
        try {
          const livres = await apiOpcional(`/espacos/disponiveis?${q}`, null);
          if (livres === null) preencher(espacos, "O conflito de horário é conferido quando você salvar.");
          else if (!livres.length) preencher([], "Nenhum local livre nesse horário com essa capacidade. Mude o horário ou as vagas.");
          else preencher(livres, `${plural(livres.length, "local livre", "locais livres")} nesse horário.`);
        } catch (e) { preencher(espacos, e.message); }
      }
      preencher(espacos, dica.textContent);
      if (s.espacoId) sel.value = String(s.espacoId);
      let t;
      form.addEventListener("change", (e) => {
        if (["dataInicio", "horaInicio", "dataFim", "horaFim", "vagas"].includes(e.target.name)) { clearTimeout(t); t = setTimeout(buscarLivres, 150); }
        if (e.target.name === "dataInicio" && !form.querySelector("#s-df").value) form.querySelector("#s-df").value = e.target.value;
        if (e.target.name === "espacoId") conferirCapacidade();
      });
      if (sessao) buscarLivres();
    },
    aoConfirmar: async (d, form) => {
      const carga = d.cargaHoraria ? Number(String(d.cargaHoraria).replace(",", ".")) : null;
      if (carga !== null && (!(carga > 0) || carga > 100)) throw new Error("Carga horária: use um número de horas, como 2 ou 1,5.");
      const minutos = Number(d.toleranciaMinutos);
      if (d.toleranciaAtiva && !(minutos >= 1 && minutos <= 240)) throw new Error("Tolerância: de 1 a 240 minutos.");
      const corpo = {
        eventoId: evento.id, titulo: d.titulo, descricao: d.descricao, tipo: d.tipo,
        dataInicio: d.dataInicio, horaInicio: d.horaInicio, dataFim: d.dataFim, horaFim: d.horaFim,
        espacoId: Number(d.espacoId), vagas: Number(d.vagas), nomePalestrante: d.nomePalestrante, nomeMonitor: d.nomeMonitor,
        cargaHoraria: carga,
        toleranciaAtiva: !!d.toleranciaAtiva,
        toleranciaMinutos: d.toleranciaAtiva ? minutos : null,
      };
      if (!form.querySelector("[data-so-online]").hidden && d.codigosExigidos) corpo.codigosExigidos = Number(d.codigosExigidos);
      if (sessao) await api(`/sessoes/${sessao.id}`, { method: "PUT", corpo });
      else await api("/sessoes", { method: "POST", corpo });
      avisar(sessao ? "Sessão atualizada." : "Sessão criada. Ela já aparece no catálogo.");
      renderizarRota();
    },
  });
}

// ===========================================================================
// Formulário de evento (#evento-novo e #evento/ID/editar)
// ===========================================================================

async function renderFormEvento(pagina, params, ainda) {
  const id = params[0] && params[1] === "editar" ? params[0] : null;
  pagina.innerHTML = esqueletoTabela(3);
  const [evento, organizadores] = await Promise.all([id ? api(`/eventos/${id}`) : Promise.resolve(null), apiOpcional("/organizadores", [])]);
  if (!ainda()) return;
  const e = evento || {};
  const opOrg = organizadores.map((o) => `<option value="${o.id}" ${o.id === e.organizadorId ? "selected" : ""}>${esc(o.nome)}</option>`).join("");

  pagina.innerHTML = cabecalho({
    migalhas: id ? [["Eventos", "#eventos"], [e.titulo, `#evento/${id}`], ["Editar"]] : [["Eventos", "#eventos"], ["Novo evento"]],
    titulo: id ? "Editar evento" : "Novo evento",
    texto: id ? "" : "Primeiro os dados do evento. Depois de salvar, você adiciona as sessões, cada uma com horário, local e vagas.",
  }) + `
    <form class="form-evento" id="form-evento" novalidate>
      <div class="form-evento-campos">
        <section class="secao-form">
          <div class="secao-form-topo"><span class="passo">1</span><div><h2>Dados do evento</h2><p>O que aparece no catálogo.</p></div></div>
          <div class="secao-form-corpo">
            <label class="campo" for="e-titulo">Título <span class="obrigatorio">*</span><input id="e-titulo" name="titulo" required maxlength="200" value="${esc(e.titulo || "")}" placeholder="Ex.: Semana da FCI 2026"></label>
            ${organizadores.length ? `<label class="campo" for="e-org">Organizado por<select id="e-org" name="organizadorId"><option value="">Não informar</option>${opOrg}</select></label>` : ""}
            <label class="campo" for="e-desc">Descrição<textarea id="e-desc" name="descricao" rows="5" maxlength="2000" placeholder="Para quem é, o que vai acontecer, se dá certificado.">${esc(e.descricao || "")}</textarea><span class="campo-dica contador-texto" id="e-contador"></span></label>
            <div class="linha-campos">
              <label class="campo" for="e-ini">Início <span class="obrigatorio">*</span><input id="e-ini" name="dataInicio" type="date" required value="${e.dataInicio || ""}"></label>
              <label class="campo" for="e-fim">Fim <span class="obrigatorio">*</span><input id="e-fim" name="dataFim" type="date" required value="${e.dataFim || ""}"></label>
            </div>
          </div>
        </section>
        <section class="secao-form">
          <div class="secao-form-topo"><span class="passo">2</span><div><h2>Foto de capa</h2><p>Opcional. Sem foto, o catálogo mostra uma ilustração do local.</p></div></div>
          <div class="secao-form-corpo">${campoImagem("e-imagem")}</div>
        </section>
        <p class="modal-erro" id="erro-evento" role="alert" hidden></p>
        <div class="acoes acoes-form">
          <a class="btn btn-ghost" href="${id ? `#evento/${id}` : "#eventos"}">Cancelar</a>
          <button class="btn btn-primary" type="submit">${id ? "Salvar alterações" : "Criar evento"}</button>
        </div>
      </div>
      <aside class="form-evento-previa">
        <span class="rotulo">Como fica no catálogo</span>
        <div id="previa"></div>
      </aside>
    </form>`;

  const form = pagina.querySelector("#form-evento");
  const previa = pagina.querySelector("#previa");
  const contador = pagina.querySelector("#e-contador");
  let urlImagem = e.imagemUrl || null;
  const desenharPrevia = () => {
    const d = lerFormulario(form);
    const org = organizadores.find((o) => String(o.id) === d.organizadorId);
    contador.textContent = `${(d.descricao || "").length}/2000`;
    previa.innerHTML = `<article class="card">
      ${capa({ imagemUrl: urlImagem, nome: d.titulo || "evento" }, { tipo: false })}
      <div class="card-corpo">
        ${org ? `<span class="rotulo rotulo-marca">${esc(org.nome)}</span>` : ""}
        <h3>${esc(d.titulo || "Título do evento")}</h3>
        ${d.descricao ? `<p class="descricao">${esc(d.descricao)}</p>` : `<p class="descricao texto-ajuda">A descrição aparece aqui.</p>`}
        <ul class="fatos"><li>${ic("i-agenda")}<span class="dado">${d.dataInicio ? periodoEvento(d.dataInicio, d.dataFim || d.dataInicio) : "Datas"}</span></li></ul>
      </div></article>`;
  };
  const envio = ligarEnvioImagem(form.querySelector(".envio-imagem"), { pasta: "eventos", urlAtual: urlImagem, aoMudar: (u) => { urlImagem = u; desenharPrevia(); } });
  form.addEventListener("input", desenharPrevia);
  form.querySelector("#e-ini").addEventListener("change", (ev) => { const fim = form.querySelector("#e-fim"); if (!fim.value || fim.value < ev.target.value) fim.value = ev.target.value; desenharPrevia(); });
  desenharPrevia();

  form.addEventListener("submit", async (ev) => {
    ev.preventDefault();
    const erro = pagina.querySelector("#erro-evento");
    erro.hidden = true;
    if (!form.checkValidity()) { mostrarInvalidos(form); return; }
    const d = lerFormulario(form);
    const corpo = { titulo: d.titulo, descricao: d.descricao, dataInicio: d.dataInicio, dataFim: d.dataFim };
    // O back trata organizadorId ausente como "sem organizador": manda sempre.
    // Se a lista não carregou, mantém o organizador que o evento já tinha.
    corpo.organizadorId = organizadores.length ? (d.organizadorId ? Number(d.organizadorId) : null) : (e.organizadorId ?? null);
    if (envio.url()) corpo.imagemUrl = envio.url();
    if (envio.removida()) corpo.removerImagem = true;
    const botao = form.querySelector('[type="submit"]');
    botao.setAttribute("aria-busy", "true"); botao.disabled = true;
    try {
      const salvo = id ? await api(`/eventos/${id}`, { method: "PUT", corpo }) : await api("/eventos", { method: "POST", corpo });
      avisar(id ? "Evento atualizado." : "Evento criado. Agora adicione as sessões.");
      ir(`#evento/${salvo.id}`);
    } catch (ex) {
      erro.textContent = ex.message; erro.hidden = false;
    } finally {
      botao.removeAttribute("aria-busy"); botao.disabled = false;
    }
  });
}
registrarRota("evento-novo", { papeis: ORG, titulo: "Novo evento", menu: "eventos", render: renderFormEvento });
