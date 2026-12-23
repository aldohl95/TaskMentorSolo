package com.taskmentor.taskmentor.repository;

import com.taskmentor.taskmentor.enums.ApprovalStatus;
import com.taskmentor.taskmentor.model.MentorProfile;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface MentorProfileRepository extends JpaRepository<MentorProfile, Long> {

    String APPROVED = "m.approvalStatus = com.taskmentor.taskmentor.enums.ApprovalStatus.APPROVED";

    String HAS_KEYWORD = "(:keyword = '' OR " +
            "LOWER(m.firstName) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
            "LOWER(m.lastName) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
            "LOWER(m.department) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
            "LOWER(m.major) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
            "LOWER(m.company) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
            "LOWER(m.expertise) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
            "LOWER(m.industries) LIKE LOWER(CONCAT('%', :keyword, '%')))";

    String TEACHES_CHOICE = "(:subjectId IS NULL OR EXISTS (SELECT c FROM MentorCourse c WHERE c.mentor = m AND "
            + MentorCourseRepository.IS_CHOICE + "))";

    interface TutorTimes {
        Long getMentorId();

        Long getNextOpenId();

        Long getNextDropInId();
    }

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
    @Query("SELECT m FROM MentorProfile m WHERE " + APPROVED + " AND " + HAS_KEYWORD +
            " AND " + TEACHES_CHOICE)
    List<MentorProfile> search(@Param("keyword") String keyword, @Param("subjectId") Long subjectId,
                               @Param("courseNumber") String courseNumber);

    @Query("SELECT m.mentorId AS mentorId, o.slotId AS nextOpenId, d.slotId AS nextDropInId FROM MentorProfile m "
            + "LEFT JOIN LATERAL (SELECT s.slotId AS slotId, s.startsAt AS startsAt FROM Slot s WHERE s.mentor.mentorId = m.mentorId AND "
            + SlotRepository.BOOKABLE + " AND " + SlotRepository.COVERS_CHOICE + " ORDER BY s.startsAt LIMIT 1) o "
            + "LEFT JOIN LATERAL (SELECT s.slotId AS slotId, s.startsAt AS startsAt FROM Slot s WHERE s.mentor.mentorId = m.mentorId AND "
            + SlotRepository.JOINABLE + " AND " + SlotRepository.COVERS_CHOICE + " ORDER BY s.startsAt LIMIT 1) d "
            + "WHERE " + APPROVED + " AND m.user.userId <> :userId AND " + HAS_KEYWORD + " AND " + TEACHES_CHOICE
            + " ORDER BY LEAST(o.startsAt, CASE WHEN d.startsAt < :now THEN :now ELSE d.startsAt END) NULLS LAST, "
            + "LOWER(m.lastName), LOWER(m.firstName), m.mentorId")
    List<TutorTimes> findDirectory(@Param("userId") Long userId, @Param("keyword") String keyword,
                                   @Param("subjectId") Long subjectId, @Param("courseNumber") String courseNumber,
                                   @Param("now") Instant now, Limit limit);

    @EntityGraph(attributePaths = {TASKS, TASK_COURSES, TASK_SUBJECTS})
    @Query("SELECT m FROM MentorProfile m WHERE m.mentorId IN :mentorIds")
    List<MentorProfile> findAllWithTasks(@Param("mentorIds") Collection<Long> mentorIds);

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
