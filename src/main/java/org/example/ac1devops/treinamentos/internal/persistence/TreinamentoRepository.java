package org.example.ac1devops.treinamentos.internal.persistence;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TreinamentoRepository extends JpaRepository<TreinamentoEntity, Long> {

    List<TreinamentoEntity> findTop100ByOrderByIdDesc();
}
