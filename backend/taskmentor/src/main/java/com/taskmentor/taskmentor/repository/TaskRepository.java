package com.taskmentor.taskmentor.repository;

import com.taskmentor.taskmentor.enums.ApprovalStatus;
import com.taskmentor.taskmentor.enums.Category;
import com.taskmentor.taskmentor.model.MentorProfile;
import com.taskmentor.taskmentor.model.Task;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TaskRepository extends JpaRepository<Task, Long> {

    List<Task> findByMentor(MentorProfile mentor);

    List<Task> findByMentor_ApprovalStatus(ApprovalStatus approvalStatus);

    Optional<Task> findByTaskIdAndMentor_ApprovalStatus(Long taskId, ApprovalStatus approvalStatus);

    List<Task> findByMentor_MentorIdAndMentor_ApprovalStatus(Long mentorId, ApprovalStatus approvalStatus);

    List<Task> findByCategoryAndMentor_ApprovalStatus(Category category, ApprovalStatus approvalStatus);

    List<Task> findByMentorAndCategory(MentorProfile mentor, Category category);
}
