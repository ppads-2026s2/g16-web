// Auditório Inteligente · locais (campus, prédios, espaços), usuários e porta do evento.

// ===========================================================================
// Locais
// ===========================================================================

const filtroEspacos = { texto: "", tipo: "" };

async function renderLocais(pagina, params, ainda) {
  const aba = ["predios", "campus"].includes(params[0]) ? params[0] : "espacos";
  const botaoNovo = { espacos: "Novo espaço", predios: "Novo prédio", campus: "Novo campus" }[aba];
  pagina.innerHTML = cabecalho({
    titulo: "Locais",
    texto: "Onde as sessões acontecem. Espaço inativo não aparece na hora de marcar uma sessão.",
    acoes: `<button class="btn btn-primary" type="button" id="novo-local">${ic("i-mais")}${botaoNovo}</button>`,
  }) + `
    <div class="abas" role="tablist">
      <a class="aba" role="tab" href="#locais" aria-selected="${aba === "espacos"}">Espaços</a>
      <a class="aba" role="tab" href="#locais/predios" aria-selected="${aba === "predios"}">Prédios</a>
      <a class="aba" role="tab" href="#locais/campus" aria-selected="${aba === "campus"}">Campus</a>
    </div>
    <div id="locais">${aba === "espacos" ? esqueletoCards(3) : esqueletoTabela(3)}</div>`;

  const [campi, predios, espacos] = await Promise.all([api("/campi"), api("/predios"), aba === "espacos" ? api("/espacos") : Promise.resolve([])]);
  if (!ainda()) return;
  const alvo = pagina.querySelector("#locais");
  const recarregar = () => { cacheEspacos = null; renderizarRota(); };

  if (aba === "espacos") desenharEspacos(alvo, espacos, predios, recarregar);
  else if (aba === "predios") desenharPredios(alvo, predios, campi, recarregar);
  else desenharCampus(alvo, campi, recarregar);

  pagina.querySelector("#novo-local").addEventListener("click", () => {
    if (aba === "espacos") formEspaco(null, predios, recarregar);
    else if (aba === "predios") formPredio(null, campi, recarregar);
    else formCampus(null, recarregar);
  });
}

