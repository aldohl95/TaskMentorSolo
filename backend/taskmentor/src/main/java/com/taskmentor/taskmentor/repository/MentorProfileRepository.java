package com.taskmentor.taskmentor.repository;

import com.taskmentor.taskmentor.enums.ApprovalStatus;
import com.taskmentor.taskmentor.model.MentorProfile;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MentorProfileRepository extends JpaRepository<MentorProfile, Long> {

    String APPROVED = "m.approvalStatus = com.taskmentor.taskmentor.enums.ApprovalStatus.APPROVED";

    String TASKS = "tasks";
    String TASK_COURSES = "tasks.course";
    String TASK_SUBJECTS = "tasks.course.subject";

    @EntityGraph(attributePaths = {TASKS, TASK_COURSES, TASK_SUBJECTS})
    Optional<MentorProfile> findByUser_UserId(Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT m FROM MentorProfile m WHERE m.user.userId = :userId")
    Optional<MentorProfile> findByUserIdForUpdate(@Param("userId") Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT m FROM MentorProfile m WHERE m.mentorId = :mentorId")
    Optional<MentorProfile> findByIdForUpdate(@Param("mentorId") Long mentorId);

    @EntityGraph(attributePaths = {"user", "user.roles"})
    List<MentorProfile> findByApprovalStatusOrderBySubmittedAt(ApprovalStatus approvalStatus);

    @EntityGraph(attributePaths = {TASKS, TASK_COURSES, TASK_SUBJECTS})
    Optional<MentorProfile> findByMentorIdAndApprovalStatus(Long mentorId, ApprovalStatus approvalStatus);

    boolean existsByMentorIdAndApprovalStatus(Long mentorId, ApprovalStatus approvalStatus);

    // Search mentors by various criteria
    @EntityGraph(attributePaths = {TASKS, TASK_COURSES, TASK_SUBJECTS})
    @Query("SELECT m FROM MentorProfile m WHERE " + APPROVED + " AND (:keyword = '' OR " +
            "LOWER(m.firstName) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
            "LOWER(m.lastName) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
            "LOWER(m.department) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
            "LOWER(m.major) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
            "LOWER(m.company) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
            "LOWER(m.expertise) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
            "LOWER(m.industries) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
            "AND (:subjectId IS NULL OR EXISTS (SELECT c FROM MentorCourse c WHERE c.mentor = m " +
            "AND c.subject.subjectId = :subjectId AND (:courseNumber IS NULL OR c.number = :courseNumber) " +
            "AND c.status = com.taskmentor.taskmentor.enums.CourseStatus.APPROVED))")
    List<MentorProfile> search(@Param("keyword") String keyword, @Param("subjectId") Long subjectId,
                               @Param("courseNumber") String courseNumber);

    // Filter by industry
    @EntityGraph(attributePaths = {TASKS, TASK_COURSES, TASK_SUBJECTS})
    @Query("SELECT m FROM MentorProfile m WHERE " + APPROVED
            + " AND LOWER(m.industries) LIKE LOWER(CONCAT('%', :industry, '%'))")
    List<MentorProfile> findByIndustry(@Param("industry") String industry);

    // Filter by expertise
    @EntityGraph(attributePaths = {TASKS, TASK_COURSES, TASK_SUBJECTS})
    @Query("SELECT m FROM MentorProfile m WHERE " + APPROVED
            + " AND LOWER(m.expertise) LIKE LOWER(CONCAT('%', :expertise, '%'))")
    List<MentorProfile> findByExpertise(@Param("expertise") String expertise);
}
