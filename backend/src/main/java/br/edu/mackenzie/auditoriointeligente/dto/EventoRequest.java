package br.edu.mackenzie.auditoriointeligente.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

/**
 * Cadastro/edição de evento.
 *
 * <p>Os três últimos campos são opcionais (front novo).
 *
 * @param organizadorId um dos organizadores ativos de GET /api/organizadores; nulo = sem organizador
 *                      (o front novo sempre envia o campo, nulo quando a pessoa escolhe "Não informar")
 * @param imagemUrl     endereço devolvido por POST /api/imagens; nulo mantém a foto atual, para o
 *                      front antigo não apagar a foto ao editar (tem prioridade sobre removerImagem)
 * @param removerImagem true para tirar a foto
 */
public record EventoRequest(
        @NotBlank(message = "Título do evento é obrigatório") String titulo,
        String descricao,
        @NotNull(message = "Data de início é obrigatória") LocalDate dataInicio,
        @NotNull(message = "Data de fim é obrigatória") LocalDate dataFim,
        Long organizadorId,
        String imagemUrl,
        Boolean removerImagem
) {
}
