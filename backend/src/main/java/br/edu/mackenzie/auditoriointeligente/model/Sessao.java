package br.edu.mackenzie.auditoriointeligente.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.EnumSet;
import java.util.Set;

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
@Table(name = "sessao")
public class Sessao {

    /** A porta (registro de presença no app do monitor) abre este tempo antes do início. */
    public static final int MINUTOS_ANTES_PARA_ABRIR_PORTA = 30;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "evento_id", nullable = false)
    private Evento evento;

    @Column(nullable = false, length = 200)
    private String titulo;

    @Column(columnDefinition = "text")
    private String descricao;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(nullable = false)
    private TipoSessao tipo = TipoSessao.OUTRO;

    @Column(name = "data_inicio", nullable = false)
    private LocalDate dataInicio;

    @Column(name = "hora_inicio", nullable = false)
    private LocalTime horaInicio;

    @Column(name = "data_fim", nullable = false)
    private LocalDate dataFim;

    @Column(name = "hora_fim", nullable = false)
    private LocalTime horaFim;

    @ManyToOne
    @JoinColumn(name = "espaco_id")
    private Espaco espaco;

    @Column(name = "nome_palestrante", length = 200)
    private String nomePalestrante;

    @Column(name = "nome_monitor", length = 200)
    private String nomeMonitor;

    @Column(nullable = false)
    private Integer vagas;

    // Espelha Espaco.participaDeChecagemDeConflito() no momento do salvamento — necessário
    // porque a EXCLUDE constraint do banco (V2__corrige_exclude_espaco_online.sql) não pode
    // consultar a tabela de Espaço para decidir se entra na checagem. Mantido por
    // SessaoService a cada criar()/atualizar(), nunca definido "à mão" pelo controller.
    @Column(name = "participa_de_conflito", nullable = false)
    private boolean participaDeConflito = true;

    // ---- Sprint 4 ----

    /** Tolerância de atraso: passado esse tempo do início, quem não chegou perde a vaga. */
    @Column(name = "tolerancia_ativa", nullable = false)
    private boolean toleranciaAtiva = false;

    @Column(name = "tolerancia_minutos")
    private Integer toleranciaMinutos;

    /** Quando as vagas de quem não chegou foram liberadas (automático ou pelo botão). */
    @Column(name = "vagas_liberadas_em")
    private Instant vagasLiberadasEm;

    /** Horas que vão no certificado. Nulo = usa a duração da sessão. */
    @Column(name = "carga_horaria", precision = 5, scale = 1)
    private BigDecimal cargaHoraria;

    /** Quantos códigos diferentes o participante online precisa digitar para ter presença. */
    @Column(name = "codigos_exigidos", nullable = false)
    private int codigosExigidos = 1;

    protected Sessao() {
    }

    public Sessao(Evento evento, String titulo, TipoSessao tipo,
                  LocalDate dataInicio, LocalTime horaInicio,
                  LocalDate dataFim, LocalTime horaFim,
                  Espaco espaco, Integer vagas) {
        this.evento = evento;
        this.titulo = titulo;
        this.tipo = tipo;
        this.dataInicio = dataInicio;
        this.horaInicio = horaInicio;
        this.dataFim = dataFim;
        this.horaFim = horaFim;
        this.espaco = espaco;
        this.vagas = vagas;
    }

    public Long getId() {
        return id;
    }

    public Evento getEvento() {
        return evento;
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

    public TipoSessao getTipo() {
        return tipo;
    }

    public void setTipo(TipoSessao tipo) {
        this.tipo = tipo;
    }

    public LocalDate getDataInicio() {
        return dataInicio;
    }

    public void setDataInicio(LocalDate dataInicio) {
        this.dataInicio = dataInicio;
    }

    public LocalTime getHoraInicio() {
        return horaInicio;
    }

    public void setHoraInicio(LocalTime horaInicio) {
        this.horaInicio = horaInicio;
    }

    public LocalDate getDataFim() {
        return dataFim;
    }

    public void setDataFim(LocalDate dataFim) {
        this.dataFim = dataFim;
    }

    public LocalTime getHoraFim() {
        return horaFim;
    }

    public void setHoraFim(LocalTime horaFim) {
        this.horaFim = horaFim;
    }

    public Espaco getEspaco() {
        return espaco;
    }

    public void setEspaco(Espaco espaco) {
        this.espaco = espaco;
    }

    public String getNomePalestrante() {
        return nomePalestrante;
    }

    public void setNomePalestrante(String nomePalestrante) {
        this.nomePalestrante = nomePalestrante;
    }

    public String getNomeMonitor() {
        return nomeMonitor;
    }

    public void setNomeMonitor(String nomeMonitor) {
        this.nomeMonitor = nomeMonitor;
    }

    public Integer getVagas() {
        return vagas;
    }

    public void setVagas(Integer vagas) {
        this.vagas = vagas;
    }

    public boolean isParticipaDeConflito() {
        return participaDeConflito;
    }

    public void setParticipaDeConflito(boolean participaDeConflito) {
        this.participaDeConflito = participaDeConflito;
    }

    public boolean isToleranciaAtiva() {
        return toleranciaAtiva;
    }

    public Integer getToleranciaMinutos() {
        return toleranciaMinutos;
    }

    /** Liga (minutos entre 1 e 240) ou desliga (ativa = false) a tolerância de atraso. */
    public void definirTolerancia(boolean ativa, Integer minutos) {
        if (ativa && (minutos == null || minutos < 1 || minutos > 240)) {
            throw new IllegalArgumentException("Informe a tolerância em minutos (de 1 a 240).");
        }
        this.toleranciaAtiva = ativa;
        this.toleranciaMinutos = ativa ? minutos : (minutos != null && minutos >= 1 && minutos <= 240 ? minutos : null);
    }

    public Instant getVagasLiberadasEm() {
        return vagasLiberadasEm;
    }

    public void marcarVagasLiberadas(Instant agora) {
        this.vagasLiberadasEm = agora;
    }

    public boolean isVagasLiberadas() {
        return vagasLiberadasEm != null;
    }

    public BigDecimal getCargaHoraria() {
        return cargaHoraria;
    }

    public void setCargaHoraria(BigDecimal cargaHoraria) {
        if (cargaHoraria != null && (cargaHoraria.signum() <= 0 || cargaHoraria.compareTo(new BigDecimal("999")) > 0)) {
            throw new IllegalArgumentException("A carga horária precisa ser maior que zero (em horas, ex.: 1.5).");
        }
        this.cargaHoraria = cargaHoraria == null ? null : cargaHoraria.setScale(1, RoundingMode.HALF_UP);
    }

    /** Carga horária do certificado: a informada ou, se não houver, a duração (arredondada a meia hora). */
    public BigDecimal getCargaHorariaEfetiva() {
        if (cargaHoraria != null) {
            return cargaHoraria;
        }
        long minutos = Duration.between(getPeriodoInicio(), getPeriodoFim()).toMinutes();
        long meiasHoras = Math.max(1, Math.round(minutos / 30.0));
        return BigDecimal.valueOf(meiasHoras).divide(BigDecimal.valueOf(2)).setScale(1, RoundingMode.HALF_UP);
    }

    public int getCodigosExigidos() {
        return codigosExigidos;
    }

    public void setCodigosExigidos(int codigosExigidos) {
        if (codigosExigidos < 1 || codigosExigidos > 10) {
            throw new IllegalArgumentException("A quantidade de códigos exigidos deve ser de 1 a 10.");
        }
        this.codigosExigidos = codigosExigidos;
    }

    /** Modos de participação que o espaço permite (sem espaço, presencial). */
    public Set<ModoParticipacao> modosPermitidos() {
        TipoEspaco tipoEspaco = espaco != null ? espaco.getTipo() : TipoEspaco.FISICO;
        return switch (tipoEspaco) {
            case FISICO -> EnumSet.of(ModoParticipacao.PRESENCIAL);
            case ONLINE -> EnumSet.of(ModoParticipacao.ONLINE);
            case HIBRIDO -> EnumSet.of(ModoParticipacao.PRESENCIAL, ModoParticipacao.ONLINE);
        };
    }

    public boolean aceitaPresencial() {
        return modosPermitidos().contains(ModoParticipacao.PRESENCIAL);
    }

    public boolean aceitaOnline() {
        return modosPermitidos().contains(ModoParticipacao.ONLINE);
    }

    /**
     * Porta aberta para registro de presença: de 30 minutos antes do início até o fim.
     */
    public boolean portaAberta(LocalDateTime agora) {
        return !agora.isBefore(getPeriodoInicio().minusMinutes(MINUTOS_ANTES_PARA_ABRIR_PORTA)) && !jaTerminou(agora);
    }

    /** Momento em que a tolerância termina (nulo se não houver tolerância). */
    public LocalDateTime fimDaTolerancia() {
        return toleranciaAtiva && toleranciaMinutos != null ? getPeriodoInicio().plusMinutes(toleranciaMinutos) : null;
    }

    /** A tolerância está ativa, já acabou e as vagas ainda não foram liberadas. */
    public boolean deveLiberarVagasAutomaticamente(LocalDateTime agora) {
        LocalDateTime fim = fimDaTolerancia();
        return fim != null && !isVagasLiberadas() && !agora.isBefore(fim) && !jaTerminou(agora);
    }

    /** Início do período completo da sessão, combinando data + hora. */
    public LocalDateTime getPeriodoInicio() {
        return LocalDateTime.of(dataInicio, horaInicio);
    }

    /** Fim do período completo da sessão, combinando data + hora. */
    public LocalDateTime getPeriodoFim() {
        return LocalDateTime.of(dataFim, horaFim);
    }

    /** Duas sessões conflitam se seus períodos se sobrepõem (comparação de intervalos [início, fim)). */
    public boolean sobrepoeCom(Sessao outra) {
        return this.getPeriodoInicio().isBefore(outra.getPeriodoFim())
                && outra.getPeriodoInicio().isBefore(this.getPeriodoFim());
    }

    /** Já começou (ou já terminou) — usado na regra de bloqueio de exclusão do Evento. */
    public boolean jaComecou(LocalDateTime agora) {
        return !agora.isBefore(getPeriodoInicio());
    }

    /** O horário de término já passou. */
    public boolean jaTerminou(LocalDateTime agora) {
        return !agora.isBefore(getPeriodoFim());
    }

    /** Começou e ainda não terminou — usado no registro de extras pelo assistente. */
    public boolean estaEmAndamento(LocalDateTime agora) {
        return jaComecou(agora) && !jaTerminou(agora);
    }
}
