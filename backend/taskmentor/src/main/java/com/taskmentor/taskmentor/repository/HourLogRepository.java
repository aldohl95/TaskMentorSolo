package com.taskmentor.taskmentor.repository;

import com.taskmentor.taskmentor.model.HourLog;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

public interface HourLogRepository extends JpaRepository<HourLog, Long> {

    boolean existsBySlot_SlotId(Long slotId);

    List<HourLog> findBySlot_SlotIdIn(Collection<Long> slotIds);

    default Map<Long, Integer> findMinutesBySlot(Collection<Long> slotIds) {
        return findBySlot_SlotIdIn(slotIds).stream()
                .collect(Collectors.toMap(log -> log.getSlot().getSlotId(), HourLog::getMinutes));
    }

    @Query("SELECT h FROM HourLog h JOIN FETCH h.slot s JOIN FETCH s.mentor "
            + "WHERE h.status = com.taskmentor.taskmentor.enums.HourLogStatus.LOGGED "
            + "AND (s.dropIn = FALSE OR s.endsAt < :checkInClosedBy) "
            + "AND NOT EXISTS (SELECT a FROM Attendance a WHERE a.slot = s) ORDER BY s.startsAt, h.hourLogId")
    List<HourLog> findNobodyCame(@Param("checkInClosedBy") Instant checkInClosedBy);

    @Query("SELECT h.slot.slotId FROM HourLog h WHERE h.hourLogId = :hourLogId")
    Optional<Long> findSlotId(@Param("hourLogId") Long hourLogId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT h FROM HourLog h WHERE h.slot.slotId = :slotId")
    Optional<HourLog> findBySlotIdForUpdate(@Param("slotId") Long slotId);
}
