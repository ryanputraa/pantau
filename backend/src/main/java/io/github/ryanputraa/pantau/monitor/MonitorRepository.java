package io.github.ryanputraa.pantau.monitor;

import java.util.List;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface MonitorRepository extends JpaRepository<Monitor, Long> {

    List<Monitor> findAllByOrderByNameAsc();

    List<Monitor> findByEnabledTrue();

    List<Monitor> findByPublicVisibleTrueOrderByNameAsc();

    Optional<Monitor> findBySlug(String slug);

    /** Loads a monitor and locks its row until the transaction ends, so two checks can't interleave their updates. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from Monitor m where m.id = ?1")
    Optional<Monitor> findByIdForUpdate(Long id);

    boolean existsBySlug(String slug);
}
