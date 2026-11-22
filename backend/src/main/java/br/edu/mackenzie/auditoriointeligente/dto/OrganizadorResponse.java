package br.edu.mackenzie.auditoriointeligente.dto;

import br.edu.mackenzie.auditoriointeligente.model.Organizador;

public record OrganizadorResponse(Long id, String sigla, String nome) {

    public static OrganizadorResponse de(Organizador organizador) {
        return new OrganizadorResponse(organizador.getId(), organizador.getSigla(), organizador.getNome());
    }
}
