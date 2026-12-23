package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.dto.DropInResponse;
import com.taskmentor.taskmentor.dto.MentorProfileResponse;
import com.taskmentor.taskmentor.dto.NextOpenResponse;
import com.taskmentor.taskmentor.dto.TutorCardResponse;
import com.taskmentor.taskmentor.dto.TutorDirectoryResponse;
import com.taskmentor.taskmentor.exception.BadRequestException;
import com.taskmentor.taskmentor.model.MentorProfile;
import com.taskmentor.taskmentor.model.Slot;
import com.taskmentor.taskmentor.repository.MentorProfileRepository;
import com.taskmentor.taskmentor.repository.MentorProfileRepository.TutorTimes;
import com.taskmentor.taskmentor.repository.SlotRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
public class TutorDirectory {

    private static final int MAX_SIZE = 500;

    private final MentorProfileRepository mentorProfileRepository;
    private final SlotRepository slotRepository;
    private final ZoneId campusZone;

    public TutorDirectory(MentorProfileRepository mentorProfileRepository, SlotRepository slotRepository,
                          @Value("${campus.timezone}") ZoneId campusZone) {
        this.mentorProfileRepository = mentorProfileRepository;
        this.slotRepository = slotRepository;
        this.campusZone = campusZone;
    }

    @Transactional(readOnly = true)
    public TutorDirectoryResponse find(Long userId, String keyword, Long subjectId, String courseNumber, int size) {
        if (size < 1 || size > MAX_SIZE) {
            throw new BadRequestException("Ask for 1 to " + MAX_SIZE + " tutors");
        }
        TutorFilter filter = TutorFilter.of(keyword, subjectId, courseNumber);
        List<TutorTimes> found = mentorProfileRepository.findDirectory(userId, filter.keyword(), filter.subjectId(),
                filter.courseNumber(), Instant.now(), Limit.of(size + 1));
        List<TutorTimes> page = found.stream().limit(size).toList();

        Map<Long, MentorProfile> mentors = mentorProfileRepository
                .findAllWithTasks(page.stream().map(TutorTimes::getMentorId).toList()).stream()
                .collect(Collectors.toMap(MentorProfile::getMentorId, Function.identity()));
        Map<Long, Slot> sessions = slotRepository.findWithCourses(page.stream()
                        .flatMap(times -> Stream.of(times.getNextOpenId(), times.getNextDropInId()))
                        .filter(Objects::nonNull).toList()).stream()
                .collect(Collectors.toMap(Slot::getSlotId, Function.identity()));

        return new TutorDirectoryResponse(page.stream()
                .map(times -> toCard(mentors.get(times.getMentorId()), sessions.get(times.getNextOpenId()),
                        sessions.get(times.getNextDropInId()))).toList(), found.size() > size);
    }

    private TutorCardResponse toCard(MentorProfile mentor, Slot nextOpen, Slot nextDropIn) {
        return new TutorCardResponse(MentorProfileResponse.withOfferedTasks(mentor),
                nextOpen == null ? null : NextOpenResponse.from(nextOpen, campusZone),
                nextDropIn == null ? null : DropInResponse.from(nextDropIn, campusZone));
    }
}