function desenharEspacos(alvo, espacos, predios, recarregar) {
  const campusDoPredio = new Map(predios.map((p) => [p.id, p.campusNome]));
  function desenhar() {
    const t = filtroEspacos.texto.toLowerCase();
    const lista = espacos
      .filter((e) => !filtroEspacos.tipo || e.tipo === filtroEspacos.tipo)
      .filter((e) => !t || `${e.nome} ${e.predioNome || ""}`.toLowerCase().includes(t))
      .sort((a, b) => (a.status === "INATIVO") - (b.status === "INATIVO") || a.nome.localeCompare(b.nome));
    alvo.querySelector("#lista-espacos").innerHTML = lista.length ? `<div class="grade-cards">${lista.map((e) => {
      const inativo = e.status === "INATIVO";
      const selo = inativo ? `<span class="badge badge-neutral badge-sobre-imagem">Inativo</span>` : e.statusExibicao === "OCUPADO" ? `<span class="badge badge-info badge-sobre-imagem">Em uso agora</span>` : "";
      const onde = e.tipo === "ONLINE" ? esc(e.plataformaOnline || "Online") : [e.predioNome, campusDoPredio.get(e.predioId)].filter(Boolean).map(esc).join(" · ");
      return `<article class="card${inativo ? " card-apagado" : ""}">
        ${capa({ imagemUrl: e.imagemUrl, tipo: e.tipo, nome: e.nome }, { status: selo })}
        <div class="card-corpo">
          <span class="rotulo">${esc(ROTULO.formato[e.tipo])}</span>
          <h3>${esc(e.nome)}</h3>
          <ul class="fatos">
            <li>${ic("i-cadeira")}<span>${e.tipo === "ONLINE" ? "Sem limite de lugares" : `<b class="dado">${e.capacidade}</b> lugares`}</span></li>
            <li>${ic("i-local")}<span>${onde || "–"}</span></li>
          </ul>
          ${e.recursos && e.recursos.length ? `<div class="tags">${e.recursos.map((r) => `<span class="tag">${esc(r)}</span>`).join("")}</div>` : ""}
          ${e.observacao ? `<p class="texto-ajuda">${esc(e.observacao)}</p>` : ""}
        </div>
        <div class="card-rodape">
          <button class="btn btn-link btn-sm" type="button" data-editar="${e.id}">${ic("i-lapis")}Editar</button>
          <button class="btn-icon danger" type="button" data-excluir="${e.id}" aria-label="Excluir ${esc(e.nome)}">${ic("i-lixo")}</button>
        </div>
      </article>`;
    }).join("")}</div>` : `<div class="painel">${espacos.length ? vazio("Nenhum espaço com esse filtro") : vazio("Nenhum espaço cadastrado", "Cadastre auditórios, salas e salas online para marcar sessões.")}</div>`;
  }
  const tipos = [["", "Todos"], ["FISICO", "Presenciais"], ["HIBRIDO", "Híbridos"], ["ONLINE", "Online"]];
  alvo.innerHTML = `
    <div class="ferramentas">
      <label class="busca">${ic("i-busca")}<input id="busca-espacos" type="search" placeholder="Buscar espaço ou prédio" value="${esc(filtroEspacos.texto)}" aria-label="Buscar espaço"></label>
      <div class="chips" role="group" aria-label="Tipo">${tipos.map(([k, v]) => `<button class="chip" type="button" data-tipo="${k}" aria-pressed="${filtroEspacos.tipo === k}">${v}</button>`).join("")}</div>
    </div>
    <div id="lista-espacos"></div>`;
  alvo.querySelector("#busca-espacos").addEventListener("input", (e) => { filtroEspacos.texto = e.target.value.trim(); desenhar(); });
  alvo.addEventListener("click", async (e) => {
    const chip = e.target.closest("[data-tipo]");
    if (chip) { filtroEspacos.tipo = chip.dataset.tipo; alvo.querySelectorAll("[data-tipo]").forEach((c) => c.setAttribute("aria-pressed", String(c === chip))); desenhar(); return; }
    const ed = e.target.closest("[data-editar]");
    if (ed) { formEspaco(espacos.find((x) => String(x.id) === ed.dataset.editar), predios, recarregar); return; }
    const ex = e.target.closest("[data-excluir]");
    if (ex) {
      const esp = espacos.find((x) => String(x.id) === ex.dataset.excluir);
      const ok = await confirmar({ titulo: `Excluir "${esp.nome}"?`, texto: "Se o espaço já tem sessões, a exclusão é recusada. Nesse caso, marque como inativo.", confirmar: "Excluir", perigo: true });
      if (!ok) return;
      try { await api(`/espacos/${esp.id}`, { method: "DELETE" }); avisar("Espaço excluído."); recarregar(); } catch (er) { avisarErro(er); }
    }
  });
  desenhar();
}

