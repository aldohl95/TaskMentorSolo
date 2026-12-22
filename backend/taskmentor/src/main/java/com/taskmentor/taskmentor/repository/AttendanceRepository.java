package com.taskmentor.taskmentor.repository;

import com.taskmentor.taskmentor.model.Attendance;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AttendanceRepository extends JpaRepository<Attendance, Long> {

    @Query("SELECT COUNT(a) > 0 FROM Attendance a WHERE a.student.studentId = :studentId "
            + "AND a.status IN (com.taskmentor.taskmentor.enums.AttendanceStatus.CONFIRMED, "
            + "com.taskmentor.taskmentor.enums.AttendanceStatus.ADMIN_CONFIRMED)")
    boolean hasConfirmed(@Param("studentId") Long studentId);

    @Query("SELECT a FROM Attendance a JOIN FETCH a.student WHERE a.slot.slotId IN :slotIds ORDER BY a.attendanceId")
    List<Attendance> findForSlots(@Param("slotIds") Collection<Long> slotIds);

    @Query("SELECT a FROM Attendance a JOIN FETCH a.slot s JOIN FETCH s.mentor "
            + "WHERE a.student.user.userId = :userId ORDER BY s.startsAt DESC, a.attendanceId")
    List<Attendance> findForStudent(@Param("userId") Long userId);

    @Query("SELECT a.slot.slotId FROM Attendance a WHERE a.attendanceId = :attendanceId "
            + "AND a.student.user.userId = :userId")
    Optional<Long> findSlotIdForStudent(@Param("attendanceId") Long attendanceId, @Param("userId") Long userId);

    @Query("SELECT a FROM Attendance a JOIN FETCH a.slot s JOIN FETCH s.mentor JOIN FETCH a.student "
            + "WHERE a.status = com.taskmentor.taskmentor.enums.AttendanceStatus.DISPUTED "
            + "OR (a.status = com.taskmentor.taskmentor.enums.AttendanceStatus.WAITING AND a.createdAt < :answeredBy) "
            + "ORDER BY s.startsAt, a.attendanceId")
    List<Attendance> findWaitingForAdmin(@Param("answeredBy") Instant answeredBy);

    @Query("SELECT a.slot.slotId FROM Attendance a WHERE a.attendanceId = :attendanceId")
    Optional<Long> findSlotId(@Param("attendanceId") Long attendanceId);

    boolean existsBySlot_SlotId(Long slotId);

    Optional<Attendance> findBySlot_SlotIdAndStudent_StudentId(Long slotId, Long studentId);
}
