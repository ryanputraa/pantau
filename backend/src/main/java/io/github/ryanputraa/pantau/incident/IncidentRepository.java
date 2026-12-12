package io.github.ryanputraa.pantau.incident;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface IncidentRepository extends JpaRepository<Incident, Long> {

    Optional<Incident> findFirstByMonitorIdAndResolvedAtIsNullOrderByStartedAtDesc(Long monitorId);

    @Query("select i from Incident i where i.resolvedAt is null or i.resolvedAt > ?1 order by i.startedAt desc")
    List<Incident> findOpenOrResolvedSince(Instant since);

    List<Incident> findTop50ByOrderByStartedAtDesc();
}
