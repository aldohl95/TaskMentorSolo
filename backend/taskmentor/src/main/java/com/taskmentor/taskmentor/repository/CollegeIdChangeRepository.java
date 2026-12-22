package com.taskmentor.taskmentor.repository;

import com.taskmentor.taskmentor.model.CollegeIdChange;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CollegeIdChangeRepository extends JpaRepository<CollegeIdChange, Long> {

    List<CollegeIdChange> findByStudentIdOrderByChangeId(Long studentId);
}
