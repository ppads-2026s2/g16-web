package br.edu.mackenzie.auditoriointeligente.controller;

import br.edu.mackenzie.auditoriointeligente.dto.AlterarPapelRequest;
import br.edu.mackenzie.auditoriointeligente.dto.PerfilRequest;
import br.edu.mackenzie.auditoriointeligente.dto.UsuarioResponse;
import br.edu.mackenzie.auditoriointeligente.security.UsuarioLogado;
import br.edu.mackenzie.auditoriointeligente.service.UsuarioService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Só ORGANIZADOR (ver SecurityConfig): lista usuários e muda papéis (ex.: tornar alguém ASSISTENTE). */
@RestController
@RequestMapping("/api/usuarios")
public class UsuarioController {

    private final UsuarioService usuarioService;

    public UsuarioController(UsuarioService usuarioService) {
        this.usuarioService = usuarioService;
    }

    @GetMapping
    public List<UsuarioResponse> listar() {
        return usuarioService.listarTodos().stream().map(UsuarioResponse::de).toList();
    }

    @PutMapping("/{id}/papel")
    public UsuarioResponse alterarPapel(@PathVariable Long id, @RequestBody @Valid AlterarPapelRequest request,
                                        @AuthenticationPrincipal Jwt jwt) {
        return UsuarioResponse.de(usuarioService.alterarPapel(id, request.papel(), UsuarioLogado.id(jwt)));
    }

    /** Sprint 4: organizador corrige o RA / modalidade de alguém (ex.: aluno que digitou errado). */
    @PutMapping("/{id}/perfil")
    public UsuarioResponse atualizarPerfil(@PathVariable Long id, @RequestBody @Valid PerfilRequest request) {
        return UsuarioResponse.de(usuarioService.atualizarPerfil(id, request.ra(), request.modalidade()));
    }
}
