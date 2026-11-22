package br.edu.mackenzie.auditoriointeligente.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record InformarCodigoRequest(
        @NotBlank(message = "Informe o código mostrado na transmissão") @Size(max = 20) String codigo
) {
}
