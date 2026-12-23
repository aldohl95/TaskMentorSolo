package com.taskmentor.taskmentor.controller;

import com.taskmentor.taskmentor.dto.BookingCancelRequest;
import com.taskmentor.taskmentor.dto.BookingRequest;
import com.taskmentor.taskmentor.dto.BookingResponse;
import com.taskmentor.taskmentor.dto.DropInsResponse;
import com.taskmentor.taskmentor.dto.OpenSlotResponse;
import com.taskmentor.taskmentor.security.AuthUser;
import com.taskmentor.taskmentor.service.BookingService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api")
public class BookingController {

    private final BookingService bookingService;

    public BookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @GetMapping("/mentors/{mentorId}/slots")
    @PreAuthorize("hasRole('STUDENT')")
    public List<OpenSlotResponse> getBookableSlots(@PathVariable Long mentorId, @AuthenticationPrincipal AuthUser me) {
        return bookingService.getBookableSlots(mentorId, me.userId());
    }

    @GetMapping("/mentors/{mentorId}/drop-ins")
    @PreAuthorize("hasRole('STUDENT')")
    public DropInsResponse getDropIns(@PathVariable Long mentorId, @AuthenticationPrincipal AuthUser me) {
        return bookingService.getDropIns(mentorId, me.userId());
    }

    @PostMapping("/bookings")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<BookingResponse> book(@Valid @RequestBody BookingRequest request,
                                                @AuthenticationPrincipal AuthUser me) {
        BookingResponse created = bookingService.book(me.userId(), request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(created.bookingId()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PostMapping("/bookings/{bookingId}/cancel")
    @PreAuthorize("hasRole('STUDENT')")
    public BookingResponse cancel(@PathVariable Long bookingId,
                                  @Valid @RequestBody(required = false) BookingCancelRequest request,
                                  @AuthenticationPrincipal AuthUser me) {
        return bookingService.cancel(bookingId, me.userId(), request == null ? null : request.reason());
    }

    @GetMapping("/bookings/{bookingId}")
    public BookingResponse getBooking(@PathVariable Long bookingId, @AuthenticationPrincipal AuthUser me) {
        return bookingService.getBooking(bookingId, me.userId());
    }

    @GetMapping("/bookings/student")
    @PreAuthorize("hasRole('STUDENT')")
    public List<BookingResponse> getMyBookingsAsStudent(@AuthenticationPrincipal AuthUser me) {
        return bookingService.getBookingsForStudent(me.userId());
    }

    @GetMapping("/bookings/mentor")
    @PreAuthorize("hasRole('MENTOR')")
    public List<BookingResponse> getMyBookingsAsMentor(@AuthenticationPrincipal AuthUser me) {
        return bookingService.getBookingsForMentor(me.userId());
    }
}
