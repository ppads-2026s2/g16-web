package br.edu.mackenzie.auditoriointeligente.service.imagem;

import br.edu.mackenzie.auditoriointeligente.service.exception.FalhaExternaException;
import br.edu.mackenzie.auditoriointeligente.service.exception.ServicoIndisponivelException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.URI;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Fotos de evento e de espaço, guardadas no Supabase Storage (bucket público).
 *
 * <p>O arquivo vai para o Storage pela API REST (sem SDK); no banco fica só o endereço público.
 * As chamadas usam a chave <i>service_role</i>, que fica só no servidor: o navegador nunca a vê.
 *
 * <p>Sem SUPABASE_URL e SUPABASE_SERVICE_ROLE_KEY configurados, o envio responde 503 e o resto do
 * sistema funciona normalmente (eventos e espaços simplesmente ficam sem foto).
 */
@Service
public class ImagemService {

    public static final long TAMANHO_MAXIMO = 5L * 1024 * 1024;
    public static final Set<String> PASTAS = Set.of("eventos", "espacos");

    static final String MENSAGEM_ARQUIVO_INVALIDO = "Envie uma imagem JPG, PNG ou WebP de até 5 MB.";
    static final String MENSAGEM_NAO_CONFIGURADO = "O envio de imagens não está configurado neste servidor.";
    static final String MENSAGEM_URL_INVALIDA = "Imagem inválida.";

    /** Caminho que o próprio sistema gera: pasta conhecida + UUID + extensão aceita. */
    private static final Pattern CAMINHO_VALIDO = Pattern.compile(
            "(eventos|espacos)/[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.(jpg|png|webp)");

    private static final Logger log = LoggerFactory.getLogger(ImagemService.class);

    private final String supabaseUrl;
    private final String chave;
    private final String bucket;
    private final RestClient restClient;

    @Autowired
    public ImagemService(@Value("${app.storage.supabase-url:}") String supabaseUrl,
                         @Value("${app.storage.service-role-key:}") String chave,
                         @Value("${app.storage.bucket:imagens}") String bucket) {
        this(supabaseUrl, chave, bucket, RestClient.builder().requestFactory(fabricaComTempoLimite()));
    }

    /** Usado nos testes, com um RestClient.Builder ligado a um servidor simulado. */
    ImagemService(String supabaseUrl, String chave, String bucket, RestClient.Builder builder) {
        this.supabaseUrl = semBarraNoFim(supabaseUrl);
        this.chave = chave == null ? "" : chave.trim();
        this.bucket = StringUtils.hasText(bucket) ? bucket.trim() : "imagens";
        this.restClient = builder.build();
    }

    public boolean configurado() {
        return StringUtils.hasText(supabaseUrl) && StringUtils.hasText(chave);
    }

    // ------------------------------------------------------------------
    // Envio
    // ------------------------------------------------------------------

    /**
     * Confere o arquivo, manda para o Storage e devolve o endereço público.
     * O nome no Storage é sempre gerado aqui ({pasta}/{UUID}.{extensão}); o nome original é ignorado.
     */
    public String enviar(MultipartFile arquivo, String pasta) {
        if (!configurado()) {
            throw new ServicoIndisponivelException(MENSAGEM_NAO_CONFIGURADO);
        }
        if (pasta == null || !PASTAS.contains(pasta)) {
            throw new IllegalArgumentException("Pasta inválida. Use \"eventos\" ou \"espacos\".");
        }
        if (arquivo == null || arquivo.isEmpty() || arquivo.getSize() > TAMANHO_MAXIMO) {
            throw new IllegalArgumentException(MENSAGEM_ARQUIVO_INVALIDO);
        }
        byte[] conteudo = lerBytes(arquivo);
        FormatoImagem formato = FormatoImagem.detectar(conteudo)
                .orElseThrow(() -> new IllegalArgumentException(MENSAGEM_ARQUIVO_INVALIDO));

        String caminho = pasta + "/" + UUID.randomUUID() + "." + formato.extensao();
        try {
            restClient.post()
                    .uri(URI.create(supabaseUrl + "/storage/v1/object/" + bucket + "/" + caminho))
                    .headers(headers -> {
                        autenticar(headers);
                        headers.set("Content-Type", formato.contentType());
                        headers.set("x-upsert", "false");
                    })
                    .body(conteudo)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException e) {
            log.warn("Falha ao enviar imagem para o Supabase Storage ({}): {}", caminho, e.getMessage());
            throw new FalhaExternaException("Não foi possível enviar a imagem agora. Tente de novo em instantes.", e);
        }
        return prefixoPublico() + caminho;
    }

