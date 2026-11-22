package br.edu.mackenzie.auditoriointeligente.service.imagem;

import java.util.Optional;

/**
 * Formatos aceitos para foto de evento e de espaço.
 *
 * <p>O formato é descoberto pelos primeiros bytes do arquivo ("assinatura"), e não pela extensão
 * nem pelo Content-Type, que quem envia pode escrever do jeito que quiser.
 */
public enum FormatoImagem {

    JPG("jpg", "image/jpeg"),
    PNG("png", "image/png"),
    WEBP("webp", "image/webp");

    private static final byte[] ASSINATURA_JPG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    private static final byte[] ASSINATURA_PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};
    private static final byte[] RIFF = {'R', 'I', 'F', 'F'};
    private static final byte[] WEBP_MARCA = {'W', 'E', 'B', 'P'};

    private final String extensao;
    private final String contentType;

    FormatoImagem(String extensao, String contentType) {
        this.extensao = extensao;
        this.contentType = contentType;
    }

    public String extensao() {
        return extensao;
    }

    public String contentType() {
        return contentType;
    }

    /** Formato pelos primeiros bytes; vazio se não for JPG, PNG nem WebP. */
    public static Optional<FormatoImagem> detectar(byte[] conteudo) {
        if (conteudo == null) {
            return Optional.empty();
        }
        if (comecaCom(conteudo, 0, ASSINATURA_JPG)) {
            return Optional.of(JPG);
        }
        if (comecaCom(conteudo, 0, ASSINATURA_PNG)) {
            return Optional.of(PNG);
        }
        // WebP: "RIFF" + 4 bytes de tamanho + "WEBP"
        if (comecaCom(conteudo, 0, RIFF) && comecaCom(conteudo, 8, WEBP_MARCA)) {
            return Optional.of(WEBP);
        }
        return Optional.empty();
    }

    private static boolean comecaCom(byte[] conteudo, int deslocamento, byte[] assinatura) {
        if (conteudo.length < deslocamento + assinatura.length) {
            return false;
        }
        for (int i = 0; i < assinatura.length; i++) {
            if (conteudo[deslocamento + i] != assinatura[i]) {
                return false;
            }
        }
        return true;
    }
}
