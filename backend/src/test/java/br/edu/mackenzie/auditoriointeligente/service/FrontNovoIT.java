package br.edu.mackenzie.auditoriointeligente.service;

import br.edu.mackenzie.auditoriointeligente.model.Campus;
import br.edu.mackenzie.auditoriointeligente.model.Espaco;
import br.edu.mackenzie.auditoriointeligente.model.Evento;
import br.edu.mackenzie.auditoriointeligente.model.Organizador;
import br.edu.mackenzie.auditoriointeligente.model.Predio;
import br.edu.mackenzie.auditoriointeligente.model.Sessao;
import br.edu.mackenzie.auditoriointeligente.model.TipoEspaco;
import br.edu.mackenzie.auditoriointeligente.model.TipoSessao;
import br.edu.mackenzie.auditoriointeligente.repository.CampusRepository;
import br.edu.mackenzie.auditoriointeligente.repository.EspacoRepository;
import br.edu.mackenzie.auditoriointeligente.repository.EventoRepository;
import br.edu.mackenzie.auditoriointeligente.repository.PredioRepository;
import br.edu.mackenzie.auditoriointeligente.repository.SessaoRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Suporte ao front novo, com Postgres de verdade (Testcontainers — precisa do Docker rodando):
 * a migração V4 (organizadores), o organizador gravado no evento e a consulta de locais livres,
 * que usa SQL nativo sobre a coluna periodo (a mesma do EXCLUDE).
 */
@Testcontainers
@SpringBootTest
class FrontNovoIT {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void configurarDatasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired private OrganizadorService organizadorService;
    @Autowired private EventoService eventoService;
    @Autowired private EspacoService espacoService;
    @Autowired private CampusRepository campusRepository;
    @Autowired private PredioRepository predioRepository;
    @Autowired private EspacoRepository espacoRepository;
    @Autowired private EventoRepository eventoRepository;
    @Autowired private SessaoRepository sessaoRepository;

    @Test
    void migracaoV4CriaOsOrganizadoresNaOrdem() {
        List<Organizador> ativos = organizadorService.listarAtivos();

        assertThat(ativos).extracting(Organizador::getSigla)
                .startsWith("FCI", "FCI-EXT", "IAM", "LAB-FCI");
    }

    @Test
    void eventoGuardaOOrganizadorETrocaOuTiraAoEditar() {
        List<Organizador> organizadores = organizadorService.listarAtivos();
        Long fciId = organizadores.get(0).getId();
        Long iamId = organizadores.get(2).getId();
        Evento criado = eventoService.criar(
                new Evento("Semana de TI", LocalDate.of(2027, 3, 1), LocalDate.of(2027, 3, 5)), fciId, null);
        assertThat(eventoService.buscarPorId(criado.getId()).getOrganizador().getSigla()).isEqualTo("FCI");

        eventoService.atualizar(criado.getId(),
                new Evento("Semana de TI", LocalDate.of(2027, 3, 1), LocalDate.of(2027, 3, 5)), iamId, null, null);
        assertThat(eventoService.buscarPorId(criado.getId()).getOrganizador().getSigla()).isEqualTo("IAM");

        // "Não informar": o front novo manda organizadorId nulo.
        Evento editado = eventoService.atualizar(criado.getId(),
                new Evento("Semana de TI 2027", LocalDate.of(2027, 3, 1), LocalDate.of(2027, 3, 5)),
                null, null, null);

        Evento relido = eventoService.buscarPorId(editado.getId());
        assertThat(relido.getTitulo()).isEqualTo("Semana de TI 2027");
        assertThat(relido.getOrganizador()).isNull();
        assertThat(relido.getImagemUrl()).isNull();
    }

    @Test
    void organizadorInexistenteNaoSalvaOEvento() {
        long antes = eventoRepository.count();

        assertThatThrownBy(() -> eventoService.criar(
                new Evento("Evento fantasma", LocalDate.of(2027, 4, 1), LocalDate.of(2027, 4, 1)), 9999L, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Organizador não encontrado.");
        assertThat(eventoRepository.count()).isEqualTo(antes);
    }

    @Test
    void consultaDeDisponibilidadeUsaAMesmaRegraDoBanco() {
        Campus campus = campusRepository.save(new Campus("Campus disponibilidade", "São Paulo"));
        Predio predio = predioRepository.save(new Predio(campus, "Prédio disponibilidade"));
        Espaco ocupada = espacoFisico(predio, "Sala ocupada", 40);
        Espaco encostada = espacoFisico(predio, "Sala com sessão encostada", 60);
        Espaco livre = espacoFisico(predio, "Sala livre", 200);
        Evento evento = eventoRepository.save(
                new Evento("Evento disponibilidade", LocalDate.of(2027, 5, 10), LocalDate.of(2027, 5, 10)));
        LocalDate dia = LocalDate.of(2027, 5, 10);

        Sessao naMesmaHora = sessaoRepository.save(new Sessao(evento, "Palestra 19h", TipoSessao.PALESTRA,
                dia, LocalTime.of(19, 30), dia, LocalTime.of(20, 30), ocupada, 30));
        // Termina às 19h em ponto: intervalo semiaberto, não conflita com 19h–21h.
        sessaoRepository.save(new Sessao(evento, "Oficina 17h", TipoSessao.OFICINA,
                dia, LocalTime.of(17, 0), dia, LocalTime.of(19, 0), encostada, 30));

        LocalDateTime inicio = LocalDateTime.of(dia, LocalTime.of(19, 0));
        LocalDateTime fim = LocalDateTime.of(dia, LocalTime.of(21, 0));

        List<Espaco> livres = espacoService.disponiveis(inicio, fim, null, null);
        assertThat(livres).extracting(Espaco::getNome)
                .contains("Sala com sessão encostada", "Sala livre")
                .doesNotContain("Sala ocupada");

        // Editando a própria sessão, a sala dela aparece livre.
        assertThat(espacoService.disponiveis(inicio, fim, null, naMesmaHora.getId()))
                .extracting(Espaco::getNome).contains("Sala ocupada");

        // Capacidade mínima 100: só a sala de 200 serve entre essas três.
        assertThat(espacoService.disponiveis(inicio, fim, 100, null))
                .extracting(Espaco::getNome)
                .contains("Sala livre")
                .doesNotContain("Sala com sessão encostada", "Sala ocupada");
        assertThat(livre.getCapacidade()).isEqualTo(200);
    }

    private Espaco espacoFisico(Predio predio, String nome, int capacidade) {
        Espaco espaco = new Espaco(nome, TipoEspaco.FISICO);
        espaco.setPredio(predio);
        espaco.setCapacidade(capacidade);
        return espacoRepository.save(espaco);
    }
}
