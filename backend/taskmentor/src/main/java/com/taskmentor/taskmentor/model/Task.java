package com.taskmentor.taskmentor.model;

import com.taskmentor.taskmentor.enums.Category;
import jakarta.persistence.*;
import org.springframework.boot.autoconfigure.web.WebProperties;

@Entity
@Table(name = "tasks")
public class Task {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "task_id", nullable = false, updatable = false)
    private Long taskId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "mentor_id")
    private MentorProfile mentor;

    private String title;
    private String description;
    private Integer duration;

    @Enumerated(EnumType.STRING)
    private Category category;

    private boolean hidden;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "course_id")
    private MentorCourse course;

    public Task() {

    }

    public static Task tutoring(MentorCourse course) {
        Task task = new Task();
        task.mentor = course.getMentor();
        task.course = course;
        task.category = Category.TUTORING;
        task.title = tutoringTitle(course.getSubject().getName(), course.getNumber());
        task.description = "Help with " + course.getName();
        task.duration = 30;
        return task;
    }

    public static String tutoringTitle(String subject, String number) {
        return "Tutoring: " + subject + " " + number;
    }

    public boolean isHidden() {
        return hidden;
    }

    public void hide() {
        hidden = true;
    }

    public void show() {
        hidden = false;
    }

    public MentorCourse getCourse() {
        return course;
    }

    public Task(Long taskId, MentorProfile mentor, String title, String description, Integer duration,
                Category category) {
        this.taskId = taskId;
        this.mentor = mentor;
        this.title = title;
        this.description = description;
        this.duration = duration;
        this.category = category;
    }

    public Long getTaskId() {
        return taskId;
    }

    public void setTaskId(Long taskId) {
        this.taskId = taskId;
    }

    public MentorProfile getMentor() {
        return mentor;
    }

    public void setMentor(MentorProfile mentor) {
        this.mentor = mentor;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Integer getDuration() {
        return duration;
    }

    public void setDuration(Integer duration) {
        this.duration = duration;
    }


    public Category getCategory() {
        return category;
    }

    public void setCategory(Category category) {
        this.category = category;
    }

    @Override
    public String toString() {
        return "Task{" +
                "taskId=" + taskId +
                ", title='" + title + '\'' +
                ", description='" + description + '\'' +
                ", duration=" + duration + " min" +
                ", category='" + category + '\'' +
                '}';
    }

}