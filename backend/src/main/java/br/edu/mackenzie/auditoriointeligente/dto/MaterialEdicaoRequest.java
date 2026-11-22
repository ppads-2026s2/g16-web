package br.edu.mackenzie.auditoriointeligente.dto;

import jakarta.validation.constraints.Size;

public record MaterialEdicaoRequest(
        @Size(max = 200) String titulo,
        @Size(max = 20000) String anotacoes
) {
}
