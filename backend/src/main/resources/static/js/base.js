// Auditório Inteligente · base comum a todas as telas.
// API, sessão do usuário, rotas, avisos, diálogos e formatação.
// Scripts comuns (sem módulos), carregados nesta ordem pelo index.html:
//   capas.js → base.js → telas/*.js → inicio.js

const API = "/api";
const CHAVE_TOKEN = "auditorio.token";

const estado = {
  usuario: null,
  // Rotas que o back ainda não tem (404) ficam anotadas aqui para o front não insistir.
  semSuporte: new Set(),
};

// ---------------------------------------------------------------------------
// Token
// ---------------------------------------------------------------------------

function lerToken() {
  try { return localStorage.getItem(CHAVE_TOKEN); } catch (e) { return null; }
}
function salvarToken(token) {
  try { localStorage.setItem(CHAVE_TOKEN, token); } catch (e) { /* sem armazenamento: vale enquanto a aba estiver aberta */ }
}
function apagarToken() {
  try { localStorage.removeItem(CHAVE_TOKEN); } catch (e) { /* nada a fazer */ }
}

// ---------------------------------------------------------------------------
// API
// ---------------------------------------------------------------------------

class ErroApi extends Error {
  constructor(mensagem, status) {
    super(mensagem);
    this.status = status;
  }
}

// Plano grátis do Render: o primeiro acesso depois de um tempo parado demora.
let avisoServidorTimer = null;
function avisoServidor(ligado) {
  const aviso = document.getElementById("aviso-servidor");
  if (!aviso) return;
  clearTimeout(avisoServidorTimer);
  if (ligado) avisoServidorTimer = setTimeout(() => { aviso.hidden = false; }, 4000);
  else aviso.hidden = true;
}

/**
 * Chama a API com o token no cabeçalho.
 * - corpo: objeto (vira JSON) ou FormData (envio de arquivo)
 * - 401 com token → volta para o login
 */
async function api(caminho, { method = "GET", corpo, sinal } = {}) {
  const headers = {};
  const token = lerToken();
  if (token) headers.Authorization = "Bearer " + token;
  let body;
  if (corpo instanceof FormData) body = corpo;
  else if (corpo !== undefined) { headers["Content-Type"] = "application/json"; body = JSON.stringify(corpo); }

  avisoServidor(true);
  let res;
  try {
    res = await fetch(API + caminho, { method, headers, body, signal: sinal });
  } catch (e) {
    if (e.name === "AbortError") throw e;
    throw new ErroApi("Sem conexão com o servidor. Confira sua internet e tente de novo.", 0);
  } finally {
    avisoServidor(false);
  }

  if (res.status === 204) return null;
  const texto = await res.text();
  let dados = null;
  try { dados = texto ? JSON.parse(texto) : null; } catch (e) { dados = null; }

  if (!res.ok) {
    if (res.status === 404 && !(dados && dados.mensagem)) estado.semSuporte.add(caminho.split("?")[0]);
    const mensagem = (dados && dados.mensagem) || mensagemPadrao(res.status);
    if (res.status === 401 && token && typeof sairDoSistema === "function") sairDoSistema("Sua sessão expirou. Entre de novo.");
    throw new ErroApi(mensagem, res.status);
  }
  return dados;
}

function mensagemPadrao(status) {
  if (status === 403) return "Você não tem permissão para fazer isso.";
  if (status === 404) return "Não encontrado.";
  if (status === 413) return "Arquivo grande demais.";
  if (status >= 500) return "O servidor teve um problema. Tente de novo em instantes.";
  return "Não foi possível concluir. Tente de novo.";
}

/**
 * Baixa um arquivo da API com o token (CSV, PDF) e salva com o nome do Content-Disposition.
 * `caminho` pode ser relativo a /api ("/gestao/...") ou absoluto ("/api/...").
 */
