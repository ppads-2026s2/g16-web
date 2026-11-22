package br.edu.mackenzie.auditoriointeligente.dto;

/**
 * Resultado da leitura do cartão / RA na porta. O app do monitor pinta a tela pela cor:
 * verde (PRESENCA_REGISTRADA, SAIDA_REGISTRADA), amarelo (JA_REGISTRADA, NA_FILA, INSCRITO_ONLINE)
 * e vermelho (o resto). Para NAO_INSCRITO e RA_NAO_CADASTRADO a resposta diz se dá para
 * registrar como extra ou inscrever na hora (podeRegistrarExtra / podeInscrever).
 */
public enum ResultadoPresenca {
    PRESENCA_REGISTRADA,
    JA_REGISTRADA,
    SAIDA_REGISTRADA,
    SEM_ENTRADA,
    NA_FILA,
    NAO_INSCRITO,
    RA_NAO_CADASTRADO,
    SALA_LOTADA,
    FORA_DO_HORARIO;

    public String cor() {
        return switch (this) {
            case PRESENCA_REGISTRADA, SAIDA_REGISTRADA -> "VERDE";
            case JA_REGISTRADA, NA_FILA -> "AMARELO";
            default -> "VERMELHO";
        };
    }
}
