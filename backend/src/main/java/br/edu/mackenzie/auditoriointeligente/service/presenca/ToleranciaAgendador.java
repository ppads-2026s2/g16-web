package br.edu.mackenzie.auditoriointeligente.service.presenca;

import br.edu.mackenzie.auditoriointeligente.model.Sessao;
import br.edu.mackenzie.auditoriointeligente.model.StatusEvento;
import br.edu.mackenzie.auditoriointeligente.repository.SessaoRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDateTime;

/**
 * A cada minuto, libera as vagas de quem não chegou nas sessões cuja tolerância de atraso acabou.
 * (A leitura de cartão na porta também confere isso, então nada depende só deste agendador.)
 * Desligue com app.tolerancia.agendador-ativo=false.
 */
@Component
@ConditionalOnProperty(name = "app.tolerancia.agendador-ativo", havingValue = "true", matchIfMissing = true)
public class ToleranciaAgendador {

    private static final Logger log = LoggerFactory.getLogger(ToleranciaAgendador.class);

    private final SessaoRepository sessaoRepository;
    private final PresencaService presencaService;
    private final Clock clock;

    public ToleranciaAgendador(SessaoRepository sessaoRepository, PresencaService presencaService, Clock clock) {
        this.sessaoRepository = sessaoRepository;
        this.presencaService = presencaService;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${app.tolerancia.intervalo-ms:60000}", initialDelayString = "${app.tolerancia.atraso-inicial-ms:30000}")
    public void liberarVagasVencidas() {
        LocalDateTime agora = LocalDateTime.now(clock);
        for (Sessao sessao : sessaoRepository.findComToleranciaPendente(agora.toLocalDate(), StatusEvento.CANCELADO)) {
            if (!sessao.deveLiberarVagasAutomaticamente(agora)) {
                continue;
            }
            try {
                int liberadas = presencaService.liberarSeToleranciaAcabou(sessao.getId());
                log.info("Tolerância encerrada na sessão {} ({}): {} vaga(s) liberada(s).",
                        sessao.getId(), sessao.getTitulo(), liberadas);
            } catch (RuntimeException e) {
                log.warn("Não foi possível liberar as vagas da sessão {}: {}", sessao.getId(), e.getMessage());
            }
        }
    }
}