async function baixarDaApi(caminho, nomePadrao = "arquivo") {
  const url = caminho.startsWith("/api/") ? caminho : API + caminho;
  const headers = {};
  const token = lerToken();
  if (token) headers.Authorization = "Bearer " + token;
  avisoServidor(true);
  let res;
  try { res = await fetch(url, { headers }); }
  catch (e) { throw new ErroApi("Sem conexão com o servidor. Confira sua internet e tente de novo.", 0); }
  finally { avisoServidor(false); }
  if (!res.ok) {
    let msg = mensagemPadrao(res.status);
    try { const d = await res.json(); if (d && d.mensagem) msg = d.mensagem; } catch (e) { /* corpo não é JSON */ }
    throw new ErroApi(msg, res.status);
  }
  const blob = await res.blob();
  const disp = res.headers.get("Content-Disposition") || "";
  const m = disp.match(/filename\*=UTF-8''([^;]+)/i) || disp.match(/filename="?([^";]+)"?/i);
  const nome = m ? decodeURIComponent(m[1]) : nomePadrao;
  const link = document.createElement("a");
  link.href = URL.createObjectURL(blob);
  link.download = nome;
  document.body.appendChild(link);
  link.click();
  link.remove();
  setTimeout(() => URL.revokeObjectURL(link.href), 2000);
}

/** Envio multipart com barra de progresso (fetch não informa progresso de upload). */
function enviarComProgresso(caminho, corpo, aoProgredir) {
  return new Promise((resolve, reject) => {
    const xhr = new XMLHttpRequest();
    xhr.open("POST", API + caminho);
    const token = lerToken();
    if (token) xhr.setRequestHeader("Authorization", "Bearer " + token);
    xhr.upload.addEventListener("progress", (e) => { if (e.lengthComputable && aoProgredir) aoProgredir(e.loaded / e.total); });
    xhr.addEventListener("load", () => {
      let dados = null;
      try { dados = xhr.responseText ? JSON.parse(xhr.responseText) : null; } catch (e) { dados = null; }
      if (xhr.status >= 200 && xhr.status < 300) resolve(dados);
      else reject(new ErroApi((dados && dados.mensagem) || mensagemPadrao(xhr.status), xhr.status));
    });
    xhr.addEventListener("error", () => reject(new ErroApi("Sem conexão com o servidor. Confira sua internet e tente de novo.", 0)));
    xhr.send(corpo);
  });
}

/** Chama uma rota que o back pode ainda não ter. Devolve `padrao` se não existir. */
async function apiOpcional(caminho, padrao) {
  if (estado.semSuporte.has(caminho.split("?")[0])) return padrao;
  try { return await api(caminho); }
  catch (e) { if (e.status === 404 || e.status === 405) return padrao; throw e; }
}

// ---------------------------------------------------------------------------
// Texto e formatação
// ---------------------------------------------------------------------------

function esc(valor) {
  return String(valor ?? "").replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));
}

const ROTULO = {
  tipoSessao: { PALESTRA: "Palestra", OFICINA: "Oficina", HACKATHON: "Hackathon", SEMINARIO: "Seminário", WORKSHOP: "Workshop", VISITA_TECNICA: "Visita técnica", OUTRO: "Outro" },
  formato: { FISICO: "Presencial", ONLINE: "Online", HIBRIDO: "Híbrido" },
  papel: { ORGANIZADOR: "Organizador", ASSISTENTE: "Assistente", PARTICIPANTE: "Participante" },
  statusEvento: { ABERTO: "Aberto", ENCERRADO: "Encerrado", CANCELADO: "Cancelado" },
  statusEspaco: { ATIVO: "Ativo", OCUPADO: "Em uso agora", INATIVO: "Inativo" },
  momento: { FUTURA: "Agendada", EM_ANDAMENTO: "Acontecendo", ENCERRADA: "Encerrada" },
  modo: { PRESENCIAL: "Presencial", ONLINE: "Online" },
  modalidade: { PRESENCIAL: "Presencial", EAD: "EaD" },
  metodo: { CARTAO: "cartão", MANUAL: "digitado", CODIGO_ONLINE: "código online" },
  tipoCertificado: { PARTICIPANTE: "Participação", VOLUNTARIO: "Voluntariado" },
  tipoMaterial: { FOTO: "Foto", PDF: "PDF", PPTX: "Apresentação", NOTA: "Nota" },
};

