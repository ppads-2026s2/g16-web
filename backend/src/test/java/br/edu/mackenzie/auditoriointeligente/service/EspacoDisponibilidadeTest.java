package br.edu.mackenzie.auditoriointeligente.service;

import br.edu.mackenzie.auditoriointeligente.model.Espaco;
import br.edu.mackenzie.auditoriointeligente.model.StatusEspaco;
import br.edu.mackenzie.auditoriointeligente.model.TipoEspaco;
import br.edu.mackenzie.auditoriointeligente.repository.EspacoRepository;
import br.edu.mackenzie.auditoriointeligente.repository.SessaoRepository;
import br.edu.mackenzie.auditoriointeligente.service.imagem.ImagemService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Consulta de locais livres (F03): GET /api/espacos/disponiveis. */
class EspacoDisponibilidadeTest {

    private static final LocalDateTime INICIO = LocalDateTime.of(2026, 11, 24, 19, 0);
    private static final LocalDateTime FIM = LocalDateTime.of(2026, 11, 24, 21, 0);

    private EspacoRepository espacoRepository;
    private SessaoRepository sessaoRepository;
    private EspacoService servico;

    private Espaco sala40;
    private Espaco auditorio150;
    private Espaco labHibrido80;
    private Espaco teams;

    @BeforeEach
    void configurar() {
        espacoRepository = mock(EspacoRepository.class);
        sessaoRepository = mock(SessaoRepository.class);
        servico = new EspacoService(espacoRepository, sessaoRepository, mock(ImagemService.class));

        sala40 = espaco(1L, "Sala 12", TipoEspaco.FISICO, 40);
        auditorio150 = espaco(2L, "Auditório Ruy Barbosa", TipoEspaco.FISICO, 150);
        labHibrido80 = espaco(3L, "Laboratório híbrido", TipoEspaco.HIBRIDO, 80);
        teams = espaco(4L, "Sala virtual - Teams", TipoEspaco.ONLINE, null);
        when(espacoRepository.findByStatus(StatusEspaco.ATIVO))
                .thenReturn(List.of(teams, auditorio150, sala40, labHibrido80));
    }

    @Test
    void listaOsLivresDoMenorParaOMaiorEOsOnlineNoFim() {
        when(sessaoRepository.findEspacosOcupados(any(), any(), anyLong())).thenReturn(List.of());

        List<Espaco> livres = servico.disponiveis(INICIO, FIM, null, null);

        assertThat(livres).containsExactly(sala40, labHibrido80, auditorio150, teams);
    }

    @Test
    void naoMostraEspacoComSessaoNoMesmoHorario() {
        when(sessaoRepository.findEspacosOcupados(any(), any(), anyLong())).thenReturn(List.of(1L, 3L));

        assertThat(servico.disponiveis(INICIO, FIM, null, null)).containsExactly(auditorio150, teams);
    }

    @Test
    void capacidadeMinimaFiltraOsFisicosMasOOnlineSempreAparece() {
        when(sessaoRepository.findEspacosOcupados(any(), any(), anyLong())).thenReturn(List.of());

        assertThat(servico.disponiveis(INICIO, FIM, 100, null)).containsExactly(auditorio150, teams);
    }

    @Test
    void espacoOnlineNuncaFicaOcupado() {
        when(sessaoRepository.findEspacosOcupados(any(), any(), anyLong())).thenReturn(List.of(4L));

        assertThat(servico.disponiveis(INICIO, FIM, null, null)).contains(teams);
    }

    @Test
    void repassaASessaoEmEdicaoParaNaoConflitarComElaMesma() {
        when(sessaoRepository.findEspacosOcupados(any(), any(), anyLong())).thenReturn(List.of());

        servico.disponiveis(INICIO, FIM, null, 12L);
        servico.disponiveis(INICIO, FIM, null, null);

        verify(sessaoRepository).findEspacosOcupados(INICIO, FIM, 12L);
        verify(sessaoRepository).findEspacosOcupados(eq(INICIO), eq(FIM), eq(-1L));
    }

    @Test
    void periodoComFimAntesDoInicioEhRecusado() {
        assertThatThrownBy(() -> servico.disponiveis(FIM, INICIO, null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> servico.disponiveis(INICIO, INICIO, null, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void capacidadeMinimaPrecisaSerPositiva() {
        assertThatThrownBy(() -> servico.disponiveis(INICIO, FIM, 0, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static Espaco espaco(Long id, String nome, TipoEspaco tipo, Integer capacidade) {
        Espaco espaco = new Espaco(nome, tipo);
        espaco.setCapacidade(capacidade);
        ReflectionTestUtils.setField(espaco, "id", id);
        return espaco;
    }
}
