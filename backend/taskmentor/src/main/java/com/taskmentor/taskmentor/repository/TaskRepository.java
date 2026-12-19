package com.taskmentor.taskmentor.repository;

import com.taskmentor.taskmentor.enums.Category;
import com.taskmentor.taskmentor.model.Task;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TaskRepository extends JpaRepository<Task, Long> {

    String OFFERED = "SELECT t FROM Task t LEFT JOIN FETCH t.course c LEFT JOIN FETCH c.subject "
            + "WHERE t.hidden = false "
            + "AND t.mentor.approvalStatus = com.taskmentor.taskmentor.enums.ApprovalStatus.APPROVED";

    @Query(OFFERED)
    List<Task> findOffered();

    @Query(OFFERED + " AND t.taskId = :taskId")
    Optional<Task> findOffered(@Param("taskId") Long taskId);

    @Query(OFFERED + " AND t.mentor.mentorId = :mentorId")
    List<Task> findOfferedByMentor(@Param("mentorId") Long mentorId);

    @Query(OFFERED + " AND t.category = :category")
    List<Task> findOfferedByCategory(@Param("category") Category category);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM Task t WHERE t.taskId = :taskId")
    Optional<Task> findByIdForUpdate(@Param("taskId") Long taskId);

    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("SELECT t FROM Task t WHERE t.taskId = :taskId")
    Optional<Task> findByIdForShare(@Param("taskId") Long taskId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM Task t WHERE t.course.courseId = :courseId")
    Optional<Task> findByCourseIdForUpdate(@Param("courseId") Long courseId);

    @Modifying
    @Query("UPDATE Task t SET t.title = CONCAT(:titleStart, "
            + "(SELECT c.number FROM MentorCourse c WHERE c.courseId = t.course.courseId)) "
            + "WHERE t.course.courseId IN (SELECT c.courseId FROM MentorCourse c WHERE c.subject.subjectId = :subjectId)")
    void retitleTutoring(@Param("subjectId") Long subjectId, @Param("titleStart") String titleStart);
}
