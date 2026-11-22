// Auditório Inteligente · login, menu por papel e inicialização.

const MENU = {
  PARTICIPANTE: [{ itens: [["catalogo", "Catálogo", "i-busca"], ["minhas", "Minhas inscrições", "i-ingresso"], ["certificados", "Meus certificados", "i-certificado"]] }],
  ASSISTENTE: [{ itens: [["porta", "Porta do evento", "i-porta"], ["catalogo", "Catálogo", "i-busca"], ["minhas", "Minhas inscrições", "i-ingresso"], ["certificados", "Meus certificados", "i-certificado"]] }],
  ORGANIZADOR: [
    { titulo: "Gestão", itens: [["visao", "Visão geral", "i-painel"], ["eventos", "Eventos", "i-agenda"], ["relatorios", "Relatórios", "i-relatorio"], ["locais", "Locais", "i-local"], ["usuarios", "Usuários", "i-pessoas"]] },
    { titulo: "No dia", itens: [["porta", "Porta do evento", "i-porta"]] },
    { titulo: "Como participante", itens: [["catalogo", "Catálogo", "i-busca"], ["minhas", "Minhas inscrições", "i-ingresso"], ["certificados", "Meus certificados", "i-certificado"]] },
  ],
};

const telaLogin = document.getElementById("tela-login");
const telaApp = document.getElementById("app");
let intervaloSino = null;

// ---------------------------------------------------------------------------
// Menu
// ---------------------------------------------------------------------------

function montarMenu(papel) {
  const grupos = MENU[papel] || MENU.PARTICIPANTE;
  const lateral = papel === "ORGANIZADOR";
  telaApp.classList.toggle("sem-menu", !lateral);
  document.getElementById("menu-lateral").hidden = !lateral;
  document.getElementById("marca-topo").hidden = lateral;
  const topo = document.getElementById("topo-nav");
  topo.hidden = lateral;
  if (lateral) {
    document.getElementById("menu-itens").innerHTML = grupos.map((g) => `
      <div class="menu-grupo">
        ${g.titulo ? `<div class="menu-grupo-titulo">${esc(g.titulo)}</div>` : ""}
        ${g.itens.map(([rota, texto, icone]) => `<a class="menu-item" href="#${rota}" data-menu="${rota}">${ic(icone, 18)}${esc(texto)}</a>`).join("")}
      </div>`).join("");
  } else {
    topo.innerHTML = grupos[0].itens.map(([rota, texto]) => `<a href="#${rota}" data-menu="${rota}">${esc(texto)}</a>`).join("");
  }
}
function marcarMenu(rota) {
  document.querySelectorAll("[data-menu]").forEach((a) => {
    if (a.dataset.menu === rota) a.setAttribute("aria-current", "page");
    else a.removeAttribute("aria-current");
  });
}

// ---------------------------------------------------------------------------
// Entrar e sair
// ---------------------------------------------------------------------------

function mostrarLogin() {
  telaApp.hidden = true;
  telaLogin.hidden = false;
  document.title = "Entrar · Auditório Inteligente";
}

async function entrarNoSistema(usuario) {
  estado.usuario = usuario;
  telaLogin.hidden = true;
  telaApp.hidden = false;
  document.getElementById("conta-nome").textContent = usuario.nome;
  document.getElementById("conta-papel").textContent = ROTULO.papel[usuario.papel] || usuario.papel;
  document.getElementById("conta-iniciais").textContent = iniciais(usuario.nome);
  montarMenu(usuario.papel);
  await renderizarRota();
  if (usuario.precisaInformarRa) pedirRa();
  atualizarSino();
  clearInterval(intervaloSino);
  intervaloSino = setInterval(atualizarSino, 60000);
}

function sairDoSistema(mensagem) {
  apagarToken();
  estado.usuario = null;
  clearInterval(intervaloSino);
  history.replaceState(null, "", location.pathname);
  mostrarLogin();
  if (mensagem) avisar(mensagem, "error");
}

async function atualizarSino() {
  try {
    const { quantidade } = await api("/notificacoes/nao-lidas");
    const el = document.getElementById("sino-contador");
    el.textContent = quantidade > 9 ? "9+" : String(quantidade);
    el.hidden = quantidade === 0;
    document.getElementById("btn-sino").setAttribute("aria-label", quantidade ? `Avisos, ${quantidade} não lidos` : "Avisos");
  } catch (e) { /* tenta no próximo ciclo */ }
}

// ---------------------------------------------------------------------------
// Formulários de login e cadastro
// ---------------------------------------------------------------------------

const formLogin = document.getElementById("form-login");
const formCadastro = document.getElementById("form-cadastro");

document.querySelectorAll("[data-login-aba]").forEach((aba) => {
  aba.addEventListener("click", () => {
    const qual = aba.dataset.loginAba;
    document.querySelectorAll("[data-login-aba]").forEach((a) => a.setAttribute("aria-selected", String(a === aba)));
    formLogin.hidden = qual !== "entrar";
    formCadastro.hidden = qual !== "cadastro";
    (qual === "entrar" ? formLogin : formCadastro).querySelector("input").focus();
  });
});

