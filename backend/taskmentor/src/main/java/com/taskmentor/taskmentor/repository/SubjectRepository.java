package com.taskmentor.taskmentor.repository;

import com.taskmentor.taskmentor.model.Subject;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SubjectRepository extends JpaRepository<Subject, Long> {

    List<Subject> findAllByOrderByName();

    List<Subject> findByRetiredFalseOrderByName();

    Optional<Subject> findByNameIgnoreCase(String name);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM Subject s WHERE s.subjectId = :subjectId")
    Optional<Subject> findByIdForUpdate(@Param("subjectId") Long subjectId);
}
