package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.dto.SubjectRequest;
import com.taskmentor.taskmentor.dto.SubjectResponse;
import com.taskmentor.taskmentor.dto.TutoredSubjectResponse;
import com.taskmentor.taskmentor.exception.ConflictException;
import com.taskmentor.taskmentor.exception.NotFoundException;
import com.taskmentor.taskmentor.model.MentorCourse;
import com.taskmentor.taskmentor.model.Subject;
import com.taskmentor.taskmentor.model.Task;
import com.taskmentor.taskmentor.repository.MentorCourseRepository;
import com.taskmentor.taskmentor.repository.SubjectRepository;
import com.taskmentor.taskmentor.repository.TaskRepository;
import com.taskmentor.taskmentor.util.CourseNumber;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class SubjectService {

    private final SubjectRepository subjectRepository;
    private final MentorCourseRepository courseRepository;
    private final TaskRepository taskRepository;

    public SubjectService(SubjectRepository subjectRepository, MentorCourseRepository courseRepository,
                          TaskRepository taskRepository) {
        this.subjectRepository = subjectRepository;
        this.courseRepository = courseRepository;
        this.taskRepository = taskRepository;
    }

    @Transactional(readOnly = true)
    public List<SubjectResponse> listAll() {
        return subjectRepository.findAllByOrderByName().stream().map(SubjectResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<SubjectResponse> listOpen() {
        return subjectRepository.findByRetiredFalseOrderByName().stream().map(SubjectResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<TutoredSubjectResponse> listTutored() {
        return courseRepository.findActive().stream()
                .collect(Collectors.groupingBy(MentorCourse::getSubject, LinkedHashMap::new,
                        Collectors.mapping(MentorCourse::getNumber, Collectors.toSet())))
                .entrySet().stream()
                .map(entry -> new TutoredSubjectResponse(entry.getKey().getSubjectId(), entry.getKey().getName(),
                        entry.getValue().stream().sorted(CourseNumber.ORDER).toList()))
                .toList();
    }

    @Transactional
    public SubjectResponse create(SubjectRequest request) {
        requireNameFree(request.name(), null);
        return SubjectResponse.from(subjectRepository.save(new Subject(request.name())));
    }

    @Transactional
    public SubjectResponse rename(Long subjectId, String name) {
        Subject subject = lock(subjectId);
        requireNameFree(name, subjectId);
        subject.setName(name);
        taskRepository.retitleTutoring(subjectId, Task.tutoringTitle(name, ""));
        return SubjectResponse.from(subject);
    }

    @Transactional
    public SubjectResponse setRetired(Long subjectId, boolean retired) {
        Subject subject = lock(subjectId);
        subject.setRetired(retired);
        return SubjectResponse.from(subject);
    }

    private Subject lock(Long subjectId) {
        return subjectRepository.findByIdForUpdate(subjectId)
                .orElseThrow(() -> new NotFoundException("Subject not found"));
    }

    private void requireNameFree(String name, Long exceptSubjectId) {
        subjectRepository.findByNameIgnoreCase(name)
                .filter(existing -> !existing.getSubjectId().equals(exceptSubjectId))
                .ifPresent(existing -> {
                    throw new ConflictException("That subject is already on the list");
                });
    }
}
