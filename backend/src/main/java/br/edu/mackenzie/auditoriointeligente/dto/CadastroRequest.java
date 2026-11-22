package br.edu.mackenzie.auditoriointeligente.dto;

import br.edu.mackenzie.auditoriointeligente.model.ModalidadeAluno;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Autocadastro. Sprint 4: o RA (8 dígitos, o mesmo gravado no cartão) é obrigatório, porque é
 * por ele que o monitor registra a presença na porta. modalidade: PRESENCIAL (padrão) ou EAD.
 */
public record CadastroRequest(
        @NotBlank(message = "Nome é obrigatório") @Size(max = 150) String nome,
        @NotBlank(message = "E-mail é obrigatório") @Email(message = "E-mail inválido") @Size(max = 254) String email,
        @NotBlank(message = "Senha é obrigatória") @Size(min = 6, max = 72, message = "A senha precisa ter entre 6 e 72 caracteres") String senha,
        @NotBlank(message = "RA é obrigatório") @Size(max = 20) String ra,
        ModalidadeAluno modalidade
) {
}
