package com.taskmentor.taskmentor.repository;

import com.taskmentor.taskmentor.model.HourLogChange;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface HourLogChangeRepository extends JpaRepository<HourLogChange, Long> {

    @Query("SELECT c FROM HourLogChange c LEFT JOIN FETCH c.student WHERE c.hourLogId IN :hourLogIds ORDER BY c.changeId")
    List<HourLogChange> findForLogs(@Param("hourLogIds") Collection<Long> hourLogIds);
}
