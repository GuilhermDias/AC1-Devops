package org.example.ac1devops.treinamentos.internal.persistence;

import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

/** Mesmas operacoes da outbox de cursos (ADR-004): reserva por update condicional, com lease. */
public interface MensagemOutboxRepository extends JpaRepository<MensagemOutboxEntity, Long> {

    @Query("select m.id from MensagemOutboxEntity m "
            + "where m.status = org.example.ac1devops.treinamentos.internal.persistence.EnvioStatus.PENDENTE "
            + "and m.nextAttemptAt <= :now order by m.id")
    List<Long> findDueIds(@Param("now") Instant now, Pageable pageable);

    /** So uma thread ou replica recebe 1. Se o processo cair, a reserva expira em {@code leaseUntil}. */
    @Transactional
    @Modifying
    @Query("update MensagemOutboxEntity m set m.attempts = m.attempts + 1, m.nextAttemptAt = :leaseUntil "
            + "where m.id = :id and m.nextAttemptAt <= :now "
            + "and m.status = org.example.ac1devops.treinamentos.internal.persistence.EnvioStatus.PENDENTE")
    int claim(@Param("id") Long id, @Param("now") Instant now, @Param("leaseUntil") Instant leaseUntil);

    @Transactional
    @Modifying
    @Query("update MensagemOutboxEntity m set m.lastError = null, "
            + "m.status = org.example.ac1devops.treinamentos.internal.persistence.EnvioStatus.PUBLICADA "
            + "where m.id = :id")
    int markPublished(@Param("id") Long id);

    @Transactional
    @Modifying
    @Query("update MensagemOutboxEntity m set m.nextAttemptAt = :nextAttemptAt, m.lastError = :lastError "
            + "where m.id = :id")
    int markFailed(@Param("id") Long id, @Param("nextAttemptAt") Instant nextAttemptAt,
            @Param("lastError") String lastError);
}
