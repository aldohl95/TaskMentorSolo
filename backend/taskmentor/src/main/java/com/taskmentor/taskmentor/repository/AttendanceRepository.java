package com.taskmentor.taskmentor.repository;

import com.taskmentor.taskmentor.model.Attendance;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface AttendanceRepository extends JpaRepository<Attendance, Long> {

    @Query("SELECT COUNT(a) > 0 FROM Attendance a WHERE a.student.studentId = :studentId "
            + "AND a.status IN (com.taskmentor.taskmentor.enums.AttendanceStatus.CONFIRMED, "
            + "com.taskmentor.taskmentor.enums.AttendanceStatus.ADMIN_CONFIRMED)")
    boolean hasConfirmed(@Param("studentId") Long studentId);

    Optional<Attendance> findBySlot_SlotIdAndStudent_StudentId(Long slotId, Long studentId);
}
