package br.edu.mackenzie.auditoriointeligente.service;

/**
 * Retrato da ocupação de uma sessão.
 *
 * @param confirmadas inscrições confirmadas no PRESENCIAL, INCLUINDO os extras (são as que ocupam vaga)
 * @param extras      quantos dos confirmados foram registrados como extra pelo assistente
 * @param emEspera    tamanho da fila de espera
 * @param canceladas  histórico de cancelamentos
 * @param online      confirmadas no modo online (não ocupam vaga)
 * @param ausentes    perderam a vaga por não comparecer até o fim da tolerância
 * @param comPresenca confirmadas com entrada registrada (presencial) ou com algum código digitado (online)
 */
public record OcupacaoSessao(long confirmadas, long extras, long emEspera, long canceladas,
                             long online, long ausentes, long comPresenca) {

    public static final OcupacaoSessao VAZIA = new OcupacaoSessao(0, 0, 0, 0, 0, 0, 0);

    public OcupacaoSessao(long confirmadas, long extras, long emEspera, long canceladas) {
        this(confirmadas, extras, emEspera, canceladas, 0, 0, 0);
    }

    public long vagasRestantes(int vagas) {
        return Math.max(0, vagas - confirmadas);
    }

    public boolean lotada(int vagas) {
        return confirmadas >= vagas;
    }
}
