// Auditório Inteligente · Gerenciar sessão (organizador): inscritos, presença, materiais, voluntários e certificados.
// Rota: #sessao/<eventoId>/<sessaoId>/<aba>

const ABAS_SESSAO = [
  ["inscritos", "Inscritos"],
  ["presenca", "Presença"],
  ["materiais", "Materiais"],
  ["voluntarios", "Voluntários"],
  ["certificados", "Certificados"],
];
const ICONE_MATERIAL = { FOTO: "i-imagem", PDF: "i-arquivo", PPTX: "i-arquivo", NOTA: "i-nota" };
const LIMITE_MATERIAL = 25 * 1024 * 1024;

/** Momento da sessão pelo relógio do navegador (quando o dashboard não trouxer). */
function momentoPelaHora(s) {
  const agora = new Date();
  const inicio = new Date(`${s.dataInicio}T${s.horaInicio}`);
  const fim = new Date(`${s.dataFim}T${s.horaFim}`);
  if (agora < inicio) return "FUTURA";
  if (agora > fim) return "ENCERRADA";
  return "EM_ANDAMENTO";
}

async function renderSessao(pagina, params, ainda) {
  const [eventoId, sessaoId] = params;
  const aba = ABAS_SESSAO.some(([id]) => id === params[2]) ? params[2] : "inscritos";
  pagina.innerHTML = esqueletoTabela(4);
  const [evento, sessoes, painel] = await Promise.all([api(`/eventos/${eventoId}`), api(`/sessoes?eventoId=${eventoId}`), api("/gestao/dashboard")]);
  if (!ainda()) return;
  const sessao = sessoes.find((s) => String(s.id) === String(sessaoId));
  if (!sessao) {
    pagina.innerHTML = cabecalho({ migalhas: [["Eventos", "#eventos"], [evento.titulo, `#evento/${eventoId}`]], titulo: "Sessão não encontrada" }) +
      `<div class="painel">${vazio("Essa sessão não existe mais", "Ela pode ter sido excluída.", `<a class="btn btn-secondary btn-sm" href="#evento/${eventoId}">Voltar ao evento</a>`)}</div>`;
    return;
  }
  const totaisEvento = painel.find((p) => String(p.eventoId) === String(eventoId));
  const t = (totaisEvento && totaisEvento.sessoes.find((x) => String(x.sessaoId) === String(sessaoId))) || {};
  const momento = t.momento || momentoPelaHora(sessao);
  const formato = formatoSessao(sessao);
  const base = `#sessao/${eventoId}/${sessaoId}`;

  const ind = (rotulo, valor, detalhe = "") => `<div class="indicador"><span>${rotulo}</span><strong>${valor ?? 0}</strong><small>${detalhe}</small></div>`;
  pagina.innerHTML = `
    <nav class="migalhas"><a href="#eventos">Eventos</a><a href="#evento/${eventoId}">${esc(evento.titulo)}</a><span>${esc(sessao.titulo)}</span></nav>
    <div class="cabecalho-pagina">
      <div>
        <div class="linha-badges">${badge(ROTULO.momento[momento], momento === "EM_ANDAMENTO" ? "info" : "neutral")}${badge(formato.texto, formato.tipo)}<span class="tag">${horas(sessao.cargaHorariaEfetiva ?? sessao.cargaHoraria)}</span></div>
        <h1>${esc(sessao.titulo)}</h1>
        <p><span class="dado">${quandoSessao(sessao)}</span> · ${esc(sessao.espacoNome || "")}${sessao.nomePalestrante ? ` · ${esc(sessao.nomePalestrante)}` : ""}</p>
      </div>
      <div class="acoes">
        <a class="btn btn-secondary" href="#porta/${sessaoId}">${ic("i-porta")}Abrir na porta</a>
        <button class="btn btn-secondary" type="button" id="editar-sessao">${ic("i-lapis")}Editar sessão</button>
      </div>
    </div>
    <div class="indicadores indicadores-compactos">
      ${sessao.aceitaPresencial ? ind("Presencial", `${t.confirmadas ?? 0}/${t.vagas ?? sessao.vagas}`, `${t.vagasRestantes ?? sessao.vagas} lugares livres`) : ""}
      ${ind("Presentes", t.comPresenca, sessao.aceitaOnline ? `${t.online ?? 0} inscritos online` : `${t.extras ?? 0} extras na porta`)}
      ${sessao.aceitaPresencial ? ind("Não compareceram", t.ausentes, sessao.toleranciaAtiva ? `tolerância de ${sessao.toleranciaMinutos} min` : "sem tolerância") : ""}
      ${sessao.aceitaPresencial ? ind("Fila de espera", t.emEspera, "") : ""}
    </div>
    <div class="abas" role="tablist">${ABAS_SESSAO.map(([id, nome]) => `<a class="aba" role="tab" href="${base}/${id}" aria-selected="${id === aba}">${nome}</a>`).join("")}</div>
    <div id="aba-sessao"></div>`;
  pagina.querySelector("#editar-sessao").addEventListener("click", () => formSessao(evento, sessao));

  const alvo = pagina.querySelector("#aba-sessao");
  const ctx = { evento, sessao, momento, ainda, alvo };
  if (aba === "inscritos") await abaInscritosSessao(ctx);
  else if (aba === "presenca") abaPresenca(ctx);
  else if (aba === "materiais") await abaMateriais(ctx);
  else if (aba === "voluntarios") await abaVoluntarios(ctx);
  else await abaCertificados(ctx);
}
registrarRota("sessao", { papeis: ["ORGANIZADOR"], titulo: "Sessão", menu: "eventos", render: renderSessao });