// ---------------------------------------------------------------------------
// RA (8 dígitos, o número do cartão)
// ---------------------------------------------------------------------------

/** "32145678" → "3214-5678" */
function raFormatado(ra) {
  const d = String(ra || "").replace(/\D/g, "");
  return d.length === 8 ? `${d.slice(0, 4)}-${d.slice(4)}` : d;
}
function raDigitos(valor) { return String(valor || "").replace(/\D/g, "").slice(0, 8); }
/** Máscara 0000-0000 enquanto digita. */
function mascaraRa(input) {
  input.addEventListener("input", () => {
    const d = raDigitos(input.value);
    input.value = d.length > 4 ? `${d.slice(0, 4)}-${d.slice(4)}` : d;
  });
}
/** Campo de RA pronto (com rótulo, dica e lugar para o erro). */
function campoRa(id, valor = "", obrigatorio = true) {
  return `<label class="campo" for="${id}">RA ${obrigatorio ? '<span class="obrigatorio">*</span>' : ""}
    <input id="${id}" name="ra" inputmode="numeric" autocomplete="off" maxlength="9" placeholder="0000-0000" value="${esc(raFormatado(valor))}" ${obrigatorio ? "required" : ""} pattern="\\d{4}-?\\d{4}">
    <span class="campo-dica">Os 8 números do seu cartão do Mackenzie.</span>
    <span class="campo-erro" data-erro-ra hidden></span></label>`;
}
/** Mostra a mensagem de erro do back-end no próprio campo de RA. Devolve true se era erro de RA. */
function erroNoCampoRa(form, erro) {
  const alvo = form.querySelector("[data-erro-ra]");
  if (!alvo || !/\bRA\b/.test(erro.message)) return false;
  alvo.textContent = erro.message; alvo.hidden = false;
  alvo.closest(".campo").setAttribute("aria-invalid", "true");
  form.querySelector('[name="ra"]').focus();
  return true;
}
function limparErroRa(form) {
  const alvo = form.querySelector("[data-erro-ra]");
  if (alvo) { alvo.hidden = true; alvo.closest(".campo").removeAttribute("aria-invalid"); }
}

/** Carga horária: 2 → "2 h", 1.5 → "1,5 h". */
function horas(valor) {
  if (valor === null || valor === undefined || valor === "") return "";
  const n = Number(valor);
  return `${n.toLocaleString("pt-BR", { maximumFractionDigits: 1 })} h`;
}
/** Hora de um instante: "19:02". */
function horaDe(instante) {
  return instante ? new Date(instante).toLocaleTimeString("pt-BR", { hour: "2-digit", minute: "2-digit" }) : "";
}
function tamanhoArquivo(bytes) {
  if (!bytes) return "";
  if (bytes < 1024 * 1024) return `${Math.max(1, Math.round(bytes / 1024))} KB`;
  return `${(bytes / 1024 / 1024).toLocaleString("pt-BR", { maximumFractionDigits: 1 })} MB`;
}
/** Formato da sessão a partir de aceitaPresencial/aceitaOnline. */
function formatoSessao(s) {
  if (s.aceitaPresencial && s.aceitaOnline) return { texto: "Híbrida", tipo: "info" };
  if (s.aceitaOnline) return { texto: "Online", tipo: "info" };
  return { texto: "Presencial", tipo: "neutral" };
}
const MESES = ["jan", "fev", "mar", "abr", "mai", "jun", "jul", "ago", "set", "out", "nov", "dez"];
const DIAS = ["dom", "seg", "ter", "qua", "qui", "sex", "sáb"];

