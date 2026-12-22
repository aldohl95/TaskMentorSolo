package com.taskmentor.taskmentor.repository;

import com.taskmentor.taskmentor.model.StudentProfile;
import com.taskmentor.taskmentor.model.User;
import com.taskmentor.taskmentor.exception.ConflictException;
import jakarta.persistence.LockModeType;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface StudentProfileRepository extends JpaRepository<StudentProfile, Long> {

    Optional<StudentProfile> findByUser(User user);

    Optional<StudentProfile> findByUser_UserId(Long userId);

    boolean existsByUser_UserId(Long userId);

    default StudentProfile saveWithUniqueCollegeId(StudentProfile profile) {
        try {
            return saveAndFlush(profile);
        } catch (DataIntegrityViolationException e) {
            if (String.valueOf(e.getMostSpecificCause().getMessage()).contains("students_college_id_key")) {
                throw new ConflictException("Another student already has that college ID");
            }
            throw e;
        }
    }

    @Query("SELECT s FROM StudentProfile s JOIN FETCH s.user u WHERE lower(u.email) = lower(:email)")
    Optional<StudentProfile> findByWholeEmail(@Param("email") String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM StudentProfile s WHERE s.studentId = :studentId")
    Optional<StudentProfile> findByIdForUpdate(@Param("studentId") Long studentId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM StudentProfile s WHERE s.user.userId = :userId")
    Optional<StudentProfile> findByUserIdForUpdate(@Param("userId") Long userId);
}
