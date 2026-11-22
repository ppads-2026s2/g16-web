package br.edu.mackenzie.auditoriointeligente.service.material;

import br.edu.mackenzie.auditoriointeligente.model.TipoMaterial;
import br.edu.mackenzie.auditoriointeligente.service.imagem.FormatoImagem;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Optional;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Formatos aceitos nos materiais da sessão, descobertos pelo conteúdo do arquivo (assinatura),
 * nunca pela extensão ou pelo Content-Type informados por quem envia.
 */
public record FormatoMaterial(TipoMaterial tipo, String extensao, String contentType) {

    private static final byte[] PDF = {'%', 'P', 'D', 'F', '-'};
    private static final byte[] ZIP = {'P', 'K', 3, 4};
    private static final int MAX_ENTRADAS_ZIP = 5000;

    public static Optional<FormatoMaterial> detectar(byte[] conteudo) {
        if (conteudo == null || conteudo.length < 8) {
            return Optional.empty();
        }
        Optional<FormatoImagem> imagem = FormatoImagem.detectar(conteudo);
        if (imagem.isPresent()) {
            return Optional.of(new FormatoMaterial(TipoMaterial.FOTO, imagem.get().extensao(), imagem.get().contentType()));
        }
        if (comecaCom(conteudo, PDF)) {
            return Optional.of(new FormatoMaterial(TipoMaterial.PDF, "pdf", "application/pdf"));
        }
        if (comecaCom(conteudo, ZIP) && ehApresentacao(conteudo)) {
            return Optional.of(new FormatoMaterial(TipoMaterial.PPTX, "pptx",
                    "application/vnd.openxmlformats-officedocument.presentationml.presentation"));
        }
        return Optional.empty();
    }

    /** PPTX é um ZIP com a pasta "ppt/" e o arquivo ppt/presentation.xml. */
    private static boolean ehApresentacao(byte[] conteudo) {
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(conteudo))) {
            ZipEntry entrada;
            int lidas = 0;
            while ((entrada = zip.getNextEntry()) != null && lidas++ < MAX_ENTRADAS_ZIP) {
                if ("ppt/presentation.xml".equals(entrada.getName())) {
                    return true;
                }
            }
        } catch (IOException | IllegalArgumentException e) {
            return false;
        }
        return false;
    }

    private static boolean comecaCom(byte[] conteudo, byte[] assinatura) {
        if (conteudo.length < assinatura.length) {
            return false;
        }
        for (int i = 0; i < assinatura.length; i++) {
            if (conteudo[i] != assinatura[i]) {
                return false;
            }
        }
        return true;
    }
}