function partesData(iso) {
  if (!iso) return null;
  const [a, m, d] = iso.split("-").map(Number);
  return { a, m, d, data: new Date(a, m - 1, d) };
}
/** 24/11/2026 */
function dataBr(iso) {
  const p = partesData(iso);
  return p ? `${String(p.d).padStart(2, "0")}/${String(p.m).padStart(2, "0")}/${p.a}` : "";
}
/** 24/11 (sem o ano quando é o ano corrente) */
function dataCurta(iso) {
  const p = partesData(iso);
  if (!p) return "";
  const dm = `${String(p.d).padStart(2, "0")}/${String(p.m).padStart(2, "0")}`;
  return p.a === new Date().getFullYear() ? dm : `${dm}/${p.a}`;
}
function hora(h) { return h ? h.substring(0, 5) : ""; }
function periodoEvento(inicio, fim) {
  return inicio === fim ? dataCurta(inicio) : `${dataCurta(inicio)} a ${dataCurta(fim)}`;
}
/** "ter, 24/11 · 19:00–21:00" ou "24/11 19:00 → 25/11 18:00" */
function quandoSessao(s) {
  if (s.dataInicio === s.dataFim) {
    const p = partesData(s.dataInicio);
    return `${DIAS[p.data.getDay()]}, ${dataCurta(s.dataInicio)} · ${hora(s.horaInicio)}–${hora(s.horaFim)}`;
  }
  return `${dataCurta(s.dataInicio)} ${hora(s.horaInicio)} → ${dataCurta(s.dataFim)} ${hora(s.horaFim)}`;
}
function blocoData(iso) {
  const p = partesData(iso);
  return p ? `<span class="bloco-data"><b>${p.d}</b><span>${MESES[p.m - 1]}</span></span>` : "";
}
function dataHora(instante) {
  if (!instante) return "";
  return new Date(instante).toLocaleString("pt-BR", { day: "2-digit", month: "2-digit", hour: "2-digit", minute: "2-digit" });
}
function tempoRelativo(instante) {
  const seg = (Date.now() - new Date(instante).getTime()) / 1000;
  if (seg < 60) return "agora";
  if (seg < 3600) return `há ${Math.floor(seg / 60)} min`;
  if (seg < 86400) return `há ${Math.floor(seg / 3600)} h`;
  if (seg < 172800) return "ontem";
  return dataHora(instante);
}
function iniciais(nome) {
  return String(nome || "?").trim().split(/\s+/).filter((p) => p.length > 2 || /^[A-ZÁÉÍÓÚ]/.test(p)).slice(0, 2).map((p) => p[0]).join("").toUpperCase() || "?";
}
function plural(n, um, varios) { return `${n} ${n === 1 ? um : varios}`; }
function hojeIso() {
  const d = new Date();
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;
}

// ---------------------------------------------------------------------------
// Pedaços de interface
// ---------------------------------------------------------------------------

