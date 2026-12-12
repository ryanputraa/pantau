package io.github.ryanputraa.pantau.check;

import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface CheckResultRepository extends JpaRepository<CheckResult, Long> {

    List<CheckResult> findByMonitorIdOrderByCheckedAtDesc(Long monitorId, Pageable page);

    long countByMonitorIdAndCheckedAtAfter(Long monitorId, Instant after);

    long countByMonitorIdAndCheckedAtAfterAndUpTrue(Long monitorId, Instant after);

    @Query("select avg(r.latencyMs) from CheckResult r where r.monitorId = ?1 and r.checkedAt > ?2 and r.up = true")
    Double averageLatencySince(Long monitorId, Instant after);

    @Transactional
    @Modifying
    @Query("delete from CheckResult r where r.checkedAt < ?1")
    int deleteOlderThan(Instant cutoff);
}
