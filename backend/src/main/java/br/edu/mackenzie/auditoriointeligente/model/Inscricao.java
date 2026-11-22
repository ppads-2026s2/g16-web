package br.edu.mackenzie.auditoriointeligente.model;

import java.time.Instant;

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

/**
 * Vaga reservada (ou pedida) por uma pessoa em uma Sessão.
 *
 * <p>Ciclo de vida:
 * <pre>
 *   inscrever ──► CONFIRMADA ──────────────► CANCELADA
 *        │            ▲  (promoção automática)    ▲
 *        └─► EM_ESPERA ┘ ─────────────────────────┘
 * </pre>
 *
 * <p>Normalmente a inscrição pertence a um {@link Usuario}. A exceção é o "extra" registrado
 * pelo assistente na porta do evento para quem não tem conta: aí guardamos nome e e-mail
 * (ou nome e RA, quando a pessoa passou o cartão).
 *
 * <p>Sprint 4 — presença:
 * <ul>
 *   <li>PRESENCIAL: o monitor registra entrada (e, se quiser, saída) pelo cartão ou pelo RA.</li>
 *   <li>ONLINE: a pessoa digita os códigos mostrados na transmissão ({@link #getCodigosInformados()}).</li>
 *   <li>Confirmada que não chegou até o fim da tolerância vira AUSENTE (perde a vaga). Se ainda
 *       aparecer e houver vaga, volta a CONFIRMADA como extra ({@link #reconfirmarComoExtra}).</li>
 * </ul>
 */
