package br.edu.mackenzie.auditoriointeligente.service.exception;

/** Um recurso opcional não está configurado neste servidor (ex.: envio de imagens). Vira HTTP 503. */
public class ServicoIndisponivelException extends RuntimeException {
    public ServicoIndisponivelException(String mensagem) {
        super(mensagem);
    }
}
