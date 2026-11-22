package br.edu.mackenzie.auditoriointeligente.dto;

import br.edu.mackenzie.auditoriointeligente.model.MetodoPresenca;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;

/**
 * Quem chegou na porta sem inscrição. Informe o RA (cartão ou digitado) ou o e-mail.
 * metodo: CARTAO quando o RA veio do cartão (padrão MANUAL). A entrada já fica registrada.
 * O nome só é obrigatório quando o RA/e-mail não tem conta no sistema (a service confere).
 */
public record ExtraRequest(
        @Email(message = "E-mail inválido") @Size(max = 254) String email,
        @Size(max = 150) String nome,
        @Size(max = 20) String ra,
        MetodoPresenca metodo
) {
}