function ic(nome, tamanho = 16) {
  return `<svg width="${tamanho}" height="${tamanho}" aria-hidden="true"><use href="#${nome}"/></svg>`;
}
function badge(texto, tipo = "neutral") {
  return `<span class="badge badge-${tipo}">${esc(texto)}</span>`;
}
function badgeInscricao(status, extra, posicao) {
  if (status === "CONFIRMADA") return badge(extra ? "Confirmada · extra" : "Confirmada", "success");
  if (status === "EM_ESPERA") return badge(posicao ? `Fila · ${posicao}º` : "Na fila", "warning");
  if (status === "AUSENTE") return badge("Não compareceu", "neutral");
  return badge("Cancelada", "neutral");
}
function badgeEvento(statusExibicao) {
  const tipo = { ABERTO: "success", ENCERRADO: "neutral", CANCELADO: "neutral" }[statusExibicao] || "neutral";
  return badge(ROTULO.statusEvento[statusExibicao] || statusExibicao, tipo);
}
function ocupacao(confirmadas, vagas) {
  if (!vagas) return `<span class="texto-ajuda">Sem limite</span>`;
  const p = Math.round((confirmadas / vagas) * 100);
  const cls = p >= 100 ? "cheia" : p >= 85 ? "quase" : "";
  return `<div class="ocupacao"><div class="ocupacao-texto"><span>${p}%</span><b>${confirmadas}/${vagas}</b></div><div class="barra"><i class="${cls}" style="width:${Math.min(p, 100)}%"></i></div></div>`;
}
function vazio(titulo, texto = "", acao = "") {
  return `<div class="vazio">${ic("i-agenda", 28)}<strong>${esc(titulo)}</strong>${texto ? `<span>${esc(texto)}</span>` : ""}${acao}</div>`;
}
function esqueletoCards(qtd = 6) {
  return `<div class="grade-cards">${Array.from({ length: qtd }, () => `<div class="card"><div class="esqueleto esqueleto-capa"></div><div class="card-corpo"><div class="esqueleto esqueleto-linha" style="width:35%"></div><div class="esqueleto esqueleto-linha" style="width:80%;height:16px"></div><div class="esqueleto esqueleto-linha" style="width:60%"></div></div></div>`).join("")}</div>`;
}
function esqueletoTabela(linhas = 5) {
  return `<div class="painel">${Array.from({ length: linhas }, () => `<div class="linha-esqueleto"><div class="esqueleto esqueleto-linha" style="width:30%"></div><div class="esqueleto esqueleto-linha" style="width:18%"></div><div class="esqueleto esqueleto-linha" style="width:12%"></div></div>`).join("")}</div>`;
}
function erroTela(mensagem) {
  return `<div class="painel"><div class="vazio">${ic("i-alerta", 28)}<strong>Não foi possível carregar</strong><span>${esc(mensagem)}</span><button class="btn btn-secondary btn-sm" type="button" data-recarregar>Tentar de novo</button></div></div>`;
}
function cabecalho({ migalhas = [], titulo, texto = "", acoes = "" }) {
  const mig = migalhas.length ? `<nav class="migalhas" aria-label="Você está em">${migalhas.map(([t, href]) => href ? `<a href="${href}">${esc(t)}</a>` : `<span>${esc(t)}</span>`).join("")}</nav>` : "";
  return `${mig}<div class="cabecalho-pagina"><div><h1>${esc(titulo)}</h1>${texto ? `<p>${texto}</p>` : ""}</div>${acoes ? `<div class="acoes">${acoes}</div>` : ""}</div>`;
}
function capa(dados, { status = "", tipo = true } = {}) {
  const t = Capas.tipoDaCapa(dados.tipo, dados.nome);
  return `<div class="capa">${Capas.capaHtml(dados)}${status}${tipo && !dados.imagemUrl ? `<span class="capa-tipo">${Capas.ROTULOS[t]}</span>` : ""}</div>`;
}

// ---------------------------------------------------------------------------
// Avisos (toast)
// ---------------------------------------------------------------------------

function avisar(mensagem, tipo = "success") {
  const area = document.getElementById("toast-area");
  const el = document.createElement("div");
  el.className = `toast toast-${tipo}`;
  el.setAttribute("role", tipo === "error" ? "alert" : "status");
  el.textContent = mensagem;
  area.appendChild(el);
  setTimeout(() => el.remove(), tipo === "error" ? 7000 : 4500);
}
const avisarErro = (e) => avisar(e && e.message ? e.message : String(e), "error");

// ---------------------------------------------------------------------------
// Diálogos (um <dialog> reaproveitado)
// ---------------------------------------------------------------------------

/**
 * Abre um diálogo com formulário. `aoConfirmar(dados, form)` pode lançar erro:
 * a mensagem aparece dentro do diálogo e ele continua aberto.
 */
