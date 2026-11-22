package br.edu.mackenzie.auditoriointeligente.controller;

import br.edu.mackenzie.auditoriointeligente.dto.CertificadoResponse;
import br.edu.mackenzie.auditoriointeligente.dto.ValidacaoCertificadoResponse;
import br.edu.mackenzie.auditoriointeligente.model.PapelUsuario;
import br.edu.mackenzie.auditoriointeligente.security.JwtConfig;
import br.edu.mackenzie.auditoriointeligente.security.UsuarioLogado;
import br.edu.mackenzie.auditoriointeligente.service.certificado.CertificadoService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Certificados: "Meus certificados" (logado) e a validação pública pelo código (QR Code).
 */
@RestController
public class CertificadoController {

    private final CertificadoService certificadoService;

    public CertificadoController(CertificadoService certificadoService) {
        this.certificadoService = certificadoService;
    }

    @GetMapping("/api/certificados/meus")
    public List<CertificadoResponse> meus(@AuthenticationPrincipal Jwt jwt) {
        return certificadoService.meus(UsuarioLogado.id(jwt));
    }

    /** PDF de um certificado da pessoa logada (organizador baixa qualquer um). */
    @GetMapping("/api/certificados/{id}/pdf")
    public ResponseEntity<byte[]> pdf(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        boolean organizador = PapelUsuario.ORGANIZADOR.name().equals(jwt.getClaimAsString(JwtConfig.CLAIM_PAPEL));
        return pdf(certificadoService.pdfDoUsuario(id, UsuarioLogado.id(jwt), organizador), "certificado-" + id + ".pdf",
                false);
    }

    /** Público: confere se o código existe e mostra os dados do certificado. */
    @GetMapping("/api/publico/certificados/{codigo}")
    public ValidacaoCertificadoResponse validar(@PathVariable String codigo) {
        return certificadoService.validar(codigo);
    }

    /** Público: PDF pelo código (o link que vai no e-mail). Abre no navegador. */
    @GetMapping("/api/publico/certificados/{codigo}/pdf")
    public ResponseEntity<byte[]> pdfPublico(@PathVariable String codigo) {
        return pdf(certificadoService.pdf(codigo), "certificado-" + codigo + ".pdf", true);
    }

    static ResponseEntity<byte[]> pdf(byte[] pdf, String nome, boolean abrirNoNavegador) {
        ContentDisposition disposicao = (abrirNoNavegador ? ContentDisposition.inline() : ContentDisposition.attachment())
                .filename(nome).build();
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposicao.toString())
                .body(pdf);
    }
}
