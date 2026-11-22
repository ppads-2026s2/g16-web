package br.edu.mackenzie.auditoriointeligente.service.material;

import br.edu.mackenzie.auditoriointeligente.model.TipoMaterial;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.assertj.core.api.Assertions.assertThat;

/** O formato do material é descoberto pelo conteúdo, não pela extensão. */
class FormatoMaterialTest {

    @Test
    void reconhecePdf() {
        assertThat(FormatoMaterial.detectar("%PDF-1.7\n%...".getBytes(StandardCharsets.US_ASCII)))
                .get().extracting(FormatoMaterial::tipo).isEqualTo(TipoMaterial.PDF);
    }

    @Test
    void reconheceFotoPng() {
        byte[] png = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 0, 0, 0, 0};
        assertThat(FormatoMaterial.detectar(png)).get().extracting(FormatoMaterial::tipo).isEqualTo(TipoMaterial.FOTO);
    }

    @Test
    void reconhecePptxPeloConteudoDoZip() throws Exception {
        assertThat(FormatoMaterial.detectar(zipCom("[Content_Types].xml", "ppt/presentation.xml")))
                .get().extracting(FormatoMaterial::extensao).isEqualTo("pptx");
    }

    @Test
    void recusaWordMesmoSendoZip() throws Exception {
        assertThat(FormatoMaterial.detectar(zipCom("[Content_Types].xml", "word/document.xml"))).isEmpty();
    }

    @Test
    void recusaExecutavelETextoQualquer() {
        assertThat(FormatoMaterial.detectar(new byte[]{'M', 'Z', 0, 0, 0, 0, 0, 0, 0})).isEmpty();
        assertThat(FormatoMaterial.detectar("<script>alert(1)</script>".getBytes(StandardCharsets.UTF_8))).isEmpty();
    }

    @Test
    void nomeOriginalPerdeAsPastas() {
        assertThat(MaterialService.nomeDoArquivo("C:\\Users\\x\\slides finais.pptx", "pptx")).isEqualTo("slides finais.pptx");
        assertThat(MaterialService.nomeDoArquivo("../../etc/passwd", "pdf")).isEqualTo("passwd");
        assertThat(MaterialService.nomeDoArquivo(null, "pdf")).isEqualTo("material.pdf");
    }

    private static byte[] zipCom(String... entradas) throws Exception {
        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(saida)) {
            for (String nome : entradas) {
                zip.putNextEntry(new ZipEntry(nome));
                zip.write("<x/>".getBytes(StandardCharsets.UTF_8));
                zip.closeEntry();
            }
        }
        return saida.toByteArray();
    }
}
