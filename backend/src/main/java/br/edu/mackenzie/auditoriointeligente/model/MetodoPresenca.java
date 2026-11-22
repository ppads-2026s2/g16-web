package br.edu.mackenzie.auditoriointeligente.model;

/** Como a presença foi registrada. */
public enum MetodoPresenca {
    /** Leitura do cartão (NFC) pelo app do monitor. */
    CARTAO,
    /** Monitor digitou o RA ou buscou a pessoa pelo nome. */
    MANUAL,
    /** Participação online: a pessoa digitou o código mostrado na transmissão. */
    CODIGO_ONLINE
}
