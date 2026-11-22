package br.edu.mackenzie.auditoriointeligente.model;

import java.time.Instant;
import java.time.LocalDate;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "evento")
public class Evento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String titulo;

    @Column(columnDefinition = "text")
    private String descricao;

    @Column(name = "data_inicio", nullable = false)
    private LocalDate dataInicio;

    @Column(name = "data_fim", nullable = false)
    private LocalDate dataFim;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(nullable = false)
    private StatusEvento status = StatusEvento.ABERTO;

    @Column(name = "motivo_cancelamento", columnDefinition = "text")
    private String motivoCancelamento;

    @Column(name = "cancelado_em")
    private Instant canceladoEm;

    /** Quem organiza (FCI, IAM...). Opcional: eventos anteriores à V4 ficam sem. */
    @ManyToOne
    @JoinColumn(name = "organizador_id")
    private Organizador organizador;

    /** Endereço público da foto de capa no Supabase Storage. Opcional. */
    @Column(name = "imagem_url", length = 500)
    private String imagemUrl;

    protected Evento() {
    }

    public Evento(String titulo, LocalDate dataInicio, LocalDate dataFim) {
        this.titulo = titulo;
        this.dataInicio = dataInicio;
        this.dataFim = dataFim;
    }

    public Long getId() {
        return id;
    }

    public String getTitulo() {
        return titulo;
    }

    public void setTitulo(String titulo) {
        this.titulo = titulo;
    }

    public String getDescricao() {
        return descricao;
    }

    public void setDescricao(String descricao) {
        this.descricao = descricao;
    }

    public LocalDate getDataInicio() {
        return dataInicio;
    }

    public void setDataInicio(LocalDate dataInicio) {
        this.dataInicio = dataInicio;
    }

    public LocalDate getDataFim() {
        return dataFim;
    }

    public void setDataFim(LocalDate dataFim) {
        this.dataFim = dataFim;
    }

    public StatusEvento getStatus() {
        return status;
    }

    public String getMotivoCancelamento() {
        return motivoCancelamento;
    }

    public Instant getCanceladoEm() {
        return canceladoEm;
    }

    public Organizador getOrganizador() {
        return organizador;
    }

    public void setOrganizador(Organizador organizador) {
        this.organizador = organizador;
    }

    public String getImagemUrl() {
        return imagemUrl;
    }

    public void setImagemUrl(String imagemUrl) {
        this.imagemUrl = imagemUrl;
    }

    /**
     * O evento ainda recebe inscrições: não foi cancelado nem encerrado, e a data de fim
     * não passou. (A checagem de horário de cada sessão é feita à parte.)
     */
    public boolean aceitaInscricoes(LocalDate hoje) {
        return status == StatusEvento.ABERTO && !hoje.isAfter(dataFim);
    }

    public boolean isCancelado() {
        return status == StatusEvento.CANCELADO;
    }

    /**
     * Regra de negócio combinada com o professor: cancelar exige motivo e marca a data.
     * Quem chama isso (a service) é responsável por já ter validado que o evento
     * ainda não começou e por disparar a notificação aos inscritos.
     */
    public void cancelar(String motivo, Instant agora) {
        if (motivo == null || motivo.isBlank()) {
            throw new IllegalArgumentException("Motivo do cancelamento é obrigatório.");
        }
        this.status = StatusEvento.CANCELADO;
        this.motivoCancelamento = motivo;
        this.canceladoEm = agora;
    }
}
