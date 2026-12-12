package io.github.ryanputraa.pantau.status;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DailySummaryRepository extends JpaRepository<DailySummary, Long> {

    Optional<DailySummary> findByMonitorIdAndDay(Long monitorId, LocalDate day);

    List<DailySummary> findByMonitorIdAndDayGreaterThanEqualOrderByDayAsc(Long monitorId, LocalDate from);
}