function formEspaco(espaco, predios, depois) {
  const e = espaco || { tipo: "FISICO", status: "ATIVO", recursos: [] };
  const opPredios = predios.filter((p) => p.ativo || p.id === e.predioId).map((p) => `<option value="${p.id}" ${p.id === e.predioId ? "selected" : ""}>${esc(p.nome)} · ${esc(p.campusNome)}</option>`).join("");
  let envio;
  abrirDialogo({
    titulo: espaco ? "Editar espaço" : "Novo espaço",
    largo: true,
    confirmar: espaco ? "Salvar" : "Cadastrar espaço",
    corpo: `
      <div class="linha-campos">
        <label class="campo campo-largo" for="es-nome">Nome <span class="obrigatorio">*</span><input id="es-nome" name="nome" required maxlength="150" value="${esc(e.nome || "")}" placeholder="Ex.: Auditório Ruy Barbosa"></label>
        <label class="campo" for="es-tipo">Formato<select id="es-tipo" name="tipo">${Object.entries(ROTULO.formato).map(([k, v]) => `<option value="${k}" ${k === e.tipo ? "selected" : ""}>${v}</option>`).join("")}</select></label>
      </div>
      <div class="linha-campos" data-grupo="fisico">
        <label class="campo campo-largo" for="es-predio">Prédio <span class="obrigatorio">*</span><select id="es-predio" name="predioId"><option value="">Escolha o prédio</option>${opPredios}</select></label>
        <label class="campo" for="es-cap">Lugares <span class="obrigatorio">*</span><input id="es-cap" name="capacidade" type="number" min="1" value="${e.capacidade || ""}"></label>
      </div>
      <div class="linha-campos" data-grupo="online">
        <label class="campo" for="es-plat">Plataforma <span class="obrigatorio">*</span><input id="es-plat" name="plataformaOnline" maxlength="80" value="${esc(e.plataformaOnline || "")}" placeholder="Ex.: Teams"></label>
        <label class="campo campo-largo" for="es-link">Link da sala<input id="es-link" name="linkOnline" type="url" maxlength="500" value="${esc(e.linkOnline || "")}" placeholder="https://"></label>
      </div>
      <label class="campo" for="es-rec">Recursos<input id="es-rec" name="recursos" value="${esc((e.recursos || []).join(", "))}" placeholder="Ex.: projetor, som, acessibilidade"><span class="campo-dica">Separe por vírgula.</span></label>
      <div class="linha-campos">
        <label class="campo" for="es-status">Situação<select id="es-status" name="status"><option value="ATIVO" ${e.status !== "INATIVO" ? "selected" : ""}>Ativo</option><option value="INATIVO" ${e.status === "INATIVO" ? "selected" : ""}>Inativo (manutenção, reforma)</option></select></label>
        <label class="campo campo-largo" for="es-obs">Observação<input id="es-obs" name="observacao" value="${esc(e.observacao || "")}" placeholder="Ex.: em reforma até março"></label>
      </div>
      <div class="campo"><span>Foto do espaço</span>${campoImagem("es-imagem")}</div>`,
    aoAbrir: (form) => {
      const tipo = form.querySelector("#es-tipo");
      const ajustar = () => {
        const fisico = tipo.value !== "ONLINE", online = tipo.value !== "FISICO";
        form.querySelector('[data-grupo="fisico"]').hidden = !fisico;
        form.querySelector('[data-grupo="online"]').hidden = !online;
        form.querySelector("#es-predio").required = fisico;
        form.querySelector("#es-cap").required = fisico;
        form.querySelector("#es-plat").required = online;
      };
      tipo.addEventListener("change", ajustar);
      ajustar();
      envio = ligarEnvioImagem(form.querySelector(".envio-imagem"), { pasta: "espacos", urlAtual: e.imagemUrl });
    },
    aoConfirmar: async (d) => {
      const fisico = d.tipo !== "ONLINE", online = d.tipo !== "FISICO";
      const corpo = {
        nome: d.nome, tipo: d.tipo, status: d.status, observacao: d.observacao,
        predioId: fisico && d.predioId ? Number(d.predioId) : null,
        capacidade: fisico && d.capacidade ? Number(d.capacidade) : null,
        plataformaOnline: online ? d.plataformaOnline : null,
        linkOnline: online ? d.linkOnline : null,
        recursos: (d.recursos || "").split(",").map((r) => r.trim()).filter(Boolean),
      };
      if (envio.url()) corpo.imagemUrl = envio.url();
      if (envio.removida()) corpo.removerImagem = true;
      if (espaco) await api(`/espacos/${espaco.id}`, { method: "PUT", corpo });
      else await api("/espacos", { method: "POST", corpo });
      avisar(espaco ? "Espaço atualizado." : "Espaço cadastrado.");
      depois();
    },
  });
}

