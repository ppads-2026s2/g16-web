package br.edu.mackenzie.auditoriointeligente.controller;

import br.edu.mackenzie.auditoriointeligente.dto.CertificadoResponse;
import br.edu.mackenzie.auditoriointeligente.dto.EmissaoCertificadosResponse;
import br.edu.mackenzie.auditoriointeligente.dto.LiberarVagasResponse;
import br.edu.mackenzie.auditoriointeligente.dto.LinkDownloadResponse;
import br.edu.mackenzie.auditoriointeligente.dto.MaterialEdicaoRequest;
import br.edu.mackenzie.auditoriointeligente.dto.MaterialResponse;
import br.edu.mackenzie.auditoriointeligente.dto.RelatorioParticipantesResponse;
import br.edu.mackenzie.auditoriointeligente.dto.RelatorioSessoesResponse;
import br.edu.mackenzie.auditoriointeligente.dto.SessaoResponse;
import br.edu.mackenzie.auditoriointeligente.dto.ToleranciaRequest;
import br.edu.mackenzie.auditoriointeligente.dto.VoluntarioRequest;
import br.edu.mackenzie.auditoriointeligente.dto.VoluntarioResponse;
import br.edu.mackenzie.auditoriointeligente.security.UsuarioLogado;
import br.edu.mackenzie.auditoriointeligente.service.certificado.CertificadoPdf;
import br.edu.mackenzie.auditoriointeligente.service.certificado.CertificadoService;
import br.edu.mackenzie.auditoriointeligente.service.certificado.VoluntarioService;
import br.edu.mackenzie.auditoriointeligente.service.material.MaterialService;
import br.edu.mackenzie.auditoriointeligente.service.presenca.PresencaService;
import br.edu.mackenzie.auditoriointeligente.service.relatorio.FormatosRelatorio;
import br.edu.mackenzie.auditoriointeligente.service.relatorio.RelatorioService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

/**
 * Sprint 4 — telas do organizador (só ORGANIZADOR, por estar em /api/gestao):
 * tolerância de atraso, materiais, voluntários, certificados e relatórios.
 */
@RestController
@RequestMapping("/api/gestao")
public class GestaoSprint4Controller {

    private static final MediaType CSV = new MediaType("text", "csv", StandardCharsets.UTF_8);

    private final PresencaService presencaService;
    private final MaterialService materialService;
    private final VoluntarioService voluntarioService;
    private final CertificadoService certificadoService;
    private final RelatorioService relatorioService;
    private final FormatosRelatorio formatos;
    private final CertificadoPdf certificadoPdf;

    public GestaoSprint4Controller(PresencaService presencaService, MaterialService materialService,
                                   VoluntarioService voluntarioService, CertificadoService certificadoService,
                                   RelatorioService relatorioService, FormatosRelatorio formatos,
                                   CertificadoPdf certificadoPdf) {
        this.presencaService = presencaService;
        this.materialService = materialService;
        this.voluntarioService = voluntarioService;
        this.certificadoService = certificadoService;
        this.relatorioService = relatorioService;
        this.formatos = formatos;
        this.certificadoPdf = certificadoPdf;
    }

    // ------------------------------------------------------------------
    // Tolerância de atraso
    // ------------------------------------------------------------------

    @PutMapping("/sessoes/{sessaoId}/tolerancia")
    public SessaoResponse definirTolerancia(@PathVariable Long sessaoId, @RequestBody @Valid ToleranciaRequest request) {
        return SessaoResponse.de(presencaService.definirTolerancia(sessaoId, request.ativa(), request.minutos()));
    }

    /** Botão "Liberar vagas de quem não chegou" (depois do início). */
    @PostMapping("/sessoes/{sessaoId}/liberar-vagas")
    public LiberarVagasResponse liberarVagas(@PathVariable Long sessaoId) {
        int liberadas = presencaService.liberarVagas(sessaoId);
        return new LiberarVagasResponse(liberadas, liberadas == 0
                ? "Todos os inscritos já chegaram: nenhuma vaga para liberar."
                : liberadas + " vaga(s) liberada(s). Quem não chegou foi avisado e pode entrar como extra se ainda houver vaga.");
    }

    // ------------------------------------------------------------------
    // Materiais
    // ------------------------------------------------------------------

    @GetMapping("/sessoes/{sessaoId}/materiais")
    public List<MaterialResponse> materiais(@PathVariable Long sessaoId) {
        return materialService.listar(sessaoId).stream().map(MaterialResponse::de).toList();
    }

