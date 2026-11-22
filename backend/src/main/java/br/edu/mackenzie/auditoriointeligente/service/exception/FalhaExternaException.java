package br.edu.mackenzie.auditoriointeligente.service.exception;

/** Um serviço externo (ex.: Supabase Storage) recusou ou não respondeu. Vira HTTP 502. */
public class FalhaExternaException extends RuntimeException {
    public FalhaExternaException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}
