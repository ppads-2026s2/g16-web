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
import jakarta.persistence.Table;

@Entity
@Table(name = "usuario")
public class Usuario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String nome;

    /** Sempre guardado em minúsculas (a unicidade no banco também ignora maiúsculas). */
    @Column(nullable = false, length = 254)
    private String email;

    /** Hash BCrypt. Nulo para quem só entra com a conta Microsoft. */
    @Column(name = "senha_hash", length = 100)
    private String senhaHash;

    /** Identificador da conta Microsoft (claim "oid"). Nulo para quem só usa senha. */
    @Column(name = "microsoft_id", length = 100)
    private String microsoftId;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(nullable = false)
    private PapelUsuario papel = PapelUsuario.PARTICIPANTE;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;

    /** Matrícula (RA) gravada no cartão do aluno: 8 dígitos. Nulo para quem ainda não informou. */
    @Column(length = 20)
    private String ra;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(nullable = false)
    private ModalidadeAluno modalidade = ModalidadeAluno.PRESENCIAL;

    protected Usuario() {
    }

    public Usuario(String nome, String email, PapelUsuario papel) {
        this.nome = nome;
        this.email = normalizarEmail(email);
        this.papel = papel;
        this.criadoEm = Instant.now();
    }

    /**
     * RA no formato guardado: só os dígitos. Aceita "1234-5678", " 12345678 " etc.
     * Devolve null quando não há dígitos.
     */
    public static String normalizarRa(String ra) {
        if (ra == null) {
            return null;
        }
        String digitos = ra.replaceAll("[^0-9]", "");
        return digitos.isEmpty() ? null : digitos;
    }

    /** RA válido no Mackenzie: exatamente 8 dígitos (depois de normalizar). */
    public static boolean raValido(String raNormalizado) {
        return raNormalizado != null && raNormalizado.matches("\\d{8}");
    }

    public static String normalizarEmail(String email) {
        return email == null ? null : email.trim().toLowerCase();
    }

    public Long getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = nome;
    }

    public String getEmail() {
        return email;
    }

    public String getSenhaHash() {
        return senhaHash;
    }

    public void setSenhaHash(String senhaHash) {
        this.senhaHash = senhaHash;
    }

    public String getMicrosoftId() {
        return microsoftId;
    }

    public void setMicrosoftId(String microsoftId) {
        this.microsoftId = microsoftId;
    }

    public PapelUsuario getPapel() {
        return papel;
    }

    public void setPapel(PapelUsuario papel) {
        this.papel = papel;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }

    public boolean temSenha() {
        return senhaHash != null;
    }

    public String getRa() {
        return ra;
    }

    public void setRa(String ra) {
        this.ra = normalizarRa(ra);
    }

    public ModalidadeAluno getModalidade() {
        return modalidade;
    }

    public void setModalidade(ModalidadeAluno modalidade) {
        this.modalidade = modalidade == null ? ModalidadeAluno.PRESENCIAL : modalidade;
    }

    public boolean isEad() {
        return modalidade == ModalidadeAluno.EAD;
    }
}
