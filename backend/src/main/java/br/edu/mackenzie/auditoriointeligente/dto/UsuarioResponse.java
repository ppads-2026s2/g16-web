package br.edu.mackenzie.auditoriointeligente.dto;

import br.edu.mackenzie.auditoriointeligente.model.ModalidadeAluno;
import br.edu.mackenzie.auditoriointeligente.model.PapelUsuario;
import br.edu.mackenzie.auditoriointeligente.model.Usuario;

/** precisaInformarRa: participante sem RA (ex.: conta Microsoft) — o front pede o RA antes de seguir. */
public record UsuarioResponse(
        Long id,
        String nome,
        String email,
        PapelUsuario papel,
        boolean temSenha,
        boolean contaMicrosoft,
        String ra,
        ModalidadeAluno modalidade,
        boolean precisaInformarRa
) {
    public static UsuarioResponse de(Usuario usuario) {
        return new UsuarioResponse(
                usuario.getId(),
                usuario.getNome(),
                usuario.getEmail(),
                usuario.getPapel(),
                usuario.temSenha(),
                usuario.getMicrosoftId() != null,
                usuario.getRa(),
                usuario.getModalidade(),
                usuario.getPapel() == PapelUsuario.PARTICIPANTE && usuario.getRa() == null
        );
    }
}
