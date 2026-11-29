package org.example.ac1devops.competencias.internal.domain;

/**
 * Regra do comportamento degradado, sem Spring nem HTTP: sem resposta do servico de ML, o nivel vem da
 * {@link RegraDeReferencia} e o resultado indica isso.
 */
public class ClassificacaoService {

    private final ClassificacaoPort classificacaoPort;

    public ClassificacaoService(ClassificacaoPort classificacaoPort) {
        this.classificacaoPort = classificacaoPort;
    }

    public Classificacao classificar(Avaliacao avaliacao) {
        try {
            return classificacaoPort.classificar(avaliacao);
        } catch (ClassificacaoIndisponivelException indisponivel) {
            return RegraDeReferencia.classificar(avaliacao);
        }
    }
}
