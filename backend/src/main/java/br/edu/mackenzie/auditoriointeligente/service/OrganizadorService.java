package br.edu.mackenzie.auditoriointeligente.service;

import br.edu.mackenzie.auditoriointeligente.model.Organizador;
import br.edu.mackenzie.auditoriointeligente.repository.OrganizadorRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Lista fixa de organizadores (FCI, IAM...) que o cadastro de evento usa. */
@Service
public class OrganizadorService {

    private final OrganizadorRepository organizadorRepository;

    public OrganizadorService(OrganizadorRepository organizadorRepository) {
        this.organizadorRepository = organizadorRepository;
    }

    @Transactional(readOnly = true)
    public List<Organizador> listarAtivos() {
        return organizadorRepository.findByAtivoTrueOrderByOrdemAscNomeAsc();
    }

    /**
     * Decide o organizador do evento a partir do que veio na requisição.
     * <ul>
     *   <li>{@code organizadorId} nulo: sem organizador ("Não informar" no front novo, que sempre
     *       manda o campo).</li>
     *   <li>O mesmo organizador que o evento já tem: aceito, mesmo que tenha sido desativado depois.</li>
     *   <li>Outro organizador: precisa existir e estar ativo.</li>
     * </ul>
     */
    @Transactional(readOnly = true)
    public Organizador resolver(Long organizadorId, Organizador atual) {
        if (organizadorId == null) {
            return null;
        }
        if (atual != null && organizadorId.equals(atual.getId())) {
            return atual;
        }
        return organizadorRepository.findById(organizadorId)
                .filter(Organizador::isAtivo)
                .orElseThrow(() -> new IllegalArgumentException("Organizador não encontrado."));
    }
}
