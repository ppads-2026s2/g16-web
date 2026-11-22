package br.edu.mackenzie.auditoriointeligente.service;

import br.edu.mackenzie.auditoriointeligente.dto.CatalogoEventoResponse;
import br.edu.mackenzie.auditoriointeligente.dto.CatalogoSessaoResponse;
import br.edu.mackenzie.auditoriointeligente.model.Espaco;
import br.edu.mackenzie.auditoriointeligente.model.Evento;
import br.edu.mackenzie.auditoriointeligente.model.Inscricao;
import br.edu.mackenzie.auditoriointeligente.model.Organizador;
import br.edu.mackenzie.auditoriointeligente.model.Predio;
import br.edu.mackenzie.auditoriointeligente.model.Sessao;
import br.edu.mackenzie.auditoriointeligente.model.StatusEvento;
import br.edu.mackenzie.auditoriointeligente.model.TipoEspaco;
import br.edu.mackenzie.auditoriointeligente.model.TipoSessao;
import br.edu.mackenzie.auditoriointeligente.repository.SessaoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Catálogo: o que o participante ainda pode se inscrever.
 * Aparecem só sessões que ainda não começaram, de eventos abertos (não cancelados nem encerrados).
 */
@Service
public class CatalogoService {

    /** Filtros opcionais do catálogo — qualquer campo nulo é ignorado. */
    public record Filtro(Long eventoId, TipoSessao tipo, LocalDate dataDe, LocalDate dataAte,
                         TipoEspaco tipoEspaco, String texto, boolean somenteComVagas) {

        boolean aceita(Sessao sessao) {
            if (eventoId != null && !eventoId.equals(sessao.getEvento().getId())) {
                return false;
            }
            if (tipo != null && tipo != sessao.getTipo()) {
                return false;
            }
            if (dataDe != null && sessao.getDataInicio().isBefore(dataDe)) {
                return false;
            }
            if (dataAte != null && sessao.getDataInicio().isAfter(dataAte)) {
                return false;
            }
            if (tipoEspaco != null && (sessao.getEspaco() == null || sessao.getEspaco().getTipo() != tipoEspaco)) {
                return false;
            }
            if (StringUtils.hasText(texto)) {
                String busca = texto.trim().toLowerCase(Locale.ROOT);
                String alvo = String.join(" ",
                        nulo(sessao.getTitulo()), nulo(sessao.getDescricao()), nulo(sessao.getNomePalestrante()),
                        nulo(sessao.getEvento().getTitulo()),
                        sessao.getEspaco() != null ? nulo(sessao.getEspaco().getNome()) : "")
                        .toLowerCase(Locale.ROOT);
                return alvo.contains(busca);
            }
            return true;
        }

        private static String nulo(String valor) {
            return valor == null ? "" : valor;
        }
    }

    private final SessaoRepository sessaoRepository;
    private final InscricaoService inscricaoService;
    private final Clock clock;

    public CatalogoService(SessaoRepository sessaoRepository,
                           InscricaoService inscricaoService, Clock clock) {
        this.sessaoRepository = sessaoRepository;
        this.inscricaoService = inscricaoService;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<CatalogoSessaoResponse> buscarSessoes(Filtro filtro, Long usuarioId) {
        LocalDateTime agora = LocalDateTime.now(clock);
        List<Sessao> sessoes = sessoesDisponiveis(agora).stream().filter(filtro::aceita).toList();

        List<Long> ids = sessoes.stream().map(Sessao::getId).toList();
        Map<Long, OcupacaoSessao> ocupacao = inscricaoService.ocupacaoPorSessao(ids);
        Map<Long, Inscricao> minhas = inscricaoService.ativasDoUsuarioPorSessao(usuarioId, ids);

        List<CatalogoSessaoResponse> resultado = new ArrayList<>();
        for (Sessao sessao : sessoes) {
            OcupacaoSessao ocup = ocupacao.get(sessao.getId());
            long vagasRestantes = ocup.vagasRestantes(sessao.getVagas());
            if (filtro.somenteComVagas() && vagasRestantes == 0 && !sessao.aceitaOnline()) {
                continue;
            }
            Inscricao minha = minhas.get(sessao.getId());
            Espaco espaco = sessao.getEspaco();
            Predio predio = espaco != null ? espaco.getPredio() : null;
            resultado.add(new CatalogoSessaoResponse(
                    sessao.getId(),
                    sessao.getEvento().getId(),
                    sessao.getEvento().getTitulo(),
                    sessao.getTitulo(),
                    sessao.getDescricao(),
                    sessao.getTipo(),
                    sessao.getDataInicio(),
                    sessao.getHoraInicio(),
                    sessao.getDataFim(),
                    sessao.getHoraFim(),
                    sessao.getEspaco() != null ? sessao.getEspaco().getNome() : null,
                    sessao.getEspaco() != null ? sessao.getEspaco().getTipo() : null,
                    sessao.getNomePalestrante(),
                    sessao.getVagas(),
                    vagasRestantes,
                    ocup.emEspera(),
                    sessao.aceitaPresencial() && ocup.lotada(sessao.getVagas()),
                    minha != null ? minha.getId() : null,
                    minha != null ? minha.getStatus() : null,
                    minha != null ? inscricaoService.posicaoNaFila(minha) : null,
                    sessao.getEvento().getImagemUrl(),
                    espaco != null ? espaco.getImagemUrl() : null,
                    sessao.getEvento().getOrganizador() != null ? sessao.getEvento().getOrganizador().getNome() : null,
                    predio != null ? predio.getNome() : null,
                    predio != null && predio.getCampus() != null ? predio.getCampus().getNome() : null,
                    sessao.aceitaPresencial(),
                    sessao.aceitaOnline(),
                    minha != null ? minha.getModo() : null,
                    sessao.getCargaHorariaEfetiva()));
        }
        return resultado;
    }

    /** Eventos que têm pelo menos uma sessão aberta para inscrição (para o filtro do catálogo). */
    @Transactional(readOnly = true)
    public List<CatalogoEventoResponse> listarEventos() {
        LocalDateTime agora = LocalDateTime.now(clock);
        Map<Long, List<Sessao>> sessoesPorEvento = sessoesDisponiveis(agora).stream()
                .collect(Collectors.groupingBy(s -> s.getEvento().getId(), LinkedHashMap::new, Collectors.toList()));
        return sessoesPorEvento.values().stream()
                .map(sessoesDoEvento -> {
                    Evento evento = sessoesDoEvento.get(0).getEvento();
                    Organizador organizador = evento.getOrganizador();
                    return new CatalogoEventoResponse(evento.getId(), evento.getTitulo(), evento.getDescricao(),
                            evento.getDataInicio(), evento.getDataFim(), sessoesDoEvento.size(),
                            evento.getImagemUrl(),
                            organizador != null ? organizador.getSigla() : null,
                            organizador != null ? organizador.getNome() : null);
                })
                .sorted(Comparator.comparing(CatalogoEventoResponse::dataInicio))
                .toList();
    }

    private List<Sessao> sessoesDisponiveis(LocalDateTime agora) {
        LocalDate hoje = agora.toLocalDate();
        return sessaoRepository.findNaoEncerradasDeEventosAtivos(hoje, StatusEvento.CANCELADO).stream()
                .filter(s -> s.getEvento().aceitaInscricoes(hoje))
                .filter(s -> !s.jaComecou(agora))
                .toList();
    }
}
