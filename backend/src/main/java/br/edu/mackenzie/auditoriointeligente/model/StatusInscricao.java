package br.edu.mackenzie.auditoriointeligente.model;

/**
 * A fila de espera não é uma entidade separada: é uma inscrição com status EM_ESPERA,
 * ordenada pela data de entrada (RN05).
 *
 * <p>AUSENTE (Sprint 4): a pessoa estava confirmada, mas não chegou até o fim da tolerância de
 * atraso e a vaga foi liberada para quem está na porta. Não ocupa vaga e não dá certificado.
 * Se ela ainda aparecer e houver vaga, a mesma inscrição volta a CONFIRMADA como extra.
 */
public enum StatusInscricao {
    CONFIRMADA,
    EM_ESPERA,
    CANCELADA,
    AUSENTE
}