function desenharPredios(alvo, predios, campi, recarregar) {
  alvo.innerHTML = predios.length ? `<div class="painel"><div class="tabela-rolagem"><table class="data-table">
    <thead><tr><th>Prédio</th><th>Campus</th><th>Situação</th><th></th></tr></thead>
    <tbody>${predios.map((p) => `<tr>
      <td><b>${esc(p.nome)}</b></td><td>${esc(p.campusNome)}</td><td>${p.ativo ? badge("Ativo", "success") : badge("Inativo", "neutral")}</td>
      <td class="actions"><button class="btn-icon" type="button" data-editar="${p.id}" aria-label="Editar ${esc(p.nome)}">${ic("i-lapis")}</button><button class="btn-icon danger" type="button" data-excluir="${p.id}" aria-label="Excluir ${esc(p.nome)}">${ic("i-lixo")}</button></td>
    </tr>`).join("")}</tbody></table></div></div>` : `<div class="painel">${vazio("Nenhum prédio cadastrado", campi.length ? "" : "Cadastre um campus primeiro.")}</div>`;
  alvo.addEventListener("click", async (e) => {
    const ed = e.target.closest("[data-editar]");
    if (ed) { formPredio(predios.find((p) => String(p.id) === ed.dataset.editar), campi, recarregar); return; }
    const ex = e.target.closest("[data-excluir]");
    if (ex) {
      const p = predios.find((x) => String(x.id) === ex.dataset.excluir);
      if (!(await confirmar({ titulo: `Excluir "${p.nome}"?`, texto: "Se houver espaços nesse prédio, a exclusão é recusada.", confirmar: "Excluir", perigo: true }))) return;
      try { await api(`/predios/${p.id}`, { method: "DELETE" }); avisar("Prédio excluído."); recarregar(); } catch (er) { avisarErro(er); }
    }
  });
}
function formPredio(predio, campi, depois) {
  const p = predio || { ativo: true };
  abrirDialogo({
    titulo: predio ? "Editar prédio" : "Novo prédio",
    corpo: `
      <label class="campo" for="pr-campus">Campus <span class="obrigatorio">*</span><select id="pr-campus" name="campusId" required><option value="">Escolha o campus</option>${campi.map((c) => `<option value="${c.id}" ${c.id === p.campusId ? "selected" : ""}>${esc(c.nome)}</option>`).join("")}</select></label>
      <label class="campo" for="pr-nome">Nome <span class="obrigatorio">*</span><input id="pr-nome" name="nome" required maxlength="120" value="${esc(p.nome || "")}" placeholder="Ex.: Prédio 31"></label>
      <label class="checkbox-label" for="pr-ativo"><input id="pr-ativo" name="ativo" type="checkbox" ${p.ativo ? "checked" : ""}>Ativo</label>`,
    aoConfirmar: async (d) => {
      const corpo = { campusId: Number(d.campusId), nome: d.nome, ativo: d.ativo };
      if (predio) await api(`/predios/${predio.id}`, { method: "PUT", corpo }); else await api("/predios", { method: "POST", corpo });
      avisar(predio ? "Prédio atualizado." : "Prédio cadastrado.");
      depois();
    },
  });
}

function desenharCampus(alvo, campi, recarregar) {
  alvo.innerHTML = campi.length ? `<div class="painel"><div class="tabela-rolagem"><table class="data-table">
    <thead><tr><th>Campus</th><th>Cidade</th><th>Situação</th><th></th></tr></thead>
    <tbody>${campi.map((c) => `<tr>
      <td><b>${esc(c.nome)}</b></td><td>${esc(c.cidade || "–")}</td><td>${c.ativo ? badge("Ativo", "success") : badge("Inativo", "neutral")}</td>
      <td class="actions"><button class="btn-icon" type="button" data-editar="${c.id}" aria-label="Editar ${esc(c.nome)}">${ic("i-lapis")}</button><button class="btn-icon danger" type="button" data-excluir="${c.id}" aria-label="Excluir ${esc(c.nome)}">${ic("i-lixo")}</button></td>
    </tr>`).join("")}</tbody></table></div></div>` : `<div class="painel">${vazio("Nenhum campus cadastrado")}</div>`;
  alvo.addEventListener("click", async (e) => {
    const ed = e.target.closest("[data-editar]");
    if (ed) { formCampus(campi.find((c) => String(c.id) === ed.dataset.editar), recarregar); return; }
    const ex = e.target.closest("[data-excluir]");
    if (ex) {
      const c = campi.find((x) => String(x.id) === ex.dataset.excluir);
      if (!(await confirmar({ titulo: `Excluir "${c.nome}"?`, texto: "Se houver prédios nesse campus, a exclusão é recusada.", confirmar: "Excluir", perigo: true }))) return;
      try { await api(`/campi/${c.id}`, { method: "DELETE" }); avisar("Campus excluído."); recarregar(); } catch (er) { avisarErro(er); }
    }
  });
}
function formCampus(campus, depois) {
  const c = campus || { ativo: true };
  abrirDialogo({
    titulo: campus ? "Editar campus" : "Novo campus",
    corpo: `
      <label class="campo" for="ca-nome">Nome <span class="obrigatorio">*</span><input id="ca-nome" name="nome" required maxlength="120" value="${esc(c.nome || "")}" placeholder="Ex.: Higienópolis"></label>
      <label class="campo" for="ca-cidade">Cidade<input id="ca-cidade" name="cidade" maxlength="120" value="${esc(c.cidade || "")}" placeholder="Ex.: São Paulo"></label>
      <label class="checkbox-label" for="ca-ativo"><input id="ca-ativo" name="ativo" type="checkbox" ${c.ativo ? "checked" : ""}>Ativo</label>`,
    aoConfirmar: async (d) => {
      const corpo = { nome: d.nome, cidade: d.cidade, ativo: d.ativo };
      if (campus) await api(`/campi/${campus.id}`, { method: "PUT", corpo }); else await api("/campi", { method: "POST", corpo });
      avisar(campus ? "Campus atualizado." : "Campus cadastrado.");
      depois();
    },
  });
}
registrarRota("locais", { papeis: ["ORGANIZADOR"], titulo: "Locais", render: renderLocais });

