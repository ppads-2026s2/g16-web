package br.edu.mackenzie.auditoriointeligente.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.edu.mackenzie.auditoriointeligente.model.Espaco;
import br.edu.mackenzie.auditoriointeligente.model.StatusEspaco;
import br.edu.mackenzie.auditoriointeligente.model.TipoEspaco;
import br.edu.mackenzie.auditoriointeligente.repository.EspacoRepository;
import br.edu.mackenzie.auditoriointeligente.repository.SessaoRepository;
import br.edu.mackenzie.auditoriointeligente.service.exception.RecursoNaoEncontradoException;
import br.edu.mackenzie.auditoriointeligente.service.exception.RegraDeNegocioException;
import br.edu.mackenzie.auditoriointeligente.service.imagem.ImagemService;

@Service
public class EspacoService {

    /** Físicos/híbridos antes dos online; entre os físicos, menor capacidade primeiro; depois nome. */
    private static final Comparator<Espaco> ORDEM_DISPONIVEIS = Comparator
            .comparing((Espaco espaco) -> !espaco.participaDeChecagemDeConflito())
            .thenComparing(Espaco::getCapacidade, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(Espaco::getNome, String.CASE_INSENSITIVE_ORDER);

    private final EspacoRepository espacoRepository;
    private final SessaoRepository sessaoRepository;
    private final ImagemService imagemService;

    public EspacoService(EspacoRepository espacoRepository, SessaoRepository sessaoRepository,
                         ImagemService imagemService) {
        this.espacoRepository = espacoRepository;
        this.sessaoRepository = sessaoRepository;
        this.imagemService = imagemService;
    }

    public List<Espaco> listarTodos() {
        return espacoRepository.findAll();
    }

    public Espaco buscarPorId(Long id) {
        return espacoRepository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Espaço não encontrado: " + id));
    }

    /** Cria o espaço. imagemUrl é opcional (endereço devolvido por POST /api/imagens). */
    public Espaco criar(Espaco espaco, String imagemUrl) {
        validarCamposConforme(espaco);
        validarNomeUnico(espaco, null);
        if (espaco.getStatus() == null) {
            espaco.setStatus(StatusEspaco.ATIVO);
        }
        espaco.setImagemUrl(imagemService.decidirImagem(null, imagemUrl, false));
        return espacoRepository.save(espaco);
    }

    /** Atualiza o espaço. imagemUrl e removerImagem nulos mantêm a foto atual. */
    public Espaco atualizar(Long id, Espaco dadosAtualizados, String imagemUrl, Boolean removerImagem) {
        Espaco existente = buscarPorId(id);
        validarCamposConforme(dadosAtualizados);
        validarNomeUnico(dadosAtualizados, id);

        existente.setNome(dadosAtualizados.getNome());
        existente.setTipo(dadosAtualizados.getTipo());
        existente.setPredio(dadosAtualizados.getPredio());
        existente.setCapacidade(dadosAtualizados.getCapacidade());
        existente.setRecursos(dadosAtualizados.getRecursos());
        existente.setPlataformaOnline(dadosAtualizados.getPlataformaOnline());
        existente.setLinkOnline(dadosAtualizados.getLinkOnline());
        existente.setStatus(dadosAtualizados.getStatus());
        existente.setObservacao(dadosAtualizados.getObservacao());

        String imagemAntiga = existente.getImagemUrl();
        existente.setImagemUrl(imagemService.decidirImagem(imagemAntiga, imagemUrl, removerImagem));
        Espaco salvo = espacoRepository.save(existente);
        imagemService.apagarSeSubstituida(imagemAntiga, salvo.getImagemUrl());
        return salvo;
    }

    public void excluir(Long id) {
        Espaco existente = buscarPorId(id);
        espacoRepository.delete(existente);
        imagemService.apagarSeSubstituida(existente.getImagemUrl(), null);
    }

    /**
     * Consulta de disponibilidade (F03): espaços ATIVOS sem sessão com período sobreposto a
     * [inicio, fim), com a mesma regra do EXCLUDE do banco e da checagem da SessaoService.
     *
     * <ul>
     *   <li>capacidadeMinima (opcional) filtra físicos e híbridos. Online sempre aparece:
     *       não tem conflito de horário nem limite físico.</li>
     *   <li>ignorarSessaoId (opcional): a sessão em edição não conta como conflito com ela mesma.</li>
     *   <li>Ordem: físicos e híbridos do menor ao maior (o menor que serve primeiro), depois os online.</li>
     * </ul>
     */
    @Transactional(readOnly = true)
    public List<Espaco> disponiveis(LocalDateTime inicio, LocalDateTime fim,
                                    Integer capacidadeMinima, Long ignorarSessaoId) {
        if (inicio == null || fim == null || !fim.isAfter(inicio)) {
            throw new IllegalArgumentException("Período inválido: o fim precisa ser depois do início.");
        }
        if (capacidadeMinima != null && capacidadeMinima <= 0) {
            throw new IllegalArgumentException("A capacidade mínima precisa ser maior que zero.");
        }

        Set<Long> ocupados = new HashSet<>(sessaoRepository.findEspacosOcupados(
                inicio, fim, ignorarSessaoId != null ? ignorarSessaoId : -1L));

        return espacoRepository.findByStatus(StatusEspaco.ATIVO).stream()
                .filter(espaco -> !espaco.participaDeChecagemDeConflito() || !ocupados.contains(espaco.getId()))
                .filter(espaco -> !espaco.participaDeChecagemDeConflito()
                        || capacidadeMinima == null
                        || (espaco.getCapacidade() != null && espaco.getCapacidade() >= capacidadeMinima))
                .sorted(ORDEM_DISPONIVEIS)
                .toList();
    }

    private void validarCamposConforme(Espaco espaco) {
        if (espaco.getTipo() == null) {
            throw new IllegalArgumentException("Tipo do espaço é obrigatório.");
        }

        boolean precisaDeInfraFisica = espaco.getTipo() != TipoEspaco.ONLINE;
        boolean precisaDePlataformaOnline = espaco.getTipo() != TipoEspaco.FISICO;

        if (precisaDeInfraFisica && espaco.getPredio() == null) {
            throw new IllegalArgumentException(
                    "Prédio é obrigatório para espaços do tipo " + espaco.getTipo() + ".");
        }
        if (precisaDeInfraFisica && (espaco.getCapacidade() == null || espaco.getCapacidade() <= 0)) {
            throw new IllegalArgumentException(
                    "Capacidade (maior que zero) é obrigatória para espaços do tipo " + espaco.getTipo() + ".");
        }
        if (precisaDePlataformaOnline
                && (espaco.getPlataformaOnline() == null || espaco.getPlataformaOnline().isBlank())) {
            throw new IllegalArgumentException(
                    "Plataforma online é obrigatória para espaços do tipo " + espaco.getTipo() + ".");
        }
    }

    private void validarNomeUnico(Espaco espaco, Long idAtual) {
        Espaco duplicado = (espaco.getPredio() != null
                ? espacoRepository.findByNomeIgnoreCaseAndPredioId(espaco.getNome(), espaco.getPredio().getId())
                : espacoRepository.findByNomeIgnoreCaseAndPredioIsNull(espaco.getNome()))
                .orElse(null);

        boolean conflitaComOutroRegistro = duplicado != null
                && (idAtual == null || !duplicado.getId().equals(idAtual));

        if (conflitaComOutroRegistro) {
            throw new RegraDeNegocioException(
                    "Já existe um espaço chamado '" + espaco.getNome() + "' nesse mesmo local.");
        }
    }

    public String calcularStatusExibicao(Espaco espaco, LocalDateTime agora) {
        if (espaco.getStatus() == StatusEspaco.INATIVO) {
            return "INATIVO";
        }
        LocalDate dataRef = agora.toLocalDate();
        LocalTime horaRef = agora.toLocalTime();
        boolean emAndamento = !sessaoRepository
                .findSessoesEmAndamento(espaco.getId(), dataRef, horaRef)
                .isEmpty();
        return emAndamento ? "OCUPADO" : "ATIVO";
    }
}