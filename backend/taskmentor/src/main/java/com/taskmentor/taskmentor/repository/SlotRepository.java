package com.taskmentor.taskmentor.repository;

import com.taskmentor.taskmentor.model.Slot;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;

public interface SlotRepository extends JpaRepository<Slot, Long> {

    List<Slot> findByMentor_User_UserIdAndEndsAtAfterOrderByStartsAt(Long userId, Instant now);
}