// ---------------------------------------------------------------------------
// Inscritos
// ---------------------------------------------------------------------------

async function abaInscritosSessao({ sessao, ainda, alvo }) {
  const filtro = { status: "", texto: "" };
  alvo.innerHTML = `
    <div class="ferramentas">
      <label class="busca">${ic("i-busca")}<input id="busca-insc" type="search" placeholder="Nome, e-mail ou RA" aria-label="Buscar inscrito"></label>
      <select class="seletor" id="status-insc" aria-label="Situação">
        <option value="">Todas as situações</option><option value="CONFIRMADA">Confirmadas</option><option value="EM_ESPERA">Na fila</option>
        <option value="AUSENTE">Não compareceu</option><option value="CANCELADA">Canceladas</option>
      </select>
    </div>
    <div id="tabela-insc">${esqueletoTabela(4)}</div>`;
  const tabela = alvo.querySelector("#tabela-insc");
  let lista = [];
  function desenhar() {
    const termo = filtro.texto.toLowerCase();
    const digitos = raDigitos(filtro.texto);
    const visiveis = lista.filter((i) => !termo || `${i.nome} ${i.email}`.toLowerCase().includes(termo) || (digitos && (i.ra || "").includes(digitos)));
    tabela.innerHTML = visiveis.length ? `<div class="painel"><div class="tabela-rolagem"><table class="data-table">
      <thead><tr><th>Participante</th><th>RA</th><th>Modo</th><th>Situação</th><th>Entrada</th><th>Saída</th><th>Presente</th><th></th></tr></thead>
      <tbody>${visiveis.map((i) => `<tr>
        <td><div class="pessoa"><span class="avatar avatar-sm">${esc(iniciais(i.nome))}</span><div><b>${esc(i.nome)}</b><small>${esc(i.email || "")}${i.temConta ? "" : " · sem conta"}</small></div></div></td>
        <td class="dado">${i.ra ? esc(raFormatado(i.ra)) : "–"} ${i.ead ? badge("EaD", "info") : ""}</td>
        <td>${esc(ROTULO.modo[i.modo] || "–")}</td>
        <td>${badgeInscricao(i.status, i.extra, i.posicaoFila)}</td>
        <td class="dado">${i.entradaEm ? horaDe(i.entradaEm) : "–"}${i.presencaMetodo ? `<small class="bloco">${esc(ROTULO.metodo[i.presencaMetodo] || "")}</small>` : ""}</td>
        <td class="dado">${i.saidaEm ? horaDe(i.saidaEm) : "–"}</td>
        <td>${i.presente ? `<span class="presente-sim">${ic("i-check")}Sim</span>` : i.modo === "ONLINE" && i.codigosInformados ? `<span class="texto-ajuda">${i.codigosInformados} código(s)</span>` : `<span class="texto-ajuda">Não</span>`}</td>
        <td class="actions">${["CONFIRMADA", "EM_ESPERA"].includes(i.status) ? `<button class="btn btn-ghost btn-sm" type="button" data-cancelar-inscricao="${i.inscricaoId}" data-nome="${esc(i.nome)}">Cancelar</button>` : ""}</td>
      </tr>`).join("")}</tbody></table></div>
      <div class="paginacao"><span>${plural(visiveis.length, "inscrição", "inscrições")}${visiveis.length !== lista.length ? ` de ${lista.length}` : ""}</span></div></div>`
      : `<div class="painel">${vazio(lista.length ? "Ninguém com essa busca" : "Nenhuma inscrição", lista.length ? "" : "Quando alguém se inscrever pelo catálogo ou na porta, aparece aqui.")}</div>`;
  }
  async function carregar() {
    tabela.innerHTML = esqueletoTabela(4);
    lista = await api(`/gestao/sessoes/${sessao.id}/inscricoes${filtro.status ? `?status=${filtro.status}` : ""}`);
    if (ainda()) desenhar();
  }
  alvo.querySelector("#busca-insc").addEventListener("input", (e) => { filtro.texto = e.target.value.trim(); desenhar(); });
  alvo.querySelector("#status-insc").addEventListener("change", (e) => { filtro.status = e.target.value; carregar().catch(avisarErro); });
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

// ---------------------------------------------------------------------------
// Presença: tolerância, liberar vagas e códigos online
// ---------------------------------------------------------------------------

function abaPresenca({ sessao, momento, ainda, alvo }) {
  const inicio = new Date(`${sessao.dataInicio}T${sessao.horaInicio}`);
  const fimTolerancia = (min) => new Date(inicio.getTime() + min * 60000).toLocaleTimeString("pt-BR", { hour: "2-digit", minute: "2-digit" });
  const podeLiberar = momento === "EM_ANDAMENTO" && sessao.aceitaPresencial;
  alvo.innerHTML = `
    ${sessao.aceitaPresencial ? `<div class="colunas colunas-iguais">
      <form class="secao-form" id="form-tolerancia" novalidate>
        <div class="secao-form-topo"><div><h2>Tolerância de atraso</h2><p>Passado esse tempo depois do início, quem estava confirmado no presencial e não chegou perde a vaga e não recebe certificado. A vaga vai para a porta.</p></div></div>
        <div class="secao-form-corpo">
          <div class="linha-tolerancia">
            <label class="interruptor" for="tol-ativa"><input id="tol-ativa" name="ativa" type="checkbox" role="switch" ${sessao.toleranciaAtiva ? "checked" : ""}><span>Ligada</span></label>
            <label class="campo campo-minutos" for="tol-min">Minutos<input id="tol-min" name="minutos" type="number" min="1" max="240" value="${sessao.toleranciaMinutos || 15}"></label>
          </div>
          <p class="texto-ajuda" id="tol-fim"></p>
          <div class="acoes acoes-form"><button class="btn btn-primary" type="submit">Salvar tolerância</button></div>
        </div>
      </form>
      <section class="secao-form">
        <div class="secao-form-topo"><div><h2>Liberar vagas agora</h2><p>Não precisa esperar a tolerância: libera de uma vez as vagas de quem ainda não chegou.</p></div></div>
        <div class="secao-form-corpo">
          ${sessao.vagasLiberadasEm ? `<p class="presenca presenca-ok">${ic("i-check")}Vagas liberadas às <span class="dado">${horaDe(sessao.vagasLiberadasEm)}</span>.</p>` : ""}
          <button class="btn btn-perigo" type="button" id="liberar-vagas" ${podeLiberar ? "" : "disabled"}>Liberar vagas de quem não chegou</button>
          <p class="texto-ajuda">${podeLiberar ? "Use depois que a sessão começou." : momento === "FUTURA" ? "Disponível depois que a sessão começar." : "A sessão já terminou."}</p>
        </div>
      </section>
    </div>` : `<div class="painel painel-corpo"><p class="texto-ajuda">Sessão só online: não tem vagas nem tolerância. A presença vale pelos códigos da transmissão.</p></div>`}
    <div id="codigos-sessao"></div>`;

  const form = alvo.querySelector("#form-tolerancia");
  if (form) {
    const fim = alvo.querySelector("#tol-fim");
    const ajustar = () => {
      const ativa = form.querySelector("#tol-ativa").checked;
      const min = Number(form.querySelector("#tol-min").value);
      form.querySelector("#tol-min").disabled = !ativa;
      fim.innerHTML = ativa && min > 0 ? `Termina às <b class="dado">${fimTolerancia(min)}</b> (início às ${hora(sessao.horaInicio)}).` : "Desligada: ninguém perde a vaga por atraso.";
    };
    form.addEventListener("input", ajustar);
    ajustar();
    form.addEventListener("submit", async (e) => {
      e.preventDefault();
      const ativa = form.querySelector("#tol-ativa").checked;
      const minutos = Number(form.querySelector("#tol-min").value);
      if (ativa && !(minutos >= 1 && minutos <= 240)) { avisar("Tolerância: de 1 a 240 minutos.", "error"); return; }
      const b = form.querySelector('[type="submit"]');
      b.disabled = true; b.setAttribute("aria-busy", "true");
      try {
        Object.assign(sessao, await api(`/gestao/sessoes/${sessao.id}/tolerancia`, { method: "PUT", corpo: ativa ? { ativa, minutos } : { ativa: false } }));
        avisar(ativa ? `Tolerância de ${minutos} min salva.` : "Tolerância desligada.");
      } catch (ex) { avisarErro(ex); }
      finally { b.disabled = false; b.removeAttribute("aria-busy"); }
    });
    alvo.querySelector("#liberar-vagas").addEventListener("click", async () => {
      const ok = await confirmar({
        titulo: "Liberar as vagas de quem não chegou?",
        texto: "Quem estava confirmado no presencial e ainda não passou pela porta vira <b>Não compareceu</b>: perde a vaga, não recebe certificado e é avisado por e-mail. As vagas ficam para quem está na porta.",
        confirmar: "Liberar vagas",
        perigo: true,
      });
      if (!ok) return;
      try { const r = await api(`/gestao/sessoes/${sessao.id}/liberar-vagas`, { method: "POST" }); avisar(r.mensagem || `${r.vagasLiberadas} vaga(s) liberada(s).`); renderizarRota(); }
      catch (ex) { avisarErro(ex); }
    });
  }
  if (sessao.aceitaOnline) painelCodigos(alvo.querySelector("#codigos-sessao"), sessao.id, ainda);
}

// ---------------------------------------------------------------------------
// Materiais
// ---------------------------------------------------------------------------

async function abaMateriais({ sessao, ainda, alvo }) {
  alvo.innerHTML = `
    <form class="secao-form" id="form-material" novalidate>
      <div class="secao-form-topo"><div><h2>Enviar material</h2><p>Fotos, PDF ou apresentação (PPTX) de até 25 MB. Só a organização vê.</p></div>
        <button class="btn btn-secondary btn-sm" type="button" id="nova-nota" style="margin-left:auto">${ic("i-nota")}Nova nota</button></div>
      <div class="secao-form-corpo">
        <label class="envio-imagem" for="mat-arquivo">${ic("i-arquivo", 24)}<span data-rotulo-mat>Escolher arquivo ou arrastar aqui</span><span class="texto-ajuda">JPG, PNG, WebP, PDF ou PPTX · até 25 MB</span>
          <input id="mat-arquivo" type="file" accept=".jpg,.jpeg,.png,.webp,.pdf,.pptx,image/jpeg,image/png,image/webp,application/pdf,application/vnd.openxmlformats-officedocument.presentationml.presentation"></label>
        <div class="linha-campos">
          <label class="campo" for="mat-titulo">Título<input id="mat-titulo" name="titulo" maxlength="200" placeholder="Ex.: Slides da abertura"></label>
          <label class="campo" for="mat-notas">Anotações<input id="mat-notas" name="anotacoes" maxlength="2000" placeholder="Ex.: link da gravação"></label>
        </div>
        <div class="progresso" hidden><div class="barra"><i style="width:0%"></i></div><span class="texto-ajuda dado">0%</span></div>
        <div class="acoes acoes-form"><button class="btn btn-primary" type="submit" disabled>Enviar arquivo</button></div>
      </div>
    </form>
    <div id="lista-materiais">${esqueletoTabela(3)}</div>`;
  const form = alvo.querySelector("#form-material");
  const entrada = form.querySelector("#mat-arquivo");
  const zona = form.querySelector(".envio-imagem");
  const rotulo = form.querySelector("[data-rotulo-mat]");
  const botao = form.querySelector('[type="submit"]');
  const progresso = form.querySelector(".progresso");
  const listaEl = alvo.querySelector("#lista-materiais");
  let arquivo = null;

  function escolher(f) {
    if (!f) return;
    if (f.size > LIMITE_MATERIAL) { avisar("Arquivo acima de 25 MB.", "error"); return; }
    arquivo = f;
    rotulo.textContent = `${f.name} · ${tamanhoArquivo(f.size)}`;
    if (!form.querySelector("#mat-titulo").value) form.querySelector("#mat-titulo").value = f.name.replace(/\.[^.]+$/, "");
    botao.disabled = false;
  }
  entrada.addEventListener("change", () => escolher(entrada.files[0]));
  zona.addEventListener("dragover", (e) => { e.preventDefault(); zona.classList.add("arrastando"); });
  zona.addEventListener("dragleave", () => zona.classList.remove("arrastando"));
  zona.addEventListener("drop", (e) => { e.preventDefault(); zona.classList.remove("arrastando"); escolher(e.dataTransfer.files[0]); });

  form.addEventListener("submit", async (e) => {
    e.preventDefault();
    if (!arquivo) return;
    const d = lerFormulario(form);
    const corpo = new FormData();
    corpo.append("arquivo", arquivo);
    if (d.titulo) corpo.append("titulo", d.titulo);
    if (d.anotacoes) corpo.append("anotacoes", d.anotacoes);
    botao.disabled = true; botao.setAttribute("aria-busy", "true");
    progresso.hidden = false;
    const barra = progresso.querySelector("i"), pct = progresso.querySelector("span");
    try {
      await enviarComProgresso(`/gestao/sessoes/${sessao.id}/materiais`, corpo, (p) => { barra.style.width = `${Math.round(p * 100)}%`; pct.textContent = `${Math.round(p * 100)}%`; });
      avisar("Material enviado.");
      form.reset(); arquivo = null; rotulo.textContent = "Escolher arquivo ou arrastar aqui";
      await carregar();
    } catch (ex) { avisarErro(ex); }
    finally { botao.removeAttribute("aria-busy"); botao.disabled = !arquivo; progresso.hidden = true; barra.style.width = "0%"; }
  });

  function formNota(material) {
    abrirDialogo({
      titulo: material ? "Editar material" : "Nova nota",
      texto: material ? "" : "Só texto: link da gravação, referências, observações.",
      corpo: `<label class="campo" for="nt-titulo">Título <span class="obrigatorio">*</span><input id="nt-titulo" name="titulo" required maxlength="200" value="${esc(material ? material.titulo : "")}"></label>
        <label class="campo" for="nt-anot">Anotações<textarea id="nt-anot" name="anotacoes" rows="5" maxlength="2000" placeholder="Ex.: Gravação: https://youtu.be/...">${esc(material ? material.anotacoes || "" : "")}</textarea></label>`,
      confirmar: "Salvar",
      aoConfirmar: async (d) => {
        if (material) await api(`/gestao/materiais/${material.id}`, { method: "PUT", corpo: { titulo: d.titulo, anotacoes: d.anotacoes } });
        else {
          const corpo = new FormData();
          corpo.append("titulo", d.titulo);
          if (d.anotacoes) corpo.append("anotacoes", d.anotacoes);
          await api(`/gestao/sessoes/${sessao.id}/materiais`, { method: "POST", corpo });
        }
        avisar(material ? "Material atualizado." : "Nota salva.");
        await carregar();
      },
    });
  }
  form.querySelector("#nova-nota").addEventListener("click", () => formNota(null));

  let materiais = [];
  async function carregar() {
    materiais = await api(`/gestao/sessoes/${sessao.id}/materiais`);
    if (!ainda()) return;
    listaEl.innerHTML = materiais.length ? `<div class="painel lista-materiais">${materiais.map((m) => `
      <article class="item-material">
        <span class="icone-material">${ic(ICONE_MATERIAL[m.tipo] || "i-arquivo", 22)}</span>
        <div class="item-material-texto">
          <b>${esc(m.titulo || m.nomeOriginal || "Sem título")}</b>
          <small>${esc(ROTULO.tipoMaterial[m.tipo] || m.tipo)}${m.temArquivo ? ` · ${esc(m.nomeOriginal || "")} · ${tamanhoArquivo(m.tamanhoBytes)}` : ""} · ${esc(m.enviadoPor || "")} · ${dataHora(m.enviadoEm)}</small>
          ${m.anotacoes ? `<p class="anotacoes">${esc(m.anotacoes)}</p>` : ""}
        </div>
        <div class="acoes-icone">
          ${m.temArquivo ? `<button class="btn btn-secondary btn-sm" type="button" data-baixar="${m.id}">${ic("i-baixar")}Baixar</button>` : ""}
          <button class="btn-icon" type="button" data-editar="${m.id}" aria-label="Editar ${esc(m.titulo || "")}">${ic("i-lapis")}</button>
          <button class="btn-icon danger" type="button" data-excluir="${m.id}" aria-label="Excluir ${esc(m.titulo || "")}">${ic("i-lixo")}</button>
        </div>
      </article>`).join("")}</div>`
      : `<div class="painel">${vazio("Nenhum material", "Envie fotos, slides ou uma nota com o link da gravação.")}</div>`;
  }
  listaEl.addEventListener("click", async (e) => {
    const baixar = e.target.closest("[data-baixar]");
    const editar = e.target.closest("[data-editar]");
    const excluir = e.target.closest("[data-excluir]");
    if (baixar) {
      // Abre a aba antes do await para o navegador não bloquear como pop-up.
      const aba = window.open("", "_blank");
      try {
        const r = await api(`/gestao/materiais/${baixar.dataset.baixar}/download`);
        if (aba) aba.location = r.url; else location.href = r.url;
      } catch (ex) { if (aba) aba.close(); avisarErro(ex); }
    } else if (editar) {
      formNota(materiais.find((m) => String(m.id) === editar.dataset.editar));
    } else if (excluir) {
      const m = materiais.find((x) => String(x.id) === excluir.dataset.excluir);
      if (!(await confirmar({ titulo: `Excluir "${m.titulo || m.nomeOriginal}"?`, texto: "O arquivo é apagado e não dá para recuperar.", confirmar: "Excluir", perigo: true }))) return;
      try { await api(`/gestao/materiais/${m.id}`, { method: "DELETE" }); avisar("Material excluído."); await carregar(); }
      catch (ex) { avisarErro(ex); }
    }
  });
  await carregar();
}

// ---------------------------------------------------------------------------
// Voluntários
// ---------------------------------------------------------------------------

async function abaVoluntarios({ sessao, ainda, alvo }) {
  alvo.innerHTML = `
    <div class="ferramentas ferramentas-fim"><button class="btn btn-primary" type="button" id="add-voluntario">${ic("i-mais")}Adicionar voluntário</button></div>
    <div id="lista-vol">${esqueletoTabela(3)}</div>
    <p class="texto-ajuda">Voluntários recebem certificado de voluntariado. Palestrantes não recebem certificado.</p>`;
  const listaEl = alvo.querySelector("#lista-vol");
  let voluntarios = [];
  async function carregar() {
    voluntarios = await api(`/gestao/sessoes/${sessao.id}/voluntarios`);
    if (!ainda()) return;
    listaEl.innerHTML = voluntarios.length ? `<div class="painel"><div class="tabela-rolagem"><table class="data-table">
      <thead><tr><th>Pessoa</th><th>RA</th><th>Função</th><th>Certificado</th><th></th></tr></thead>
      <tbody>${voluntarios.map((v) => `<tr>
        <td><div class="pessoa"><span class="avatar avatar-sm">${esc(iniciais(v.nome))}</span><div><b>${esc(v.nome)}</b><small>${esc(v.email || "")}</small></div></div></td>
        <td class="dado">${v.ra ? esc(raFormatado(v.ra)) : "–"}</td>
        <td>${esc(v.funcao || "–")}</td>
        <td>${v.certificadoEmitido ? badge("Emitido", "success") : badge("Ainda não", "neutral")}</td>
        <td class="actions">${v.certificadoEmitido ? "" : `<button class="btn btn-ghost btn-sm" type="button" data-remover="${v.usuarioId}" data-nome="${esc(v.nome)}">Remover</button>`}</td>
      </tr>`).join("")}</tbody></table></div></div>`
      : `<div class="painel">${vazio("Nenhum voluntário", "Marque quem ajudou na sessão: monitores de porta, apoio técnico, recepção.")}</div>`;
  }
  listaEl.addEventListener("click", async (e) => {
    const b = e.target.closest("[data-remover]");
    if (!b) return;
    if (!(await confirmar({ titulo: `Remover ${b.dataset.nome}?`, texto: "A pessoa deixa de receber o certificado de voluntariado desta sessão.", confirmar: "Remover", perigo: true }))) return;
    try { await api(`/gestao/sessoes/${sessao.id}/voluntarios/${b.dataset.remover}`, { method: "DELETE" }); avisar("Voluntário removido."); await carregar(); }
    catch (ex) { avisarErro(ex); }
  });
  alvo.querySelector("#add-voluntario").addEventListener("click", async () => {
    let usuarios;
    try { usuarios = await api("/usuarios"); } catch (ex) { avisarErro(ex); return; }
    const ja = new Set(voluntarios.map((v) => v.usuarioId));
    const linha = (u) => `<label class="opcao-pessoa" for="vol-${u.id}"><input type="radio" name="usuarioId" id="vol-${u.id}" value="${u.id}" required><span><b>${esc(u.nome)}</b><small>${esc(u.email)}${u.ra ? ` · RA ${esc(raFormatado(u.ra))}` : ""}</small></span></label>`;
    abrirDialogo({
      titulo: "Adicionar voluntário",
      confirmar: "Adicionar",
      corpo: `
        <label class="busca busca-larga">${ic("i-busca")}<input id="vol-busca" type="search" placeholder="Buscar por nome, e-mail ou RA" aria-label="Buscar pessoa"></label>
        <div class="lista-pessoas" id="vol-lista" role="radiogroup" aria-label="Pessoa"></div>
        <label class="campo" for="vol-funcao">Função <span class="obrigatorio">*</span><input id="vol-funcao" name="funcao" required maxlength="100" placeholder="Ex.: Monitor de porta"></label>`,
      aoAbrir: (form) => {
        const listaP = form.querySelector("#vol-lista");
        const filtrar = () => {
          const t = form.querySelector("#vol-busca").value.trim().toLowerCase();
          const d = raDigitos(t);
          const itens = usuarios.filter((u) => !ja.has(u.id)).filter((u) => !t || `${u.nome} ${u.email}`.toLowerCase().includes(t) || (d && (u.ra || "").includes(d))).slice(0, 30);
          listaP.innerHTML = itens.length ? itens.map(linha).join("") : `<p class="texto-ajuda">Ninguém encontrado.</p>`;
        };
        form.querySelector("#vol-busca").addEventListener("input", filtrar);
        filtrar();
      },
      aoConfirmar: async (d, form) => {
        const marcado = form.querySelector('input[name="usuarioId"]:checked');
        if (!marcado) throw new Error("Escolha a pessoa na lista.");
        await api(`/gestao/sessoes/${sessao.id}/voluntarios`, { method: "POST", corpo: { usuarioId: Number(marcado.value), funcao: d.funcao } });
        avisar("Voluntário adicionado.");
        await carregar();
      },
    });
  });
  await carregar();
}

// ---------------------------------------------------------------------------
// Certificados
// ---------------------------------------------------------------------------

async function abaCertificados({ sessao, momento, ainda, alvo }) {
  const encerrada = momento === "ENCERRADA";
  alvo.innerHTML = `
    <section class="secao-form">
      <div class="secao-form-topo"><div><h2>Emitir certificados</h2><p>Recebem certificado quem teve presença registrada (presencial pela porta, online pelos códigos) e os voluntários. Pode emitir de novo: só sai o que falta.</p></div></div>
      <div class="secao-form-corpo">
        <div><button class="btn btn-primary" type="button" id="emitir" ${encerrada ? "" : "disabled"}>${ic("i-certificado")}Emitir certificados</button></div>
        <p class="texto-ajuda">${encerrada ? "As pessoas recebem um aviso por e-mail." : "Disponível depois que a sessão terminar."}</p>
        <div id="resumo-emissao"></div>
      </div>
    </section>
    <div id="lista-certs">${esqueletoTabela(3)}</div>`;
  const listaEl = alvo.querySelector("#lista-certs");
  async function carregar() {
    const certs = await api(`/gestao/sessoes/${sessao.id}/certificados`);
    if (!ainda()) return;
    listaEl.innerHTML = certs.length ? `<div class="painel"><div class="tabela-rolagem"><table class="data-table">
      <thead><tr><th>Pessoa</th><th>RA</th><th>Tipo</th><th>Código</th><th>Emitido</th><th></th></tr></thead>
      <tbody>${certs.map((c) => `<tr>
        <td><b>${esc(c.nome)}</b>${c.funcao ? `<small class="bloco">${esc(c.funcao)}</small>` : ""}</td>
        <td class="dado">${c.ra ? esc(raFormatado(c.ra)) : "–"}</td>
        <td>${esc(ROTULO.tipoCertificado[c.tipo] || c.tipo)}${c.modo ? `<small class="bloco">${esc(ROTULO.modo[c.modo] || "")}</small>` : ""}</td>
        <td class="dado">${esc(c.codigo)}</td>
        <td class="dado">${dataHora(c.emitidoEm)}</td>
        <td class="actions"><a class="btn btn-ghost btn-sm" href="${esc(c.pdfUrl)}" target="_blank" rel="noopener">${ic("i-baixar")}PDF</a></td>
      </tr>`).join("")}</tbody></table></div><div class="paginacao"><span>${plural(certs.length, "certificado emitido", "certificados emitidos")}</span></div></div>`
      : `<div class="painel">${vazio("Nenhum certificado emitido", encerrada ? "Clique em Emitir certificados." : "Depois que a sessão terminar, emita por aqui.")}</div>`;
  }
  alvo.querySelector("#emitir").addEventListener("click", async (e) => {
    const b = e.currentTarget;
    b.disabled = true; b.setAttribute("aria-busy", "true");
    try {
      const r = await api(`/gestao/sessoes/${sessao.id}/certificados`, { method: "POST" });
      alvo.querySelector("#resumo-emissao").innerHTML = `
        <div class="indicadores indicadores-compactos">
          <div class="indicador"><span>Participação</span><strong>${r.participantesEmitidos}</strong><small>emitidos agora</small></div>
          <div class="indicador"><span>Voluntariado</span><strong>${r.voluntariosEmitidos}</strong><small>emitidos agora</small></div>
          <div class="indicador"><span>Já tinham</span><strong>${r.jaEmitidos}</strong><small>não foram repetidos</small></div>
          <div class="indicador"><span>Sem presença</span><strong>${r.semPresenca}</strong><small>não recebem</small></div>
        </div>
        <p class="presenca presenca-ok">${ic("i-check")}${esc(r.mensagem || "Certificados emitidos.")}</p>`;
      await carregar();
    } catch (ex) { avisarErro(ex); }
    finally { b.disabled = false; b.removeAttribute("aria-busy"); }
  });
  await carregar();
}
