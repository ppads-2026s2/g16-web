package br.edu.mackenzie.auditoriointeligente.model;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Código curto mostrado na transmissão (YouTube / TV Mackenzie) durante a sessão.
 * Quem assiste online digita o código no sistema para provar que estava assistindo.
 * Cada código vale só por alguns minutos.
 */
@Entity
@Table(name = "codigo_presenca")
public class CodigoPresenca {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "sessao_id", nullable = false)
    private Sessao sessao;

    @Column(nullable = false, length = 8)
    private String codigo;

    @Column(name = "valido_de", nullable = false)
    private Instant validoDe;

    @Column(name = "valido_ate", nullable = false)
    private Instant validoAte;

    @ManyToOne
    @JoinColumn(name = "criado_por_id")
    private Usuario criadoPor;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;

    protected CodigoPresenca() {
    }

    public CodigoPresenca(Sessao sessao, String codigo, Instant validoDe, Instant validoAte, Usuario criadoPor) {
        this.sessao = sessao;
        this.codigo = codigo;
        this.validoDe = validoDe;
        this.validoAte = validoAte;
        this.criadoPor = criadoPor;
        this.criadoEm = validoDe;
    }

    public boolean validoEm(Instant instante) {
        return !instante.isBefore(validoDe) && instante.isBefore(validoAte);
    }

    public Long getId() {
        return id;
    }

    public Sessao getSessao() {
        return sessao;
    }

    public String getCodigo() {
        return codigo;
    }

    public Instant getValidoDe() {
        return validoDe;
    }

    public Instant getValidoAte() {
        return validoAte;
    }

    public Usuario getCriadoPor() {
        return criadoPor;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }
}