// ===========================================================================
// Usuários e papéis
// ===========================================================================

async function renderUsuarios(pagina, params, ainda) {
  pagina.innerHTML = cabecalho({ titulo: "Usuários", texto: "Para criar um assistente, a pessoa cria a conta e você muda o papel aqui. A mudança vale quando ela recarregar a página." }) + `<div id="usuarios">${esqueletoTabela(5)}</div>`;
  const usuarios = await api("/usuarios");
  if (!ainda()) return;
  const alvo = pagina.querySelector("#usuarios");
  const filtro = { texto: "", papel: "" };
  const papeis = [["", "Todos"], ["ORGANIZADOR", "Organizadores"], ["ASSISTENTE", "Assistentes"], ["PARTICIPANTE", "Participantes"]];
  function desenhar() {
    const t = filtro.texto.toLowerCase();
    const lista = usuarios.filter((u) => (!filtro.papel || u.papel === filtro.papel) && (!t || `${u.nome} ${u.email}`.toLowerCase().includes(t)));
    alvo.querySelector("#tabela-usuarios").innerHTML = lista.length ? `<div class="painel"><div class="tabela-rolagem"><table class="data-table">
      <thead><tr><th>Pessoa</th><th>Entra com</th><th>Papel</th></tr></thead>
      <tbody>${lista.map((u) => {
        const proprio = estado.usuario && estado.usuario.id === u.id;
        const login = [u.temSenha ? "E-mail e senha" : null, u.contaMicrosoft ? "Microsoft" : null].filter(Boolean).join(" · ");
        return `<tr>
          <td><div class="pessoa"><span class="avatar avatar-sm">${esc(iniciais(u.nome))}</span><div><b>${esc(u.nome)}${proprio ? " (você)" : ""}</b><small>${esc(u.email)}</small></div></div></td>
          <td>${login || "–"}</td>
          <td>${proprio ? esc(ROTULO.papel[u.papel]) : `<select class="seletor" data-papel="${u.id}" aria-label="Papel de ${esc(u.nome)}">${Object.entries(ROTULO.papel).map(([k, v]) => `<option value="${k}" ${k === u.papel ? "selected" : ""}>${v}</option>`).join("")}</select>`}</td>
        </tr>`;
      }).join("")}</tbody></table></div><div class="paginacao"><span>${plural(lista.length, "pessoa", "pessoas")}</span></div></div>` : `<div class="painel">${vazio("Ninguém encontrado")}</div>`;
  }
  alvo.innerHTML = `
    <div class="ferramentas">
      <label class="busca">${ic("i-busca")}<input id="busca-usuarios" type="search" placeholder="Buscar por nome ou e-mail" aria-label="Buscar usuário"></label>
      <div class="chips" role="group" aria-label="Papel">${papeis.map(([k, v]) => `<button class="chip" type="button" data-papel-filtro="${k}" aria-pressed="${k === ""}">${v}<span class="contador">${usuarios.filter((u) => !k || u.papel === k).length}</span></button>`).join("")}</div>
    </div>
    <div id="tabela-usuarios"></div>`;
  alvo.querySelector("#busca-usuarios").addEventListener("input", (e) => { filtro.texto = e.target.value.trim(); desenhar(); });
  alvo.addEventListener("click", (e) => {
    const chip = e.target.closest("[data-papel-filtro]");
    if (!chip) return;
    filtro.papel = chip.dataset.papelFiltro;
    alvo.querySelectorAll("[data-papel-filtro]").forEach((c) => c.setAttribute("aria-pressed", String(c === chip)));
    desenhar();
  });
  alvo.addEventListener("change", async (e) => {
    const sel = e.target.closest("[data-papel]");
    if (!sel) return;
    const u = usuarios.find((x) => String(x.id) === sel.dataset.papel);
    try {
      const r = await api(`/usuarios/${u.id}/papel`, { method: "PUT", corpo: { papel: sel.value } });
      u.papel = r.papel;
      avisar(`${r.nome} agora é ${ROTULO.papel[r.papel].toLowerCase()}.`);
    } catch (er) { avisarErro(er); sel.value = u.papel; }
  });
  desenhar();
}
registrarRota("usuarios", { papeis: ["ORGANIZADOR"], titulo: "Usuários", render: renderUsuarios });

