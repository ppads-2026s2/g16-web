package br.edu.mackenzie.auditoriointeligente.service.material;

import br.edu.mackenzie.auditoriointeligente.dto.LinkDownloadResponse;
import br.edu.mackenzie.auditoriointeligente.model.Material;
import br.edu.mackenzie.auditoriointeligente.model.Sessao;
import br.edu.mackenzie.auditoriointeligente.model.Usuario;
import br.edu.mackenzie.auditoriointeligente.repository.MaterialRepository;
import br.edu.mackenzie.auditoriointeligente.repository.SessaoRepository;
import br.edu.mackenzie.auditoriointeligente.repository.UsuarioRepository;
import br.edu.mackenzie.auditoriointeligente.service.exception.RecursoNaoEncontradoException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Materiais da sessão (Sprint 4): fotos, PDF, apresentações PPTX e notas de texto (links da
 * gravação, referências). Ficam no bucket privado; só organizadores enviam, veem e baixam.
 */
@Service
public class MaterialService {

    public static final long TAMANHO_MAXIMO = 25L * 1024 * 1024;
    static final String MENSAGEM_ARQUIVO_INVALIDO =
            "Envie uma foto (JPG, PNG ou WebP), um PDF ou uma apresentação PPTX de até 25 MB.";
    static final int VALIDADE_LINK_SEGUNDOS = 300;

    private final MaterialRepository materialRepository;
    private final SessaoRepository sessaoRepository;
    private final UsuarioRepository usuarioRepository;
    private final ArmazenamentoPrivado armazenamento;
    private final Clock clock;

    public MaterialService(MaterialRepository materialRepository, SessaoRepository sessaoRepository,
                           UsuarioRepository usuarioRepository, ArmazenamentoPrivado armazenamento, Clock clock) {
        this.materialRepository = materialRepository;
        this.sessaoRepository = sessaoRepository;
        this.usuarioRepository = usuarioRepository;
        this.armazenamento = armazenamento;
        this.clock = clock;
    }

    /**
     * Com arquivo: confere o formato pelo conteúdo, manda para o bucket e registra.
     * Sem arquivo: vira uma NOTA (exige anotações).
     */
    @Transactional
    public Material enviar(Long sessaoId, MultipartFile arquivo, String titulo, String anotacoes, Long autorId) {
        Sessao sessao = sessaoRepository.findById(sessaoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Sessão não encontrada: " + sessaoId));
        Usuario autor = usuarioRepository.findById(autorId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário não encontrado: " + autorId));
        String tituloLimpo = limpar(titulo, 200);
        String anotacoesLimpas = StringUtils.hasText(anotacoes) ? anotacoes.trim() : null;
        Instant agora = clock.instant();

        if (arquivo == null || arquivo.isEmpty()) {
            if (anotacoesLimpas == null) {
                throw new IllegalArgumentException("Envie um arquivo ou escreva a nota (links, referências).");
            }
            return materialRepository.save(Material.nota(sessao, tituloLimpo, anotacoesLimpas, autor, agora));
        }
        if (arquivo.getSize() > TAMANHO_MAXIMO) {
            throw new IllegalArgumentException(MENSAGEM_ARQUIVO_INVALIDO);
        }
        byte[] conteudo;
        try {
            conteudo = arquivo.getBytes();
        } catch (IOException e) {
            throw new IllegalArgumentException(MENSAGEM_ARQUIVO_INVALIDO);
        }
        FormatoMaterial formato = FormatoMaterial.detectar(conteudo)
                .orElseThrow(() -> new IllegalArgumentException(MENSAGEM_ARQUIVO_INVALIDO));

        String caminho = "sessoes/" + sessaoId + "/" + UUID.randomUUID() + "." + formato.extensao();
        armazenamento.enviar(caminho, conteudo, formato.contentType());
        apagarSeDerErro(caminho);

        String nomeOriginal = nomeDoArquivo(arquivo.getOriginalFilename(), formato.extensao());
        return materialRepository.save(Material.arquivo(sessao, formato.tipo(),
                tituloLimpo != null ? tituloLimpo : nomeOriginal, nomeOriginal, caminho, formato.contentType(),
                conteudo.length, anotacoesLimpas, autor, agora));
    }

    @Transactional(readOnly = true)
    public List<Material> listar(Long sessaoId) {
        if (!sessaoRepository.existsById(sessaoId)) {
            throw new RecursoNaoEncontradoException("Sessão não encontrada: " + sessaoId);
        }
        return materialRepository.findBySessaoIdOrderByEnviadoEmDescIdDesc(sessaoId);
    }

    @Transactional
    public Material editar(Long materialId, String titulo, String anotacoes) {
        Material material = buscar(materialId);
        material.editar(limpar(titulo, 200), StringUtils.hasText(anotacoes) ? anotacoes.trim() : null);
        return material;
    }

    /** Apaga o registro e, depois do commit, o arquivo do bucket. */
    @Transactional
    public void excluir(Long materialId) {
        Material material = buscar(materialId);
        String caminho = material.getCaminho();
        materialRepository.delete(material);
        if (caminho != null) {
            depoisDoCommit(() -> armazenamento.apagar(caminho));
        }
    }

    @Transactional(readOnly = true)
    public LinkDownloadResponse linkDownload(Long materialId) {
        Material material = buscar(materialId);
        if (!material.temArquivo()) {
            throw new IllegalArgumentException("Esta nota não tem arquivo para baixar.");
        }
        String url = armazenamento.linkAssinado(material.getCaminho(), VALIDADE_LINK_SEGUNDOS, material.getNomeOriginal());
        return new LinkDownloadResponse(url, clock.instant().plusSeconds(VALIDADE_LINK_SEGUNDOS));
    }

    private Material buscar(Long id) {
        return materialRepository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Material não encontrado: " + id));
    }

    /** O arquivo já subiu: se o registro no banco falhar, apaga do bucket para não sobrar lixo. */
    private void apagarSeDerErro(String caminho) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status != STATUS_COMMITTED) {
                        armazenamento.apagar(caminho);
                    }
                }
            });
        }
    }

    private static void depoisDoCommit(Runnable acao) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    acao.run();
                }
            });
        } else {
            acao.run();
        }
    }

    /** Nome original só para exibir/baixar: sem pastas nem caracteres de controle. */
    static String nomeDoArquivo(String original, String extensao) {
        String nome = original == null ? "" : original.replace('\\', '/');
        nome = nome.substring(nome.lastIndexOf('/') + 1).replaceAll("[\\p{Cntrl}\"]", "").trim();
        if (nome.isEmpty()) {
            nome = "material." + extensao;
        }
        return nome.length() > 255 ? nome.substring(nome.length() - 255) : nome;
    }

    private static String limpar(String texto, int max) {
        if (!StringUtils.hasText(texto)) {
            return null;
        }
        String t = texto.trim();
        return t.length() > max ? t.substring(0, max) : t;
    }
}