@Entity
@Table(name = "inscricao")
public class Inscricao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "sessao_id", nullable = false)
    private Sessao sessao;

    @ManyToOne
    @JoinColumn(name = "usuario_id")
    private Usuario usuario;

    @Column(name = "nome_externo", length = 150)
    private String nomeExterno;

    @Column(name = "email_externo", length = 254)
    private String emailExterno;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(nullable = false)
    private StatusInscricao status;

    @Column(nullable = false)
    private boolean extra = false;

    @ManyToOne
    @JoinColumn(name = "registrada_por_id")
    private Usuario registradaPor;

    @Column(name = "criada_em", nullable = false)
    private Instant criadaEm;

    @Column(name = "confirmada_em")
    private Instant confirmadaEm;

    @Column(name = "cancelada_em")
    private Instant canceladaEm;

    // ---- Sprint 4 ----

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(nullable = false)
    private ModoParticipacao modo = ModoParticipacao.PRESENCIAL;

    @Column(name = "ra_externo", length = 20)
    private String raExterno;

    @Column(name = "entrada_em")
    private Instant entradaEm;

    @Column(name = "saida_em")
    private Instant saidaEm;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "presenca_metodo")
    private MetodoPresenca presencaMetodo;

    @ManyToOne
    @JoinColumn(name = "presenca_registrada_por_id")
    private Usuario presencaRegistradaPor;

    @Column(name = "ausente_em")
    private Instant ausenteEm;

    @Column(name = "codigos_informados", nullable = false)
    private int codigosInformados = 0;

    protected Inscricao() {
    }

    private Inscricao(Sessao sessao, Usuario usuario, StatusInscricao status, Instant agora) {
        this.sessao = sessao;
        this.usuario = usuario;
        this.status = status;
        this.criadaEm = agora;
        if (status == StatusInscricao.CONFIRMADA) {
            this.confirmadaEm = agora;
        }
    }

    /** Havia vaga: a inscrição já nasce confirmada. */
    public static Inscricao confirmada(Sessao sessao, Usuario usuario, Instant agora) {
        return new Inscricao(sessao, usuario, StatusInscricao.CONFIRMADA, agora);
    }

    /** Sessão lotada: entra no fim da fila de espera. */
    public static Inscricao naFilaDeEspera(Sessao sessao, Usuario usuario, Instant agora) {
        return new Inscricao(sessao, usuario, StatusInscricao.EM_ESPERA, agora);
    }

    /** Extra registrado pelo assistente para alguém que já tem conta no sistema. */
    public static Inscricao extraDeUsuario(Sessao sessao, Usuario usuario, Usuario assistente, Instant agora) {
        Inscricao inscricao = new Inscricao(sessao, usuario, StatusInscricao.CONFIRMADA, agora);
        inscricao.extra = true;
        inscricao.registradaPor = assistente;
        return inscricao;
    }

    /** Extra registrado pelo assistente para alguém sem conta (só nome e e-mail). */
    public static Inscricao extraSemConta(Sessao sessao, String nome, String email, Usuario assistente, Instant agora) {
        return extraSemConta(sessao, nome, email, null, assistente, agora);
    }

    /** Extra sem conta: nome e pelo menos e-mail ou RA (o banco também confere). */
    public static Inscricao extraSemConta(Sessao sessao, String nome, String email, String ra,
                                          Usuario assistente, Instant agora) {
        Inscricao inscricao = new Inscricao(sessao, null, StatusInscricao.CONFIRMADA, agora);
        inscricao.nomeExterno = nome.trim();
        inscricao.emailExterno = Usuario.normalizarEmail(email);
        inscricao.raExterno = Usuario.normalizarRa(ra);
        inscricao.extra = true;
        inscricao.registradaPor = assistente;
        return inscricao;
    }

    /** Monitor que fez a inscrição pela pessoa (na porta, antes de a sessão começar). */
    public void marcarRegistradaPor(Usuario responsavel) {
        this.registradaPor = responsavel;
    }

    /** Define o modo (presencial/online). Só na criação ou quando a pessoa aparece na porta. */
    public void definirModo(ModoParticipacao modo) {
        this.modo = modo == null ? ModoParticipacao.PRESENCIAL : modo;
    }

    /** Ocupa vaga da sala: confirmada e presencial. */
    public boolean ocupaVaga() {
        return status == StatusInscricao.CONFIRMADA && modo == ModoParticipacao.PRESENCIAL;
    }

    // ------------------------------------------------------------------
    // Presença (Sprint 4)
    // ------------------------------------------------------------------

    /** Entrada na sala. Só para inscrição confirmada; devolve false se a entrada já estava registrada. */
    public boolean registrarEntrada(Instant agora, MetodoPresenca metodo, Usuario registradaPor) {
        if (status != StatusInscricao.CONFIRMADA) {
            throw new IllegalStateException("Só é possível registrar presença de uma inscrição confirmada.");
        }
        if (entradaEm != null) {
            return false;
        }
        this.entradaEm = agora;
        this.presencaMetodo = metodo;
        this.presencaRegistradaPor = registradaPor;
        return true;
    }

    /** Saída da sala. Pode ser registrada de novo (vale a última). Exige entrada. */
    public void registrarSaida(Instant agora, Usuario registradaPor) {
        if (entradaEm == null) {
            throw new IllegalStateException("A entrada desta pessoa ainda não foi registrada.");
        }
        this.saidaEm = agora.isBefore(entradaEm) ? entradaEm : agora;
        if (presencaRegistradaPor == null) {
            this.presencaRegistradaPor = registradaPor;
        }
    }

    /** Participação online: mais um código válido digitado. A primeira vez conta como entrada. */
    public void registrarCodigoOnline(Instant agora) {
        if (status != StatusInscricao.CONFIRMADA || modo != ModoParticipacao.ONLINE) {
            throw new IllegalStateException("Só quem está inscrito(a) para assistir online informa códigos.");
        }
        this.codigosInformados++;
        if (entradaEm == null) {
            this.entradaEm = agora;
            this.presencaMetodo = MetodoPresenca.CODIGO_ONLINE;
        }
    }

    /**
     * Presença válida (dá direito a certificado): confirmada e, no presencial, com entrada registrada;
     * no online, com a quantidade de códigos que a sessão exige.
     */
    public boolean isPresente() {
        if (status != StatusInscricao.CONFIRMADA) {
            return false;
        }
        if (modo == ModoParticipacao.ONLINE) {
            return codigosInformados >= sessao.getCodigosExigidos();
        }
        return entradaEm != null;
    }

    /** Tolerância acabou e a pessoa não chegou: perde a vaga. */
    public void marcarAusente(Instant agora) {
        if (!ocupaVaga() || entradaEm != null) {
            throw new IllegalStateException("Só perde a vaga quem está confirmado(a) no presencial e não chegou.");
        }
        this.status = StatusInscricao.AUSENTE;
        this.ausenteEm = agora;
    }

    /**
     * Chegou na porta depois de perder a vaga (AUSENTE) ou estando na fila (EM_ESPERA), e havia vaga:
     * a mesma inscrição volta a CONFIRMADA, agora como extra e no presencial.
     */
    public void reconfirmarComoExtra(Usuario assistente, Instant agora) {
        if (status != StatusInscricao.AUSENTE && status != StatusInscricao.EM_ESPERA) {
            throw new IllegalStateException("Esta inscrição não está na fila nem marcada como ausente.");
        }
        this.status = StatusInscricao.CONFIRMADA;
        this.confirmadaEm = agora;
        this.extra = true;
        this.registradaPor = assistente;
        this.modo = ModoParticipacao.PRESENCIAL;
    }

    /** Promoção automática da fila (RN05). */
    public void confirmar(Instant agora) {
        if (status != StatusInscricao.EM_ESPERA) {
            throw new IllegalStateException("Só é possível confirmar uma inscrição que está na fila de espera.");
        }
        this.status = StatusInscricao.CONFIRMADA;
        this.confirmadaEm = agora;
    }

    /** Quem estava na fila chegou na porta e havia vaga: vira extra confirmado. */
    public void confirmarComoExtra(Usuario assistente, Instant agora) {
        confirmar(agora);
        this.extra = true;
        this.registradaPor = assistente;
    }

    public void cancelar(Instant agora) {
        if (status == StatusInscricao.CANCELADA) {
            throw new IllegalStateException("Esta inscrição já está cancelada.");
        }
        this.status = StatusInscricao.CANCELADA;
        this.canceladaEm = agora;
    }

    /** Ativa = não cancelada (confirmada, na fila ou ausente). Canceladas não contam para nada. */
    public boolean isAtiva() {
        return status != StatusInscricao.CANCELADA;
    }

    public boolean pertenceA(Long usuarioId) {
        return usuario != null && usuario.getId() != null && usuario.getId().equals(usuarioId);
    }

    public String getNomeParticipante() {
        return usuario != null ? usuario.getNome() : nomeExterno;
    }

    public String getEmailParticipante() {
        return usuario != null ? usuario.getEmail() : emailExterno;
    }

    public String getRaParticipante() {
        return usuario != null ? usuario.getRa() : raExterno;
    }

    /** Aluno EaD (informativo). Quem não tem conta conta como não-EaD. */
    public boolean isParticipanteEad() {
        return usuario != null && usuario.isEad();
    }

    public Long getId() {
        return id;
    }

    public Sessao getSessao() {
        return sessao;
    }

    public Usuario getUsuario() {
        return usuario;
    }

    public String getNomeExterno() {
        return nomeExterno;
    }

    public String getEmailExterno() {
        return emailExterno;
    }

    public StatusInscricao getStatus() {
        return status;
    }

    public boolean isExtra() {
        return extra;
    }

    public Usuario getRegistradaPor() {
        return registradaPor;
    }

    public Instant getCriadaEm() {
        return criadaEm;
    }

    public Instant getConfirmadaEm() {
        return confirmadaEm;
    }

    public Instant getCanceladaEm() {
        return canceladaEm;
    }

    public ModoParticipacao getModo() {
        return modo;
    }

    public String getRaExterno() {
        return raExterno;
    }

    public Instant getEntradaEm() {
        return entradaEm;
    }

    public Instant getSaidaEm() {
        return saidaEm;
    }

    public MetodoPresenca getPresencaMetodo() {
        return presencaMetodo;
    }

    public Usuario getPresencaRegistradaPor() {
        return presencaRegistradaPor;
    }

    public Instant getAusenteEm() {
        return ausenteEm;
    }

    public int getCodigosInformados() {
        return codigosInformados;
    }
}
