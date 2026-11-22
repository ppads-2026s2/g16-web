package br.edu.mackenzie.auditoriointeligente.controller;

import br.edu.mackenzie.auditoriointeligente.dto.ImagemEnviadaResponse;
import br.edu.mackenzie.auditoriointeligente.service.imagem.ImagemService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Envio da foto de capa de evento ou de espaço (só ORGANIZADOR).
 * O front envia o arquivo aqui, recebe o endereço e depois o grava no evento/espaço
 * pelo campo imagemUrl do cadastro.
 */
@RestController
@RequestMapping("/api/imagens")
public class ImagemController {

    private final ImagemService imagemService;

    public ImagemController(ImagemService imagemService) {
        this.imagemService = imagemService;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ImagemEnviadaResponse enviar(@RequestPart("arquivo") MultipartFile arquivo,
                                        @RequestParam("pasta") String pasta) {
        return new ImagemEnviadaResponse(imagemService.enviar(arquivo, pasta));
    }
}