async function enviarLogin(form, caminho, mensagemOk) {
  limparErroRa(form);
  if (!form.checkValidity()) { mostrarInvalidos(form); return; }
  const corpo = lerFormulario(form);
  if ("ra" in corpo) {
    corpo.ra = raDigitos(corpo.ra);
    if (corpo.ra.length !== 8) { erroNoCampoRa(form, new Error("O RA tem 8 números.")); return; }
  }
  const botao = form.querySelector('[type="submit"]');
  botao.setAttribute("aria-busy", "true"); botao.disabled = true;
  try {
    const r = await api(caminho, { method: "POST", corpo });
    salvarToken(r.token);
    form.reset();
    if (mensagemOk) avisar(mensagemOk);
    await entrarNoSistema(r.usuario);
  } catch (e) {
    if (!erroNoCampoRa(form, e)) avisarErro(e);
  } finally {
    botao.removeAttribute("aria-busy"); botao.disabled = false;
  }
}
formLogin.addEventListener("submit", (e) => { e.preventDefault(); enviarLogin(formLogin, "/auth/login"); });
formCadastro.addEventListener("submit", (e) => { e.preventDefault(); enviarLogin(formCadastro, "/auth/cadastro", "Conta criada."); });
mascaraRa(document.getElementById("cad-ra"));

/** Conta Microsoft sem RA: não deixa usar o sistema antes de informar. */
function pedirRa() {
  abrirDialogo({
    titulo: "Falta o seu RA",
    texto: "Para registrar presença na porta e emitir certificados, informe o RA do seu cartão do Mackenzie.",
    corpo: `${campoRa("pr-ra")}
      <label class="campo" for="pr-mod">Você estuda<select id="pr-mod" name="modalidade"><option value="PRESENCIAL">Presencial</option><option value="EAD">EaD</option></select></label>`,
    confirmar: "Salvar",
    travado: true,
    aoAbrir: (form) => mascaraRa(form.querySelector("#pr-ra")),
    aoConfirmar: async (d, form) => {
      limparErroRa(form);
      const ra = raDigitos(d.ra);
      if (ra.length !== 8) { erroNoCampoRa(form, new Error("O RA tem 8 números.")); throw new Error("Confira o RA."); }
      try {
        estado.usuario = await api("/auth/perfil", { method: "PUT", corpo: { ra, modalidade: d.modalidade } });
      } catch (e) {
        if (erroNoCampoRa(form, e)) throw new Error("Confira o RA.");
        throw e;
      }
      avisar("Perfil completo.");
    },
  });
}

// ---------------------------------------------------------------------------
// Menu da conta
// ---------------------------------------------------------------------------

const contaBotao = document.getElementById("conta-botao");
const contaMenu = document.getElementById("conta-menu");
contaBotao.addEventListener("click", (e) => {
  e.stopPropagation();
  contaMenu.hidden = !contaMenu.hidden;
  contaBotao.setAttribute("aria-expanded", String(!contaMenu.hidden));
});
document.addEventListener("click", (e) => {
  if (!contaMenu.hidden && !e.target.closest(".conta")) { contaMenu.hidden = true; contaBotao.setAttribute("aria-expanded", "false"); }
});
document.addEventListener("keydown", (e) => { if (e.key === "Escape") contaMenu.hidden = true; });

document.getElementById("btn-sair").addEventListener("click", () => sairDoSistema());
document.getElementById("btn-perfil").addEventListener("click", () => { contaMenu.hidden = true; ir("#perfil"); });
document.getElementById("btn-trocar-senha").addEventListener("click", () => {
  contaMenu.hidden = true;
  abrirDialogo({
    titulo: "Trocar senha",
    texto: "Se você só entra com a conta Microsoft, deixe a senha atual em branco para criar uma.",
    corpo: `
      <label class="campo" for="ts-atual">Senha atual<input id="ts-atual" name="senhaAtual" type="password" autocomplete="current-password"></label>
      <label class="campo" for="ts-nova">Nova senha<input id="ts-nova" name="novaSenha" type="password" minlength="6" autocomplete="new-password" required><span class="campo-dica">Pelo menos 6 caracteres.</span></label>`,
    confirmar: "Trocar senha",
    aoConfirmar: async (d) => {
      await api("/auth/senha", { method: "PUT", corpo: { senhaAtual: d.senhaAtual || "", novaSenha: d.novaSenha } });
      avisar("Senha alterada.");
    },
  });
});

// ---------------------------------------------------------------------------
// Login Microsoft
// ---------------------------------------------------------------------------

async function configurarMicrosoft() {
  try {
    const config = await api("/auth/microsoft");
    if (config && config.habilitado) {
      document.getElementById("btn-microsoft").href = config.url;
      document.getElementById("bloco-microsoft").hidden = false;
    }
  } catch (e) { /* sem Microsoft configurado: só e-mail e senha */ }
}
/** O back volta do login Microsoft com o token (ou o erro) depois do "#". */
function lerRetornoMicrosoft() {
  const h = location.hash;
  if (!h.startsWith("#login-microsoft=") && !h.startsWith("#login-erro=")) return;
  history.replaceState(null, "", location.pathname);
  const [chave, valor] = h.substring(1).split("=");
  const texto = decodeURIComponent(valor || "");
  if (chave === "login-microsoft") salvarToken(texto);
  else setTimeout(() => avisar(texto, "error"), 0);
}

// ---------------------------------------------------------------------------
// Início
// ---------------------------------------------------------------------------

window.addEventListener("hashchange", () => { if (estado.usuario) renderizarRota(); });

async function iniciar() {
  lerRetornoMicrosoft();
  if (!lerToken()) {
    mostrarLogin();
    configurarMicrosoft();
    return;
  }
  try {
    // Renova o token: traz o papel atual e estende a validade.
    const r = await api("/auth/renovar", { method: "POST" });
    salvarToken(r.token);
    await entrarNoSistema(r.usuario);
  } catch (e) {
    apagarToken();
    mostrarLogin();
    configurarMicrosoft();
    if (e.status === 0) avisarErro(e);
  }
}
iniciar();
