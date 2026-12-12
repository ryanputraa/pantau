package io.github.ryanputraa.pantau.monitor;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MonitorRepository extends JpaRepository<Monitor, Long> {

    List<Monitor> findAllByOrderByNameAsc();

    List<Monitor> findByEnabledTrue();

    List<Monitor> findByPublicVisibleTrueOrderByNameAsc();

    Optional<Monitor> findBySlug(String slug);

    boolean existsBySlug(String slug);
}
