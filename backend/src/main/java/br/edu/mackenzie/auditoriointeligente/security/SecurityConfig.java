package br.edu.mackenzie.auditoriointeligente.security;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
import java.util.List;

/**
 * Quem pode acessar o quê.
 *
 * <p>São duas "cadeias" de segurança:
 * <ol>
 *   <li><b>/api/**</b> — a API. Sem sessão no servidor: cada requisição traz o token JWT no
 *       cabeçalho {@code Authorization: Bearer ...}. É aqui que ficam as permissões por papel.</li>
 *   <li><b>todo o resto</b> — as telas estáticas (index.html, css, js) e o vai-e-volta do login
 *       Microsoft. As telas em si são públicas: quem protege os dados é a API. Vale para qualquer
 *       pasta de arquivos estáticos (inclusive uma configurada por spring.web.resources.static-locations).</li>
 * </ol>
 *
 * <p>Permissões da API (resumo — detalhes em docs/arquitetura.md):
 * <ul>
 *   <li>Público: cadastro, login e "o login Microsoft está ligado?".</li>
 *   <li>ORGANIZADOR: cadastros (campi, prédios, espaços, eventos, sessões), envio de imagens,
 *       disponibilidade de locais, gestão das inscrições e dashboard, usuários/papéis.</li>
 *   <li>ASSISTENTE (e organizador): porta do evento — presença pelo cartão/RA, extras, inscrição na
 *       hora, busca por nome e códigos de presença online.</li>
 *   <li>Público (GET /api/publico/**): validação e PDF do certificado pelo código.</li>
 *   <li>Qualquer pessoa logada: catálogo, organizadores, inscrever/cancelar, "Minhas inscrições",
 *       notificações.</li>
 * </ul>
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    @Order(1)
    public SecurityFilterChain apiFilterChain(HttpSecurity http,
                                              JwtAuthenticationConverter jwtAuthenticationConverter,
                                              RespostasDeSegurancaJson respostasJson) throws Exception {
        http
                .securityMatcher("/api/**")
                // Sem cookie de sessão na API, não há o que proteger com CSRF.
                .csrf(csrf -> csrf.disable())
                .cors(Customizer.withDefaults())
                .sessionManagement(sessao -> sessao.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(regras -> regras
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers("/api/auth/login", "/api/auth/cadastro", "/api/auth/microsoft").permitAll()
                        // Sprint 4: validação pública do certificado (QR Code) e download do PDF pelo código.
                        .requestMatchers(HttpMethod.GET, "/api/publico/**").permitAll()
                        .requestMatchers(
                                "/api/campi/**", "/api/predios/**", "/api/espacos/**",
                                "/api/eventos/**", "/api/sessoes/**", "/api/imagens/**",
                                "/api/gestao/**", "/api/usuarios/**").hasRole("ORGANIZADOR")
                        .requestMatchers("/api/assistente/**").hasAnyRole("ASSISTENTE", "ORGANIZADOR")
                        .anyRequest().authenticated())
                .oauth2ResourceServer(recurso -> recurso
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter))
                        .authenticationEntryPoint(respostasJson)
                        .accessDeniedHandler(respostasJson))
                .exceptionHandling(erros -> erros
                        .authenticationEntryPoint(respostasJson)
                        .accessDeniedHandler(respostasJson));
        return http.build();
    }

    @Bean
    @Order(2)
    public SecurityFilterChain webFilterChain(HttpSecurity http,
                                              ObjectProvider<ClientRegistrationRepository> clientesOAuth,
                                              LoginMicrosoftSucessoHandler sucessoMicrosoft,
                                              LoginMicrosoftFalhaHandler falhaMicrosoft) throws Exception {
        http.authorizeHttpRequests(regras -> regras.anyRequest().permitAll());

        // Só existe quando MICROSOFT_CLIENT_ID está configurado (ver MicrosoftLoginConfig).
        if (clientesOAuth.getIfAvailable() != null) {
            http.oauth2Login(login -> login
                    .successHandler(sucessoMicrosoft)
                    .failureHandler(falhaMicrosoft));
        }
        return http.build();
    }

    /**
     * Libera a API para um front hospedado em outro endereço (o front definitivo em React/Next).
     * Como o login vai no cabeçalho (e não em cookie), não é preciso liberar credenciais.
     */
    @Bean
    public CorsConfigurationSource corsConfigurationSource(@Value("${app.cors-origens:*}") String origens) {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOriginPatterns(Arrays.stream(origens.split(",")).map(String::trim).toList());
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        // O front lê o nome do arquivo dos relatórios (CSV/PDF) e dos certificados.
        config.setExposedHeaders(List.of("Content-Disposition"));

        UrlBasedCorsConfigurationSource fonte = new UrlBasedCorsConfigurationSource();
        fonte.registerCorsConfiguration("/api/**", config);
        return fonte;
    }
}