    // ------------------------------------------------------------------
    // Gravar no evento / espaço
    // ------------------------------------------------------------------

    /**
     * Decide a imagem que o evento ou espaço deve ter depois de salvar.
     * <ul>
     *   <li>{@code enviada} preenchida: troca pela nova (só endereços deste bucket são aceitos).</li>
     *   <li>{@code remover} = true (e nada enviado): fica sem imagem.</li>
     *   <li>Nada enviado: mantém a atual. É o que garante que o front antigo, que não manda o
     *       campo, não apague a foto ao editar.</li>
     * </ul>
     */
    public String decidirImagem(String atual, String enviada, Boolean remover) {
        if (StringUtils.hasText(enviada)) {
            String nova = enviada.trim();
            if (nova.equals(atual)) {
                return atual;
            }
            validarEndereco(nova);
            return nova;
        }
        if (Boolean.TRUE.equals(remover)) {
            return null;
        }
        return atual;
    }

    /** Só aceita endereços públicos deste bucket, com o caminho no formato que o próprio sistema gera. */
    public void validarEndereco(String url) {
        if (!configurado() || url == null || !url.startsWith(prefixoPublico())) {
            throw new IllegalArgumentException(MENSAGEM_URL_INVALIDA);
        }
        String caminho = url.substring(prefixoPublico().length());
        if (!CAMINHO_VALIDO.matcher(caminho).matches()) {
            throw new IllegalArgumentException(MENSAGEM_URL_INVALIDA);
        }
    }

    /**
     * Se a imagem foi trocada ou removida, apaga o arquivo antigo do Storage.
     * Dentro de uma transação, só apaga depois do commit (se o salvamento falhar, a foto antiga
     * continua valendo). Falha ao apagar só gera log: nunca impede salvar.
     */
    public void apagarSeSubstituida(String antiga, String nova) {
        if (!StringUtils.hasText(antiga) || antiga.equals(nova)) {
            return;
        }
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    apagar(antiga);
                }
            });
        } else {
            apagar(antiga);
        }
    }

    private void apagar(String url) {
        if (!configurado() || !url.startsWith(prefixoPublico())) {
            return;
        }
        String caminho = url.substring(prefixoPublico().length());
        if (!CAMINHO_VALIDO.matcher(caminho).matches()) {
            return;
        }
        try {
            restClient.delete()
                    .uri(URI.create(supabaseUrl + "/storage/v1/object/" + bucket + "/" + caminho))
                    .headers(this::autenticar)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RuntimeException e) {
            log.warn("Não foi possível apagar a imagem antiga {} do Storage: {}", caminho, e.getMessage());
        }
    }

    // ------------------------------------------------------------------

    String prefixoPublico() {
        return supabaseUrl + "/storage/v1/object/public/" + bucket + "/";
    }

    /**
     * A chave vai sempre no cabeçalho "apikey". No "Authorization" só quando é a chave
     * service_role antiga (um JWT, começa com "eyJ"); as chaves novas (sb_secret_...) não são
     * JWT e o próprio Supabase monta a autorização a partir do "apikey".
     */
    private void autenticar(org.springframework.http.HttpHeaders headers) {
        headers.set("apikey", chave);
        if (chave.startsWith("eyJ")) {
            headers.setBearerAuth(chave);
        }
    }

    private static byte[] lerBytes(MultipartFile arquivo) {
        try {
            return arquivo.getBytes();
        } catch (IOException e) {
            throw new IllegalArgumentException(MENSAGEM_ARQUIVO_INVALIDO);
        }
    }

    private static String semBarraNoFim(String url) {
        if (url == null) {
            return "";
        }
        String limpa = url.trim();
        while (limpa.endsWith("/")) {
            limpa = limpa.substring(0, limpa.length() - 1);
        }
        return limpa;
    }

    private static SimpleClientHttpRequestFactory fabricaComTempoLimite() {
        SimpleClientHttpRequestFactory fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(5_000);
        fabrica.setReadTimeout(30_000);
        return fabrica;
    }
}
