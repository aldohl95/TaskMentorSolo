package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.dto.TaskRequest;
import com.taskmentor.taskmentor.dto.TaskResponse;
import com.taskmentor.taskmentor.enums.Category;
import com.taskmentor.taskmentor.exception.BadRequestException;
import com.taskmentor.taskmentor.exception.ConflictException;
import com.taskmentor.taskmentor.exception.ForbiddenException;
import com.taskmentor.taskmentor.exception.NotFoundException;
import com.taskmentor.taskmentor.model.MentorProfile;
import com.taskmentor.taskmentor.model.Task;
import com.taskmentor.taskmentor.repository.MentorProfileRepository;
import com.taskmentor.taskmentor.repository.TaskRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class TaskService {

    private final TaskRepository taskRepository;
    private final MentorProfileRepository mentorProfileRepository;

    public TaskService(TaskRepository taskRepository, MentorProfileRepository mentorProfileRepository) {
        this.taskRepository = taskRepository;
        this.mentorProfileRepository = mentorProfileRepository;
    }

    @Transactional
    public TaskResponse createTask(Long userId, TaskRequest request) {
        MentorProfile mentor = mentorProfileRepository.findByUserIdForUpdate(userId)
                .orElseThrow(() -> new ConflictException("Complete your mentor profile before creating tasks"));
        mentor.requireApproved();
        requireNotTutoring(request);

        Task task = new Task();
        task.setMentor(mentor);
        task.setTitle(request.getTitle());
        task.setDescription(request.getDescription());
        task.setDuration(request.getDuration());
        task.setCategory(request.getCategory());

        task = taskRepository.save(task);

        return TaskResponse.from(task);
    }

    @Transactional
    public TaskResponse updateTask(Long taskId, Long userId, TaskRequest request) {
        Task task = findOwnTaskLockingMentor(taskId, userId, "edit");

        if (task.getCourse() == null) {
            requireNotTutoring(request);
            task.setTitle(request.getTitle());
            task.setCategory(request.getCategory());
        }
        task.setDescription(request.getDescription());
        task.setDuration(request.getDuration());

        return TaskResponse.from(task);
    }

    @Transactional
    public void deleteTask(Long taskId, Long userId) {
        Task task = findOwnTaskLockingMentor(taskId, userId, "delete");

        if (task.getCourse() != null) {
            throw new ConflictException("Drop the course to stop offering this");
        }
        task.hide();
    }

    private static void requireNotTutoring(TaskRequest request) {
        if (request.getCategory() == Category.TUTORING) {
            throw new BadRequestException("Ask for a course to offer tutoring");
        }
    }

    private Task findOwnTaskLockingMentor(Long taskId, Long userId, String action) {
        mentorProfileRepository.findByUserIdForUpdate(userId);
        Task task = taskRepository.findByIdForUpdate(taskId)
                .filter(found -> !found.isHidden())
                .orElseThrow(() -> new NotFoundException("Task not found"));
        if (!task.getMentor().getUser().getUserId().equals(userId)) {
            throw new ForbiddenException("You can only " + action + " your own tasks");
        }
        task.getMentor().requireApproved();
        return task;
    }

    public TaskResponse getTask(Long taskId) {
        Task task = taskRepository.findOffered(taskId)
                .orElseThrow(() -> new NotFoundException("Task not found"));
        return TaskResponse.from(task);
    }

    public List<TaskResponse> getTasksByMentor(Long mentorId) {
        return taskRepository.findOfferedByMentor(mentorId).stream()
                .map(TaskResponse::from)
                .collect(Collectors.toList());
    }

    public List<TaskResponse> getTasksByCategory(Category category) {
        return taskRepository.findOfferedByCategory(category).stream()
                .map(TaskResponse::from)
                .collect(Collectors.toList());
    }

    public List<TaskResponse> getAllTasks() {
        return taskRepository.findOffered().stream()
                .map(TaskResponse::from)
                .collect(Collectors.toList());
    }
}