function abrirDialogo({ titulo, texto = "", corpo = "", confirmar = "Salvar", perigo = false, cancelar = "Cancelar", aoConfirmar, aoAbrir, largo = false, travado = false }) {
  const modal = document.getElementById("modal");
  modal.classList.toggle("modal-largo", largo);
  // travado: não fecha com Esc nem tem "Cancelar" (ex.: informar o RA antes de usar o sistema).
  modal.oncancel = travado ? (e) => e.preventDefault() : null;
  if (travado) cancelar = "";
  modal.innerHTML = `
    <form method="dialog" class="modal-form" novalidate>
      <div class="modal-topo"><h2>${esc(titulo)}</h2>${texto ? `<p class="texto-ajuda">${texto}</p>` : ""}</div>
      ${corpo ? `<div class="modal-corpo">${corpo}</div>` : ""}
      <p class="modal-erro" role="alert" hidden></p>
      <div class="modal-rodape">
        ${cancelar ? `<button class="btn btn-ghost" type="button" data-fechar>${esc(cancelar)}</button>` : ""}
        <button class="btn ${perigo ? "btn-perigo" : "btn-primary"}" type="submit">${esc(confirmar)}</button>
      </div>
    </form>`;
  const form = modal.querySelector("form");
  const erro = modal.querySelector(".modal-erro");
  const botao = form.querySelector('[type="submit"]');
  const fechar = modal.querySelector("[data-fechar]");
  if (fechar) fechar.addEventListener("click", () => modal.close());
  form.addEventListener("submit", async (e) => {
    e.preventDefault();
    erro.hidden = true;
    if (!form.checkValidity()) { mostrarInvalidos(form); return; }
    botao.setAttribute("aria-busy", "true"); botao.disabled = true;
    try {
      await aoConfirmar(lerFormulario(form), form);
      modal.close();
    } catch (ex) {
      erro.textContent = ex.message; erro.hidden = false;
    } finally {
      botao.removeAttribute("aria-busy"); botao.disabled = false;
    }
  });
  if (aoAbrir) aoAbrir(form);
  modal.showModal();
  const primeiro = form.querySelector("input:not([type=hidden]), select, textarea");
  if (primeiro) primeiro.focus();
}

function confirmar({ titulo, texto, confirmar = "Confirmar", perigo = false, corpo = "" }) {
  return new Promise((resolve) => {
    let ok = false;
    abrirDialogo({ titulo, texto, corpo, confirmar, perigo, cancelar: "Voltar", aoConfirmar: (dados) => { ok = dados || true; } });
    document.getElementById("modal").addEventListener("close", () => resolve(ok), { once: true });
  });
}

function lerFormulario(form) {
  const dados = {};
  form.querySelectorAll("input[name], select[name], textarea[name]").forEach((c) => {
    if (c.type === "checkbox") dados[c.name] = c.checked;
    else if (c.type === "file") return;
    else dados[c.name] = c.value.trim() === "" ? null : c.value.trim();
  });
  return dados;
}
function mostrarInvalidos(form) {
  const primeiro = form.querySelector(":invalid");
  form.querySelectorAll(".campo").forEach((c) => c.removeAttribute("aria-invalid"));
  form.querySelectorAll(":invalid").forEach((c) => { const campo = c.closest(".campo"); if (campo) campo.setAttribute("aria-invalid", "true"); });
  if (primeiro) primeiro.focus();
}

// ---------------------------------------------------------------------------
// Envio de imagem (POST /api/imagens → { url })
// ---------------------------------------------------------------------------

const TIPOS_IMAGEM = ["image/jpeg", "image/png", "image/webp"];