    /** multipart/form-data: arquivo (opcional), titulo, anotacoes. Sem arquivo = nota de texto. */
    @PostMapping(value = "/sessoes/{sessaoId}/materiais", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public MaterialResponse enviarMaterial(@AuthenticationPrincipal Jwt jwt, @PathVariable Long sessaoId,
                                           @RequestPart(name = "arquivo", required = false) MultipartFile arquivo,
                                           @RequestParam(required = false) String titulo,
                                           @RequestParam(required = false) String anotacoes) {
        return MaterialResponse.de(materialService.enviar(sessaoId, arquivo, titulo, anotacoes, UsuarioLogado.id(jwt)));
    }

    @PutMapping("/materiais/{materialId}")
    public MaterialResponse editarMaterial(@PathVariable Long materialId, @RequestBody @Valid MaterialEdicaoRequest request) {
        return MaterialResponse.de(materialService.editar(materialId, request.titulo(), request.anotacoes()));
    }

    @DeleteMapping("/materiais/{materialId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluirMaterial(@PathVariable Long materialId) {
        materialService.excluir(materialId);
    }

    /** Link temporário (5 min) para baixar o arquivo do bucket privado. */
    @GetMapping("/materiais/{materialId}/download")
    public LinkDownloadResponse baixarMaterial(@PathVariable Long materialId) {
        return materialService.linkDownload(materialId);
    }

    // ------------------------------------------------------------------
    // Voluntários
    // ------------------------------------------------------------------

    @GetMapping("/sessoes/{sessaoId}/voluntarios")
    public List<VoluntarioResponse> voluntarios(@PathVariable Long sessaoId) {
        return voluntarioService.listar(sessaoId);
    }

    @PostMapping("/sessoes/{sessaoId}/voluntarios")
    public VoluntarioResponse marcarVoluntario(@AuthenticationPrincipal Jwt jwt, @PathVariable Long sessaoId,
                                               @RequestBody @Valid VoluntarioRequest request) {
        return voluntarioService.marcar(sessaoId, request.usuarioId(), request.funcao(), UsuarioLogado.id(jwt));
    }

    @DeleteMapping("/sessoes/{sessaoId}/voluntarios/{usuarioId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void desmarcarVoluntario(@PathVariable Long sessaoId, @PathVariable Long usuarioId) {
        voluntarioService.desmarcar(sessaoId, usuarioId);
    }

    // ------------------------------------------------------------------
    // Certificados
    // ------------------------------------------------------------------

    @PostMapping("/sessoes/{sessaoId}/certificados")
    public EmissaoCertificadosResponse emitirCertificados(@AuthenticationPrincipal Jwt jwt, @PathVariable Long sessaoId) {
        return certificadoService.emitirDaSessao(sessaoId, UsuarioLogado.id(jwt));
    }

    /**
     * Prévia do modelo de certificado com dados de exemplo (PDF). GET = modelo atual;
     * POST com o HTML no corpo (text/html) = testa um modelo novo sem publicar.
     */
    @GetMapping("/certificados/modelo/previa")
    public ResponseEntity<byte[]> previaModelo(@RequestParam(defaultValue = "false") boolean voluntario) {
        return CertificadoController.pdf(certificadoPdf.previa(null, voluntario), "previa-certificado.pdf", true);
    }

    @PostMapping(value = "/certificados/modelo/previa", consumes = {MediaType.TEXT_HTML_VALUE, MediaType.TEXT_PLAIN_VALUE})
    public ResponseEntity<byte[]> previaModeloNovo(@RequestBody String modeloHtml,
                                                   @RequestParam(defaultValue = "false") boolean voluntario) {
        return CertificadoController.pdf(certificadoPdf.previa(modeloHtml, voluntario), "previa-certificado.pdf", true);
    }

    @GetMapping("/sessoes/{sessaoId}/certificados")
    public List<CertificadoResponse> certificadosDaSessao(@PathVariable Long sessaoId) {
        return certificadoService.daSessao(sessaoId);
    }

    // ------------------------------------------------------------------
    // Relatórios (formato = json | csv | pdf)
    // ------------------------------------------------------------------

    @GetMapping("/relatorios/sessoes")
    public ResponseEntity<?> relatorioSessoes(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim,
            @RequestParam(required = false) Long eventoId,
            @RequestParam(required = false) Long organizadorId,
            @RequestParam(defaultValue = "json") String formato) {
        RelatorioSessoesResponse relatorio = relatorioService.sessoes(inicio, fim, eventoId, organizadorId);
        return switch (formato.toLowerCase()) {
            case "csv" -> arquivo(formatos.csvSessoes(relatorio), CSV, "relatorio-sessoes.csv");
            case "pdf" -> arquivo(formatos.pdfSessoes(relatorio), MediaType.APPLICATION_PDF, "relatorio-sessoes.pdf");
            case "json" -> ResponseEntity.ok(relatorio);
            default -> throw new IllegalArgumentException("Formato inválido. Use json, csv ou pdf.");
        };
    }

    @GetMapping("/relatorios/sessoes/{sessaoId}/participantes")
    public ResponseEntity<?> relatorioParticipantes(@PathVariable Long sessaoId,
                                                    @RequestParam(defaultValue = "json") String formato) {
        RelatorioParticipantesResponse relatorio = relatorioService.participantes(sessaoId);
        String nome = "participantes-sessao-" + sessaoId;
        return switch (formato.toLowerCase()) {
            case "csv" -> arquivo(formatos.csvParticipantes(relatorio), CSV, nome + ".csv");
            case "pdf" -> arquivo(formatos.pdfParticipantes(relatorio), MediaType.APPLICATION_PDF, nome + ".pdf");
            case "json" -> ResponseEntity.ok(relatorio);
            default -> throw new IllegalArgumentException("Formato inválido. Use json, csv ou pdf.");
        };
    }

    static ResponseEntity<byte[]> arquivo(byte[] conteudo, MediaType tipo, String nome) {
        return ResponseEntity.ok()
                .contentType(tipo)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(nome).build().toString())
                .body(conteudo);
    }
}
