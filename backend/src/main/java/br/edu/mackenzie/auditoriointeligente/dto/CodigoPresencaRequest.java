package br.edu.mackenzie.auditoriointeligente.dto;

/** validadeMinutos: por quanto tempo o código vale (padrão 10, de 1 a 180). */
public record CodigoPresencaRequest(Integer validadeMinutos) {
}
