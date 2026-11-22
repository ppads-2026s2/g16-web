package br.edu.mackenzie.auditoriointeligente.service;

import br.edu.mackenzie.auditoriointeligente.model.Organizador;
import br.edu.mackenzie.auditoriointeligente.repository.OrganizadorRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OrganizadorServiceTest {

    private OrganizadorRepository repository;
    private OrganizadorService servico;
    private Organizador fci;
    private Organizador iam;

    @BeforeEach
    void configurar() {
        repository = mock(OrganizadorRepository.class);
        servico = new OrganizadorService(repository);
        fci = organizador(1L, "FCI");
        iam = organizador(3L, "IAM");
        when(repository.findById(1L)).thenReturn(Optional.of(fci));
        when(repository.findById(3L)).thenReturn(Optional.of(iam));
        when(repository.findById(99L)).thenReturn(Optional.empty());
    }

    @Test
    void organizadorNuloDeixaOEventoSemOrganizador() {
        // "Não informar" no front novo: o campo vem nulo, inclusive ao editar um evento que já tinha.
        assertThat(servico.resolver(null, fci)).isNull();
        assertThat(servico.resolver(null, null)).isNull();
        verify(repository, never()).findById(anyLong());
    }

    @Test
    void trocaParaOutroOrganizadorAtivo() {
        assertThat(servico.resolver(3L, fci)).isSameAs(iam);
    }

    @Test
    void organizadorInexistenteOuDesativadoERecusado() {
        iam.setAtivo(false);

        assertThatThrownBy(() -> servico.resolver(99L, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Organizador não encontrado.");
        assertThatThrownBy(() -> servico.resolver(3L, fci))
                .hasMessage("Organizador não encontrado.");
    }

    @Test
    void manterOMesmoOrganizadorFuncionaMesmoSeEleFoiDesativadoDepois() {
        fci.setAtivo(false);

        assertThat(servico.resolver(1L, fci)).isSameAs(fci);
    }

    private static Organizador organizador(Long id, String sigla) {
        Organizador organizador = new Organizador(sigla, "Organizador " + sigla);
        ReflectionTestUtils.setField(organizador, "id", id);
        return organizador;
    }
}