// ===========================================================================
// Porta do evento (assistente, no celular)
// ===========================================================================

async function renderPorta(pagina, params, ainda) {
  pagina.innerHTML = cabecalho({
    titulo: "Porta do evento",
    texto: "Sessões de hoje. Quando a sessão começa e sobra vaga, registre quem chegou sem inscrição.",
    acoes: `<button class="btn btn-secondary" type="button" id="atualizar-porta">Atualizar</button>`,
  }) + `<div id="porta">${esqueletoTabela(3)}</div>`;
  const alvo = pagina.querySelector("#porta");
  async function carregar() {
    const sessoes = await api("/assistente/sessoes");
    if (!ainda()) return;
    alvo.innerHTML = sessoes.length ? `<div class="lista-porta">${sessoes.map((s) => {
      const tipo = s.podeRegistrarExtra ? "success" : s.momento === "EM_ANDAMENTO" ? "warning" : "neutral";
      return `<article class="painel cartao-porta">
        <div class="cartao-porta-topo">
          <span class="hoje-hora dado">${hora(s.horaInicio)}–${hora(s.horaFim)}</span>
          ${badge(ROTULO.momento[s.momento] || s.momento, s.momento === "EM_ANDAMENTO" ? "info" : "neutral")}
        </div>
        <span class="rotulo">${esc(s.eventoTitulo)}</span>
        <h2>${esc(s.titulo)}</h2>
        <p class="texto-ajuda">${esc(s.espacoNome || "")}</p>
        <div class="porta-numeros">
          <div><b class="dado">${s.confirmadas}</b><span>confirmadas</span></div>
          <div><b class="dado">${s.extras}</b><span>extras</span></div>
          <div><b class="dado">${s.vagasRestantes}</b><span>vagas livres</span></div>
        </div>
        <p class="situacao-porta">${badge(s.situacao, tipo)}</p>
        ${s.podeRegistrarExtra ? `<form class="form-extra" data-sessao="${s.sessaoId}" novalidate>
          <label class="campo" for="ex-email-${s.sessaoId}">E-mail da pessoa<input id="ex-email-${s.sessaoId}" name="email" type="email" inputmode="email" autocomplete="off" required placeholder="aluno@email.com"></label>
          <label class="campo" for="ex-nome-${s.sessaoId}">Nome<input id="ex-nome-${s.sessaoId}" name="nome" maxlength="150" autocomplete="off"><span class="campo-dica">Só se ela ainda não tiver conta.</span></label>
          <button class="btn btn-primary btn-block" type="submit">Registrar entrada</button>
        </form>` : ""}
      </article>`;
    }).join("")}</div>` : `<div class="painel">${vazio("Nenhuma sessão hoje", "As sessões do dia aparecem aqui a partir da meia-noite.")}</div>`;
  }
  alvo.addEventListener("submit", async (e) => {
    const form = e.target.closest(".form-extra");
    if (!form) return;
    e.preventDefault();
    if (!form.checkValidity()) { mostrarInvalidos(form); return; }
    const botao = form.querySelector('[type="submit"]');
    botao.disabled = true; botao.setAttribute("aria-busy", "true");
    const d = lerFormulario(form);
    try {
      const r = await api(`/assistente/sessoes/${form.dataset.sessao}/extras`, { method: "POST", corpo: { email: d.email, nome: d.nome } });
      avisar(`${r.nome} entrou como extra.`);
      await carregar();
    } catch (er) {
      avisarErro(er);
      botao.disabled = false; botao.removeAttribute("aria-busy");
    }
  });
  pagina.querySelector("#atualizar-porta").addEventListener("click", () => carregar().catch(avisarErro));
  await carregar();
}
registrarRota("porta", { papeis: ["ASSISTENTE", "ORGANIZADOR"], titulo: "Porta do evento", render: renderPorta });
