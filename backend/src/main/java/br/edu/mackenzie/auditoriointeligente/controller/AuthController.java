package br.edu.mackenzie.auditoriointeligente.controller;

import br.edu.mackenzie.auditoriointeligente.dto.CadastroRequest;
import br.edu.mackenzie.auditoriointeligente.dto.LoginRequest;
import br.edu.mackenzie.auditoriointeligente.dto.PerfilRequest;
import br.edu.mackenzie.auditoriointeligente.dto.LoginResponse;
import br.edu.mackenzie.auditoriointeligente.dto.TrocaSenhaRequest;
import br.edu.mackenzie.auditoriointeligente.dto.UsuarioResponse;
import br.edu.mackenzie.auditoriointeligente.model.Usuario;
import br.edu.mackenzie.auditoriointeligente.security.MicrosoftLoginConfig;
import br.edu.mackenzie.auditoriointeligente.security.TokenService;
import br.edu.mackenzie.auditoriointeligente.security.UsuarioLogado;
import br.edu.mackenzie.auditoriointeligente.service.UsuarioService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UsuarioService usuarioService;
    private final TokenService tokenService;
    private final ObjectProvider<ClientRegistrationRepository> clientesOAuth;

    public AuthController(UsuarioService usuarioService, TokenService tokenService,
                          ObjectProvider<ClientRegistrationRepository> clientesOAuth) {
        this.usuarioService = usuarioService;
        this.tokenService = tokenService;
        this.clientesOAuth = clientesOAuth;
    }

    /** Autocadastro de aluno/convidado (sempre como PARTICIPANTE). Já devolve logado. */
    @PostMapping("/cadastro")
    @ResponseStatus(HttpStatus.CREATED)
    public LoginResponse cadastrar(@RequestBody @Valid CadastroRequest request) {
        Usuario usuario = usuarioService.cadastrarParticipante(
                request.nome(), request.email(), request.senha(), request.ra(), request.modalidade());
        return new LoginResponse(tokenService.gerar(usuario), UsuarioResponse.de(usuario));
    }

    @PostMapping("/login")
    public LoginResponse login(@RequestBody @Valid LoginRequest request) {
        Usuario usuario = usuarioService.autenticar(request.email(), request.senha());
        return new LoginResponse(tokenService.gerar(usuario), UsuarioResponse.de(usuario));
    }

    /** Diz ao front se deve mostrar o botão "Entrar com Microsoft" e para onde ele leva. */
    @GetMapping("/microsoft")
    public Map<String, Object> loginMicrosoft() {
        boolean habilitado = clientesOAuth.getIfAvailable() != null;
        return Map.of(
                "habilitado", habilitado,
                "url", "/oauth2/authorization/" + MicrosoftLoginConfig.REGISTRO);
    }

    @GetMapping("/me")
    public UsuarioResponse eu(@AuthenticationPrincipal Jwt jwt) {
        return UsuarioResponse.de(usuarioService.buscarPorId(UsuarioLogado.id(jwt)));
    }

    /**
     * Troca um token ainda válido por um novo, com o papel ATUAL do banco e validade renovada.
     * O front chama ao abrir o sistema: assim, se um organizador mudou o papel da pessoa,
     * a mudança vale assim que ela recarregar a página.
     */
    @PostMapping("/renovar")
    public LoginResponse renovar(@AuthenticationPrincipal Jwt jwt) {
        Usuario usuario = usuarioService.buscarPorId(UsuarioLogado.id(jwt));
        return new LoginResponse(tokenService.gerar(usuario), UsuarioResponse.de(usuario));
    }

    /** Sprint 4: informar/alterar o próprio RA e a modalidade (presencial/EaD). */
    @PutMapping("/perfil")
    public UsuarioResponse atualizarPerfil(@AuthenticationPrincipal Jwt jwt, @RequestBody @Valid PerfilRequest request) {
        return UsuarioResponse.de(usuarioService.atualizarPerfil(UsuarioLogado.id(jwt), request.ra(), request.modalidade()));
    }

    @PutMapping("/senha")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void trocarSenha(@AuthenticationPrincipal Jwt jwt, @RequestBody @Valid TrocaSenhaRequest request) {
        usuarioService.trocarSenha(UsuarioLogado.id(jwt), request.senhaAtual(), request.novaSenha());
    }
}
