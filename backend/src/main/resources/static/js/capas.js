/* ==========================================================================
   Auditório Inteligente · Capas ilustradas · v0.1
   Quando um evento ou espaço não tem foto (imagemUrl vazio), mostramos uma
   ilustração do tipo de espaço. Script comum (sem módulos), igual ao resto
   do front: basta incluir com <script src="capas.js"></script>.

   Uso:
     capaHtml({ imagemUrl, tipo: "FISICO", nome: "Auditório Ruy Barbosa" })
       -> "<img ...>" se houver foto, senão "<svg ...>" ilustrado
   ========================================================================== */
(function () {
  let contador = 0;
  const FUNDOS = [["#3B0B13", "#14060A"], ["#2D0F1A", "#0F0709"], ["#3A1410", "#160807"], ["#24121C", "#0C0609"]];
  const ROTULOS = { auditorio: "Auditório", sala: "Sala", lab: "Laboratório", online: "Online" };

  /** Descobre a ilustração a partir do TipoEspaco da API e do nome do espaço. */
  function tipoDaCapa(tipoEspaco, nome) {
    if (tipoEspaco === "ONLINE") return "online";
    const n = (nome || "").toLowerCase();
    if (/audit[oó]rio|anfiteatro|teatro/.test(n)) return "auditorio";
    if (/lab/.test(n)) return "lab";
    return "sala";
  }

  /** Variação estável por texto, para cards vizinhos não ficarem iguais. */
  function varianteDe(texto) {
    let h = 0;
    for (const c of String(texto || "")) h = (h * 31 + c.charCodeAt(0)) >>> 0;
    return h % FUNDOS.length;
  }

  function desenho(tipo) {
    let s = "";
    if (tipo === "auditorio") {
      s += '<rect x="130" y="22" width="140" height="64" rx="3" fill="#F6E7D8" opacity=".9"/><rect x="138" y="30" width="124" height="48" fill="url(#T)"/><rect x="0" y="92" width="400" height="10" fill="#5B1A12" opacity=".8"/>';
      for (let i = 0; i < 7; i++) {
        const ry = 26 + i * 15, w = 170 + i * 42, y = 104 + i * 15, cor = i % 2 ? "#9B0B2A" : "#B5121A";
        s += `<path d="M${200 - w / 2} ${y} Q200 ${y + ry * .55} ${200 + w / 2} ${y}" fill="none" stroke="${cor}" stroke-width="${8 + i * 1.3}" stroke-dasharray="${9 + i} ${3 + i * .4}" opacity="${.95 - i * .05}"/>`;
      }
      s += '<ellipse cx="200" cy="40" rx="190" ry="60" fill="url(#L)"/>';
    } else if (tipo === "sala") {
      s += '<rect width="400" height="80" fill="#E8D9CF" opacity=".16"/>';
      for (let i = 0; i < 6; i++) s += `<rect x="${12 + i * 66}" y="10" width="56" height="58" fill="#F4E9DF" opacity=".55"/>`;
      for (let r = 0; r < 3; r++) for (let c = 0; c < 4; c++) {
        const w = 64 + r * 10, x = 40 + c * (80 + r * 8) - r * 20, y = 108 + r * 36;
        s += `<rect x="${x}" y="${y}" width="${w}" height="${16 + r * 3}" rx="3" fill="#C9A877" opacity=".85"/><rect x="${x + 8}" y="${y + 20 + r * 3}" width="12" height="10" rx="2" fill="#2B2324"/><rect x="${x + w - 20}" y="${y + 20 + r * 3}" width="12" height="10" rx="2" fill="#2B2324"/>`;
      }
    } else if (tipo === "online") {
      const cores = ["#CC141D", "#C9A877", "#5FA9D3"];
      for (let r = 0; r < 2; r++) for (let c = 0; c < 3; c++) {
        const x = 44 + c * 108, y = 34 + r * 82, cor = cores[(r + c) % 3];
        s += `<rect x="${x}" y="${y}" width="96" height="70" rx="6" fill="#fff" opacity=".08" stroke="#fff" stroke-opacity=".15"/><circle cx="${x + 48}" cy="${y + 28}" r="12" fill="${cor}" opacity=".85"/><path d="M${x + 26} ${y + 62} a22 18 0 0 1 44 0" fill="${cor}" opacity=".6"/>`;
      }
      s += '<rect x="150" y="196" width="100" height="16" rx="8" fill="#CC141D"/>';
    } else {
      for (let r = 0; r < 3; r++) for (let c = 0; c < 5; c++) {
        const k = 1 + r * .25, x = 30 + c * 72 * k - r * 40, y = 50 + r * 52;
        s += `<rect x="${x}" y="${y}" width="${46 * k}" height="${30 * k}" rx="2" fill="#5FA9D3" opacity="${.35 + r * .15}"/><rect x="${x + 18 * k}" y="${y + 30 * k}" width="${10 * k}" height="${6 * k}" fill="#9A8E8F"/>`;
      }
    }
    return s;
  }

  /** SVG ilustrado. tipo: "auditorio" | "sala" | "lab" | "online". */
  function capaPadrao(tipo, variante) {
    const id = "capa" + (contador++);
    const [a, b] = FUNDOS[(variante || 0) % FUNDOS.length];
    const corpo = desenho(tipo).replace(/url\(#T\)/g, `url(#${id}t)`).replace(/url\(#L\)/g, `url(#${id}l)`);
    return `<svg viewBox="0 0 400 225" preserveAspectRatio="xMidYMid slice" aria-hidden="true" focusable="false"><defs>` +
      `<linearGradient id="${id}f" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="${a}"/><stop offset="1" stop-color="${b}"/></linearGradient>` +
      `<linearGradient id="${id}t" x1="0" x2="1"><stop offset="0" stop-color="#CC141D"/><stop offset="1" stop-color="#05547F"/></linearGradient>` +
      `<radialGradient id="${id}l"><stop offset="0" stop-color="#FFE9D6" stop-opacity=".22"/><stop offset="1" stop-color="#FFE9D6" stop-opacity="0"/></radialGradient>` +
      `</defs><rect width="400" height="225" fill="url(#${id}f)"/>${corpo}</svg>`;
  }

  /** Foto se houver imagemUrl; senão a ilustração do tipo de espaço. */
  function capaHtml({ imagemUrl, tipo, nome, alt } = {}) {
    if (imagemUrl) {
      const seguro = String(imagemUrl).replace(/"/g, "&quot;");
      const texto = String(alt || nome || "").replace(/"/g, "&quot;");
      return `<img src="${seguro}" alt="${texto}" loading="lazy" decoding="async">`;
    }
    const t = tipoDaCapa(tipo, nome);
    return capaPadrao(t, varianteDe(nome));
  }

  window.Capas = { capaHtml, capaPadrao, tipoDaCapa, ROTULOS };
})();
