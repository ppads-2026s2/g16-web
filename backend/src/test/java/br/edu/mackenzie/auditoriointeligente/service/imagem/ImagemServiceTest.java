package br.edu.mackenzie.auditoriointeligente.service.imagem;

import br.edu.mackenzie.auditoriointeligente.service.exception.FalhaExternaException;
import br.edu.mackenzie.auditoriointeligente.service.exception.ServicoIndisponivelException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class ImagemServiceTest {

    private static final String SUPABASE = "https://projeto.supabase.co";
    private static final String CHAVE_JWT = "eyJchave-service-role";
    private static final String PREFIXO = SUPABASE + "/storage/v1/object/public/imagens/";
    private static final String UUID_EXEMPLO = "0b8f7c3e-1d2a-4c5b-9e6f-7a8b9c0d1e2f";

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 0, 0};
    private static final byte[] JPG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0};
    private static final byte[] WEBP = {'R', 'I', 'F', 'F', 1, 2, 3, 4, 'W', 'E', 'B', 'P', 'V', 'P'};
    private static final byte[] PDF = {'%', 'P', 'D', 'F', '-', '1', '.', '7'};
    private static final byte[] GIF = {'G', 'I', 'F', '8', '9', 'a'};

    private RestClient.Builder builder;
    private MockRestServiceServer servidor;
    private ImagemService servico;

    @BeforeEach
    void configurar() {
        builder = RestClient.builder();
        servidor = MockRestServiceServer.bindTo(builder).build();
        servico = new ImagemService(SUPABASE + "/", CHAVE_JWT, "imagens", builder);
    }

    // ------------------------------------------------------------------
    // Formato pelos primeiros bytes
    // ------------------------------------------------------------------

    @Test
    void reconheceJpgPngEWebpPelosPrimeirosBytes() {
        assertThat(FormatoImagem.detectar(JPG)).contains(FormatoImagem.JPG);
        assertThat(FormatoImagem.detectar(PNG)).contains(FormatoImagem.PNG);
        assertThat(FormatoImagem.detectar(WEBP)).contains(FormatoImagem.WEBP);
        assertThat(FormatoImagem.detectar(GIF)).isEmpty();
        assertThat(FormatoImagem.detectar(PDF)).isEmpty();
        assertThat(FormatoImagem.detectar(new byte[0])).isEmpty();
    }

    // ------------------------------------------------------------------
    // Envio
    // ------------------------------------------------------------------

    @Test
    void enviaParaOStorageEDevolveOEnderecoPublico() {
        servidor.expect(requestTo(matchesPattern(
                        SUPABASE + "/storage/v1/object/imagens/eventos/[0-9a-f-]{36}\\.png")))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("apikey", CHAVE_JWT))
                .andExpect(header("Authorization", "Bearer " + CHAVE_JWT))
                .andExpect(header("Content-Type", "image/png"))
                .andExpect(header("x-upsert", "false"))
                .andRespond(withSuccess("{\"Key\":\"imagens/eventos/x.png\"}", MediaType.APPLICATION_JSON));

        String url = servico.enviar(
                new MockMultipartFile("arquivo", "capa.png", "image/png", PNG), "eventos");

        assertThat(url).matches(PREFIXO.replace(".", "\\.") + "eventos/[0-9a-f-]{36}\\.png");
        servidor.verify();
    }

    @Test
    void naoConfiaNaExtensaoNemNoContentTypeInformados() {
        // Um PDF renomeado para .jpg e enviado como image/jpeg continua sendo um PDF.
        MockMultipartFile disfarcado = new MockMultipartFile("arquivo", "foto.jpg", "image/jpeg", PDF);

        assertThatThrownBy(() -> servico.enviar(disfarcado, "eventos"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Envie uma imagem JPG, PNG ou WebP de até 5 MB.");
    }

    @Test
    void recusaArquivoVazioOuMaiorQue5MB() {
        byte[] grande = Arrays.copyOf(JPG, (int) ImagemService.TAMANHO_MAXIMO + 1);

        assertThatThrownBy(() -> servico.enviar(new MockMultipartFile("arquivo", new byte[0]), "eventos"))
                .hasMessage("Envie uma imagem JPG, PNG ou WebP de até 5 MB.");
        assertThatThrownBy(() -> servico.enviar(new MockMultipartFile("arquivo", grande), "eventos"))
                .hasMessage("Envie uma imagem JPG, PNG ou WebP de até 5 MB.");
    }

    @Test
    void recusaPastaDesconhecida() {
        assertThatThrownBy(() -> servico.enviar(new MockMultipartFile("arquivo", PNG), "../usuarios"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void semConfiguracaoDoStorageOEnvioResponde503() {
        ImagemService semConfig = new ImagemService("", "", "imagens", RestClient.builder());

        assertThatThrownBy(() -> semConfig.enviar(new MockMultipartFile("arquivo", PNG), "eventos"))
                .isInstanceOf(ServicoIndisponivelException.class)
                .hasMessage("O envio de imagens não está configurado neste servidor.");
    }

    @Test
    void falhaDoStorageViraErroExterno() {
        servidor.expect(method(HttpMethod.POST)).andRespond(withStatus(HttpStatus.BAD_REQUEST));

        assertThatThrownBy(() -> servico.enviar(new MockMultipartFile("arquivo", JPG), "espacos"))
                .isInstanceOf(FalhaExternaException.class);
    }

    @Test
    void chaveNovaSbSecretNaoVaiNoAuthorization() {
        RestClient.Builder outroBuilder = RestClient.builder();
        MockRestServiceServer outroServidor = MockRestServiceServer.bindTo(outroBuilder).build();
        ImagemService comChaveNova = new ImagemService(SUPABASE, "sb_secret_abc", "imagens", outroBuilder);
        outroServidor.expect(method(HttpMethod.POST))
                .andExpect(header("apikey", "sb_secret_abc"))
                .andExpect(request -> assertThat(request.getHeaders().containsKey("Authorization")).isFalse())
                .andRespond(withSuccess());

        comChaveNova.enviar(new MockMultipartFile("arquivo", WEBP), "espacos");

        outroServidor.verify();
    }

    // ------------------------------------------------------------------
    // Imagem gravada no evento / espaço
    // ------------------------------------------------------------------

    @Test
    void campoNuloMantemAImagemAtual() {
        String atual = PREFIXO + "eventos/" + UUID_EXEMPLO + ".jpg";

        assertThat(servico.decidirImagem(atual, null, null)).isEqualTo(atual);
        assertThat(servico.decidirImagem(atual, "  ", false)).isEqualTo(atual);
    }

    @Test
    void removerImagemGravaNulo() {
        String atual = PREFIXO + "eventos/" + UUID_EXEMPLO + ".jpg";

        assertThat(servico.decidirImagem(atual, null, true)).isNull();
    }

    @Test
    void enderecoDoProprioBucketTrocaAImagem() {
        String nova = PREFIXO + "espacos/" + UUID_EXEMPLO + ".webp";

        assertThat(servico.decidirImagem(null, nova, null)).isEqualTo(nova);
        // Se vierem os dois, vale a imagem nova.
        assertThat(servico.decidirImagem(null, nova, true)).isEqualTo(nova);
    }

    @Test
    void recusaEnderecoDeOutroSiteOuForaDoPadrao() {
        assertThatThrownBy(() -> servico.decidirImagem(null, "https://exemplo.com/foto.jpg", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Imagem inválida.");
        assertThatThrownBy(() -> servico.decidirImagem(null, PREFIXO + "eventos/../segredo.jpg", null))
                .hasMessage("Imagem inválida.");
        assertThatThrownBy(() -> servico.decidirImagem(null, PREFIXO + "usuarios/" + UUID_EXEMPLO + ".jpg", null))
                .hasMessage("Imagem inválida.");
    }

    @Test
    void reenviarAMesmaImagemFuncionaMesmoSemStorageConfigurado() {
        ImagemService semConfig = new ImagemService("", "", "imagens", RestClient.builder());
        String atual = "https://antigo.supabase.co/storage/v1/object/public/imagens/eventos/" + UUID_EXEMPLO + ".png";

        assertThat(semConfig.decidirImagem(atual, atual, null)).isEqualTo(atual);
    }

    @Test
    void aoTrocarAImagemApagaOArquivoAntigo() {
        String antiga = PREFIXO + "eventos/" + UUID_EXEMPLO + ".jpg";
        servidor.expect(requestTo(SUPABASE + "/storage/v1/object/imagens/eventos/" + UUID_EXEMPLO + ".jpg"))
                .andExpect(method(HttpMethod.DELETE))
                .andRespond(withSuccess());

        servico.apagarSeSubstituida(antiga, null);

        servidor.verify();
    }

    @Test
    void falhaAoApagarNaoImpedeNada() {
        String antiga = PREFIXO + "eventos/" + UUID_EXEMPLO + ".jpg";
        servidor.expect(method(HttpMethod.DELETE)).andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));

        servico.apagarSeSubstituida(antiga, PREFIXO + "eventos/" + UUID_EXEMPLO.replace('0', '1') + ".jpg");

        servidor.verify();
    }
}
