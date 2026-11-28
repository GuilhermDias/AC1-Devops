package org.example.ac1devops.competencias.api;

/**
 * Fachada publica do modulo de competencias (RF02). A classificacao sempre responde: se o servico de
 * ML estiver indisponivel, o nivel vem da regra de referencia e o resultado indica {@code degraded}.
 */
public interface CompetenciasApi {

    /**
     * Classifica a avaliacao e guarda o resultado como a competencia atual do colaborador.
     *
     * @throws org.example.ac1devops.progression.api.ColaboradorNotFoundException se o colaborador nao existir
     */
    CompetenciaDTO avaliar(Long colaboradorId, AvaliacaoRequestDTO avaliacao);

    /**
     * @throws org.example.ac1devops.progression.api.ColaboradorNotFoundException se o colaborador nao existir
     * @throws CompetenciaNotFoundException se o colaborador ainda nao tiver sido avaliado
     */
    CompetenciaDTO consultar(Long colaboradorId);
}
