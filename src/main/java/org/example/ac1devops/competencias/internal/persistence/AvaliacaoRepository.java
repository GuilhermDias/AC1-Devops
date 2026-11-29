package org.example.ac1devops.competencias.internal.persistence;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AvaliacaoRepository extends JpaRepository<AvaliacaoEntity, Long> {

    /** A avaliacao mais recente e a competencia atual do colaborador. */
    Optional<AvaliacaoEntity> findFirstByColaboradorIdOrderByIdDesc(Long colaboradorId);
}