/** Liga um campo .envio-imagem a uma prévia. Devolve um objeto com `url()` e `removida()`. */
function ligarEnvioImagem(raiz, { pasta, urlAtual, aoMudar }) {
  let url = urlAtual || null;
  let removida = false;
  const entrada = raiz.querySelector('input[type="file"]');
  const rotulo = raiz.querySelector("[data-rotulo]");
  const remover = raiz.parentElement.querySelector("[data-remover-imagem]");
  const atualizar = () => { if (remover) remover.hidden = !url; aoMudar && aoMudar(url); };

  async function enviar(arquivo) {
    if (!arquivo) return;
    if (!TIPOS_IMAGEM.includes(arquivo.type) || arquivo.size > 5 * 1024 * 1024) {
      avisar("Envie uma imagem JPG, PNG ou WebP de até 5 MB.", "error"); return;
    }
    const corpo = new FormData();
    corpo.append("arquivo", arquivo);
    corpo.append("pasta", pasta);
    rotulo.textContent = "Enviando…";
    raiz.classList.add("enviando");
    try {
      const r = await api("/imagens", { method: "POST", corpo });
      url = r.url; removida = false; atualizar();
      rotulo.textContent = "Foto enviada. Clique para trocar.";
    } catch (e) {
      rotulo.textContent = "Enviar uma foto";
      avisar(e.status === 404 ? "O servidor ainda não aceita envio de fotos." : e.message, "error");
    } finally {
      raiz.classList.remove("enviando");
      entrada.value = "";
    }
  }
  entrada.addEventListener("change", () => enviar(entrada.files[0]));
  raiz.addEventListener("dragover", (e) => { e.preventDefault(); raiz.classList.add("arrastando"); });
  raiz.addEventListener("dragleave", () => raiz.classList.remove("arrastando"));
  raiz.addEventListener("drop", (e) => { e.preventDefault(); raiz.classList.remove("arrastando"); enviar(e.dataTransfer.files[0]); });
  if (remover) remover.addEventListener("click", () => { url = null; removida = true; atualizar(); rotulo.textContent = "Enviar uma foto"; });
  atualizar();
  return { url: () => url, removida: () => removida };
}
function campoImagem(id) {
  return `<div class="campo-imagem">
    <label class="envio-imagem" for="${id}">${ic("i-imagem", 24)}<span data-rotulo>Enviar uma foto</span><span class="texto-ajuda">JPG, PNG ou WebP, horizontal, até 5 MB</span><input id="${id}" type="file" accept="image/jpeg,image/png,image/webp"></label>
    <button class="btn btn-link btn-sm" type="button" data-remover-imagem hidden>Remover foto</button>
  </div>`;
}

// ---------------------------------------------------------------------------
// Rotas (#nome/param1/param2)
// ---------------------------------------------------------------------------

const ROTAS = {};
/** registrarRota("catalogo", { papeis: [...], render: async (pagina, params) => {} }) */
function registrarRota(nome, definicao) { ROTAS[nome] = definicao; }

function rotaAtual() {
  const [nome, ...params] = decodeURIComponent(location.hash.replace(/^#/, "")).split("/");
  return { nome, params };
}
function ir(hash) {
  if (location.hash === hash) renderizarRota();
  else location.hash = hash;
}

let renderizacao = 0;
async function renderizarRota() {
  if (!estado.usuario) return;
  let { nome, params } = rotaAtual();
  const papel = estado.usuario.papel;
  if (!ROTAS[nome] || !ROTAS[nome].papeis.includes(papel)) {
    nome = rotaInicial(papel); params = [];
    history.replaceState(null, "", "#" + nome);
  }
  const minha = ++renderizacao;
  const pagina = document.getElementById("pagina");
  marcarMenu(ROTAS[nome].menu || nome);
  document.getElementById("conta-menu").hidden = true;
  try {
    await ROTAS[nome].render(pagina, params, () => minha === renderizacao);
  } catch (e) {
    if (minha === renderizacao) pagina.innerHTML = erroTela(e.message);
  }
  if (minha === renderizacao) {
    document.title = `${ROTAS[nome].titulo || "Início"} · Auditório Inteligente`;
  }
}
function rotaInicial(papel) {
  return { ORGANIZADOR: "visao", ASSISTENTE: "porta", PARTICIPANTE: "catalogo" }[papel] || "catalogo";
}

/** Botão "Tentar de novo" em qualquer tela de erro. */
document.addEventListener("click", (e) => { if (e.target.closest("[data-recarregar]")) renderizarRota(); });

/** CSV simples (abre no Excel em pt-BR com ; e BOM). */
function baixarCsv(nomeArquivo, cabecalhos, linhas) {
  const celula = (v) => `"${String(v ?? "").replace(/"/g, '""')}"`;
  const conteudo = "﻿" + [cabecalhos, ...linhas].map((l) => l.map(celula).join(";")).join("\r\n");
  const link = document.createElement("a");
  link.href = URL.createObjectURL(new Blob([conteudo], { type: "text/csv;charset=utf-8" }));
  link.download = nomeArquivo;
  link.click();
  setTimeout(() => URL.revokeObjectURL(link.href), 1000);
}
