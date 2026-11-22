package br.edu.mackenzie.auditoriointeligente.controller;

import br.edu.mackenzie.auditoriointeligente.dto.OrganizadorResponse;
import br.edu.mackenzie.auditoriointeligente.service.OrganizadorService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Lista de organizadores ativos, para o filtro do catálogo e o cadastro de evento. Qualquer pessoa logada. */
@RestController
@RequestMapping("/api/organizadores")
public class OrganizadorController {

    private final OrganizadorService organizadorService;

    public OrganizadorController(OrganizadorService organizadorService) {
        this.organizadorService = organizadorService;
    }

    @GetMapping
    public List<OrganizadorResponse> listar() {
        return organizadorService.listarAtivos().stream().map(OrganizadorResponse::de).toList();
    }
}
