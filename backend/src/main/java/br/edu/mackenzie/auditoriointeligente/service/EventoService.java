package br.edu.mackenzie.auditoriointeligente.service;

import br.edu.mackenzie.auditoriointeligente.model.Evento;
import br.edu.mackenzie.auditoriointeligente.model.Sessao;
import br.edu.mackenzie.auditoriointeligente.model.StatusEvento;
import br.edu.mackenzie.auditoriointeligente.repository.EventoRepository;
import br.edu.mackenzie.auditoriointeligente.repository.SessaoRepository;
import br.edu.mackenzie.auditoriointeligente.service.exception.RecursoNaoEncontradoException;
import br.edu.mackenzie.auditoriointeligente.service.exception.RegraDeNegocioException;
import br.edu.mackenzie.auditoriointeligente.service.imagem.ImagemService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class EventoService {

    private final EventoRepository eventoRepository;
    private final SessaoRepository sessaoRepository;
    private final InscricaoService inscricaoService;
    private final OrganizadorService organizadorService;
    private final ImagemService imagemService;

    public EventoService(EventoRepository eventoRepository, SessaoRepository sessaoRepository,
                         InscricaoService inscricaoService, OrganizadorService organizadorService,
                         ImagemService imagemService) {
        this.eventoRepository = eventoRepository;
        this.sessaoRepository = sessaoRepository;
        this.inscricaoService = inscricaoService;
        this.organizadorService = organizadorService;
        this.imagemService = imagemService;
    }

    public List<Evento> listarTodos() {
        return eventoRepository.findAll();
    }

    public Evento buscarPorId(Long id) {
        return eventoRepository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Evento não encontrado: " + id));
    }

    /** Cria o evento. organizadorId e imagemUrl são opcionais (ver EventoRequest). */
    public Evento criar(Evento evento, Long organizadorId, String imagemUrl) {
        validarPeriodo(evento);
        evento.setOrganizador(organizadorService.resolver(organizadorId, null));
        evento.setImagemUrl(imagemService.decidirImagem(null, imagemUrl, false));
        return eventoRepository.save(evento);
    }

    /**
     * Atualiza o evento. organizadorId nulo deixa o evento sem organizador; imagemUrl e
     * removerImagem nulos mantêm a foto atual (o front antigo não envia esses campos).
     */
    public Evento atualizar(Long id, Evento dadosAtualizados, Long organizadorId,
                            String imagemUrl, Boolean removerImagem) {
        Evento existente = buscarPorId(id);
        validarPeriodo(dadosAtualizados);
        existente.setTitulo(dadosAtualizados.getTitulo());
        existente.setDescricao(dadosAtualizados.getDescricao());
        existente.setDataInicio(dadosAtualizados.getDataInicio());
        existente.setDataFim(dadosAtualizados.getDataFim());
        existente.setOrganizador(organizadorService.resolver(organizadorId, existente.getOrganizador()));

        String imagemAntiga = existente.getImagemUrl();
        existente.setImagemUrl(imagemService.decidirImagem(imagemAntiga, imagemUrl, removerImagem));
        Evento salvo = eventoRepository.save(existente);
        imagemService.apagarSeSubstituida(imagemAntiga, salvo.getImagemUrl());
        return salvo;
    }

    /**
     * Sprint 3: ao cancelar, todas as inscrições ativas das sessões do evento são canceladas e
     * cada participante recebe notificação + e-mail com o motivo (o TODO da Sprint 2).
     */
    @Transactional
    public void excluirOuCancelar(Long id, String motivoCancelamento) {
        Evento evento = buscarPorId(id);
        List<Sessao> sessoesDoEvento = sessaoRepository.findByEventoId(id);
        LocalDateTime agora = LocalDateTime.now();

        boolean algumaSessaoJaComecou = sessoesDoEvento.stream().anyMatch(s -> s.jaComecou(agora));
        if (algumaSessaoJaComecou) {
            throw new RegraDeNegocioException(
                    "Não é possível excluir ou cancelar o evento '" + evento.getTitulo()
                            + "': ele já possui sessão(ões) iniciada(s) ou concluída(s).");
        }

        boolean podeTerInscritos = !sessoesDoEvento.isEmpty();
        if (podeTerInscritos) {
            evento.cancelar(motivoCancelamento, Instant.now());
            eventoRepository.save(evento);
            inscricaoService.cancelarTodasDoEvento(evento, motivoCancelamento);
        } else {
            eventoRepository.delete(evento);
            imagemService.apagarSeSubstituida(evento.getImagemUrl(), null);
        }
    }

    private void validarPeriodo(Evento evento) {
        if (evento.getDataFim().isBefore(evento.getDataInicio())) {
            throw new IllegalArgumentException("A data de término do evento deve ser depois (ou igual) à data de início.");
        }
    }

    public String calcularStatusExibicao(Evento evento, LocalDate hoje) {
        if (evento.getStatus() == StatusEvento.CANCELADO) {
            return "CANCELADO";
        }
        if (hoje.isAfter(evento.getDataFim())) {
            return "ENCERRADO";
        }
        return "ABERTO";
    }
}