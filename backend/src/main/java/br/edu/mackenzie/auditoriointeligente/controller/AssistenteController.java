package br.edu.mackenzie.auditoriointeligente.controller;

import br.edu.mackenzie.auditoriointeligente.dto.AssistenteSessaoResponse;
import br.edu.mackenzie.auditoriointeligente.dto.CodigoPresencaRequest;
import br.edu.mackenzie.auditoriointeligente.dto.CodigoPresencaResponse;
import br.edu.mackenzie.auditoriointeligente.dto.ExtraRequest;
import br.edu.mackenzie.auditoriointeligente.dto.InscricaoNaPortaRequest;
import br.edu.mackenzie.auditoriointeligente.dto.ParticipantePortaResponse;
import br.edu.mackenzie.auditoriointeligente.dto.PresencaRequest;
import br.edu.mackenzie.auditoriointeligente.dto.PresencaResponse;
import br.edu.mackenzie.auditoriointeligente.security.UsuarioLogado;
import br.edu.mackenzie.auditoriointeligente.service.PainelInscricoesService;
import br.edu.mackenzie.auditoriointeligente.service.presenca.CodigoPresencaService;
import br.edu.mackenzie.auditoriointeligente.service.presenca.PresencaService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Porta do evento (monitor). ASSISTENTE ou ORGANIZADOR. É a mesma API usada pelo app do iPhone
 * (leitura NFC do cartão) e pela tela web do monitor.
 */
@RestController
@RequestMapping("/api/assistente")
public class AssistenteController {

    private final PainelInscricoesService painelService;
    private final PresencaService presencaService;
    private final CodigoPresencaService codigoPresencaService;

    public AssistenteController(PainelInscricoesService painelService, PresencaService presencaService,
                                CodigoPresencaService codigoPresencaService) {
        this.painelService = painelService;
        this.presencaService = presencaService;
        this.codigoPresencaService = codigoPresencaService;
    }

    /** Sessões de hoje (e as com porta aberta agora), para o monitor escolher onde está trabalhando. */
    @GetMapping("/sessoes")
    public List<AssistenteSessaoResponse> sessoesDoDia() {
        return painelService.sessoesDoDia();
    }

    /** Leitura do cartão (ou RA digitado): registra entrada/saída. Sempre 200 com o resultado e a cor. */
    @PostMapping("/sessoes/{sessaoId}/presencas")
    public PresencaResponse registrarPresenca(@AuthenticationPrincipal Jwt jwt, @PathVariable Long sessaoId,
                                              @RequestBody @Valid PresencaRequest request) {
        return presencaService.registrar(sessaoId, request, UsuarioLogado.id(jwt));
    }

    /** Busca por nome ou RA entre os inscritos da sessão (sem "busca": todos os não cancelados). */
    @GetMapping("/sessoes/{sessaoId}/participantes")
    public List<ParticipantePortaResponse> participantes(@PathVariable Long sessaoId,
                                                         @RequestParam(required = false) String busca) {
        return presencaService.participantes(sessaoId, busca);
    }

    /** Extra: chegou sem inscrição depois do início e sobrou vaga. Já registra a entrada. */
    @PostMapping("/sessoes/{sessaoId}/extras")
    @ResponseStatus(HttpStatus.CREATED)
    public PresencaResponse registrarExtra(@AuthenticationPrincipal Jwt jwt, @PathVariable Long sessaoId,
                                           @RequestBody @Valid ExtraRequest request) {
        return presencaService.registrarExtra(sessaoId, request, UsuarioLogado.id(jwt));
    }

    /** Antes do início: inscreve na hora quem tem conta (confirmada ou fila). */
    @PostMapping("/sessoes/{sessaoId}/inscricoes")
    @ResponseStatus(HttpStatus.CREATED)
    public PresencaResponse inscreverNaPorta(@AuthenticationPrincipal Jwt jwt, @PathVariable Long sessaoId,
                                             @RequestBody @Valid InscricaoNaPortaRequest request) {
        return presencaService.inscreverNaPorta(sessaoId, request, UsuarioLogado.id(jwt));
    }

    /** Gera um código de presença online para mostrar na transmissão. */
    @PostMapping("/sessoes/{sessaoId}/codigos")
    @ResponseStatus(HttpStatus.CREATED)
    public CodigoPresencaResponse gerarCodigo(@AuthenticationPrincipal Jwt jwt, @PathVariable Long sessaoId,
                                              @RequestBody(required = false) CodigoPresencaRequest request) {
        return codigoPresencaService.gerar(sessaoId, request != null ? request.validadeMinutos() : null,
                UsuarioLogado.id(jwt));
    }

    @GetMapping("/sessoes/{sessaoId}/codigos")
    public List<CodigoPresencaResponse> codigos(@PathVariable Long sessaoId) {
        return codigoPresencaService.listar(sessaoId);
    }
}
