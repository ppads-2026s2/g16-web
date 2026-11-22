package br.edu.mackenzie.auditoriointeligente.dto;

import br.edu.mackenzie.auditoriointeligente.model.ModalidadeAluno;
import jakarta.validation.constraints.Size;

/** Completar/alterar RA e modalidade (ex.: quem entrou com a conta Microsoft e ainda não tem RA). */
public record PerfilRequest(
        @Size(max = 20) String ra,
        ModalidadeAluno modalidade
) {
}
