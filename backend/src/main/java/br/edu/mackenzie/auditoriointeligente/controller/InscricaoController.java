package br.edu.mackenzie.auditoriointeligente.controller;

import br.edu.mackenzie.auditoriointeligente.dto.InformarCodigoRequest;
import br.edu.mackenzie.auditoriointeligente.dto.InformarCodigoResponse;
import br.edu.mackenzie.auditoriointeligente.dto.InscricaoRequest;
import br.edu.mackenzie.auditoriointeligente.model.ModoParticipacao;
import br.edu.mackenzie.auditoriointeligente.service.presenca.CodigoPresencaService;
import br.edu.mackenzie.auditoriointeligente.dto.InscricaoResponse;
import br.edu.mackenzie.auditoriointeligente.dto.MinhaInscricaoResponse;
import br.edu.mackenzie.auditoriointeligente.model.Inscricao;
import br.edu.mackenzie.auditoriointeligente.model.StatusInscricao;
import br.edu.mackenzie.auditoriointeligente.security.UsuarioLogado;
import br.edu.mackenzie.auditoriointeligente.service.InscricaoService;
import br.edu.mackenzie.auditoriointeligente.service.PainelInscricoesService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Inscrição e cancelamento pelo próprio participante, e a área "Minhas inscrições". */
@RestController
@RequestMapping("/api/inscricoes")
public class InscricaoController {

    private final InscricaoService inscricaoService;
    private final PainelInscricoesService painelService;
    private final CodigoPresencaService codigoPresencaService;

    public InscricaoController(InscricaoService inscricaoService, PainelInscricoesService painelService,
                               CodigoPresencaService codigoPresencaService) {
        this.inscricaoService = inscricaoService;
        this.painelService = painelService;
        this.codigoPresencaService = codigoPresencaService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public InscricaoResponse inscrever(@AuthenticationPrincipal Jwt jwt, @RequestBody @Valid InscricaoRequest request) {
        Inscricao inscricao = inscricaoService.inscrever(request.sessaoId(), UsuarioLogado.id(jwt), request.modo(), null);
        Integer posicao = inscricaoService.posicaoNaFila(inscricao);
        String mensagem = inscricao.getStatus() == StatusInscricao.CONFIRMADA
                ? (inscricao.getModo() == ModoParticipacao.ONLINE
                    ? "Inscrição confirmada para assistir online! Durante a transmissão, digite os códigos mostrados "
                      + "em \"Minhas inscrições\" para validar sua presença."
                    : "Inscrição confirmada!")
                : "Sessão lotada: você entrou na fila de espera (posição " + posicao + "). "
                  + "Se abrir uma vaga, sua inscrição é confirmada automaticamente e você recebe um aviso.";
        return new InscricaoResponse(inscricao.getId(), request.sessaoId(), inscricao.getStatus(), inscricao.getModo(),
                posicao, mensagem);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancelar(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        inscricaoService.cancelarPeloParticipante(id, UsuarioLogado.id(jwt));
    }

    /** Sprint 4: participante online digita o código mostrado na transmissão. */
    @PostMapping("/{id}/codigo")
    public InformarCodigoResponse informarCodigo(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                                 @RequestBody @Valid InformarCodigoRequest request) {
        return codigoPresencaService.informar(id, request.codigo(), UsuarioLogado.id(jwt));
    }

    @GetMapping("/minhas")
    public List<MinhaInscricaoResponse> minhas(@AuthenticationPrincipal Jwt jwt) {
        return painelService.minhasInscricoes(UsuarioLogado.id(jwt));
    }
}
