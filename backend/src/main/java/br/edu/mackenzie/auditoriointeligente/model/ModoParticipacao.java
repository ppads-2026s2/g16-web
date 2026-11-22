package br.edu.mackenzie.auditoriointeligente.model;

/**
 * Como a pessoa vai assistir à sessão. Só PRESENCIAL ocupa vaga da sala; ONLINE não tem limite.
 * Espaço FISICO só aceita PRESENCIAL, espaço ONLINE só ONLINE, e no HIBRIDO a pessoa escolhe.
 */
public enum ModoParticipacao {
    PRESENCIAL,
    ONLINE
}
