package br.edu.mackenzie.auditoriointeligente.service.material;

import br.edu.mackenzie.auditoriointeligente.service.exception.FalhaExternaException;
import br.edu.mackenzie.auditoriointeligente.service.exception.ServicoIndisponivelException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * Bucket PRIVADO do Supabase Storage para os materiais das sessões. Nada aqui tem endereço
 * público: para baixar, o sistema gera um link assinado que vale poucos minutos.
 * Usa as mesmas variáveis do envio de imagens (SUPABASE_URL e SUPABASE_SERVICE_ROLE_KEY);
 * o bucket é SUPABASE_BUCKET_MATERIAIS (padrão "materiais").
 */
@Component
public class ArmazenamentoPrivado {

    static final String MENSAGEM_NAO_CONFIGURADO = "O envio de materiais não está configurado neste servidor.";
    private static final Logger log = LoggerFactory.getLogger(ArmazenamentoPrivado.class);

    private final String supabaseUrl;
    private final String chave;
    private final String bucket;
    private final RestClient restClient;

    @Autowired
    public ArmazenamentoPrivado(@Value("${app.storage.supabase-url:}") String supabaseUrl,
                                @Value("${app.storage.service-role-key:}") String chave,
                                @Value("${app.storage.bucket-materiais:materiais}") String bucket) {
        this(supabaseUrl, chave, bucket, RestClient.builder().requestFactory(fabrica()));
    }

    ArmazenamentoPrivado(String supabaseUrl, String chave, String bucket, RestClient.Builder builder) {
        String url = supabaseUrl == null ? "" : supabaseUrl.trim();
        while (url.endsWith("/")) {
            url = url.substring(0, url.length() - 1);
        }
        this.supabaseUrl = url;
        this.chave = chave == null ? "" : chave.trim();
        this.bucket = StringUtils.hasText(bucket) ? bucket.trim() : "materiais";
        this.restClient = builder.build();
    }

    public boolean configurado() {
        return StringUtils.hasText(supabaseUrl) && StringUtils.hasText(chave);
    }

    public void enviar(String caminho, byte[] conteudo, String contentType) {
        exigirConfigurado();
        try {
            restClient.post()
                    .uri(URI.create(supabaseUrl + "/storage/v1/object/" + bucket + "/" + caminho))
                    .headers(h -> {
                        autenticar(h);
                        h.set("Content-Type", contentType);
                        h.set("x-upsert", "false");
                    })
                    .body(conteudo)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException e) {
            log.warn("Falha ao enviar material para o Storage ({}): {}", caminho, e.getMessage());
            throw new FalhaExternaException("Não foi possível enviar o arquivo agora. Tente de novo em instantes.", e);
        }
    }

    /** Link temporário para baixar (o navegador baixa com o nome original). */
    public String linkAssinado(String caminho, int segundos, String nomeDownload) {
        exigirConfigurado();
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> resposta = restClient.post()
                    .uri(URI.create(supabaseUrl + "/storage/v1/object/sign/" + bucket + "/" + caminho))
                    .headers(this::autenticar)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("expiresIn", segundos))
                    .retrieve()
                    .body(Map.class);
            Object assinado = resposta == null ? null : resposta.get("signedURL");
            if (assinado == null) {
                throw new FalhaExternaException("O Storage não devolveu o link do arquivo.", null);
            }
            String link = supabaseUrl + "/storage/v1" + assinado;
            if (StringUtils.hasText(nomeDownload)) {
                link += (link.contains("?") ? "&" : "?") + "download="
                        + URLEncoder.encode(nomeDownload, StandardCharsets.UTF_8);
            }
            return link;
        } catch (RestClientException e) {
            log.warn("Falha ao gerar link do material {}: {}", caminho, e.getMessage());
            throw new FalhaExternaException("Não foi possível gerar o link do arquivo agora.", e);
        }
    }

    /** Falha ao apagar só gera log. */
    public void apagar(String caminho) {
        if (!configurado() || !StringUtils.hasText(caminho)) {
            return;
        }
        try {
            restClient.delete()
                    .uri(URI.create(supabaseUrl + "/storage/v1/object/" + bucket + "/" + caminho))
                    .headers(this::autenticar)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RuntimeException e) {
            log.warn("Não foi possível apagar o material {} do Storage: {}", caminho, e.getMessage());
        }
    }

    private void exigirConfigurado() {
        if (!configurado()) {
            throw new ServicoIndisponivelException(MENSAGEM_NAO_CONFIGURADO);
        }
    }

    private void autenticar(HttpHeaders headers) {
        headers.set("apikey", chave);
        if (chave.startsWith("eyJ")) {
            headers.setBearerAuth(chave);
        }
    }

    private static SimpleClientHttpRequestFactory fabrica() {
        SimpleClientHttpRequestFactory fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(5_000);
        fabrica.setReadTimeout(60_000);
        return fabrica;
    }
}
