package com.example.meetingroom.controller;

import com.example.meetingroom.dto.request.ReservationRequest;
import com.example.meetingroom.dto.request.ReviewRequest;
import com.example.meetingroom.dto.response.MonthlyStatusResponse;
import com.example.meetingroom.dto.response.ReservationResponse;
import com.example.meetingroom.dto.response.TimelineResponse;
import com.example.meetingroom.entity.Reservation;
import com.example.meetingroom.enums.ReservationStatus;
import com.example.meetingroom.repository.UserRepository;
import com.example.meetingroom.service.MeetingRoomService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/reservations")
@RequiredArgsConstructor
@Tag(name = "Reservations", description = "Meeting room reservation management")
public class ReservationController {

    private final MeetingRoomService meetingRoomService;
    private final UserRepository userRepository;

    @PostMapping
    @Operation(summary = "Create a reservation (4.1 - with conflict detection)")
    public ResponseEntity<ReservationResponse> create(
            @Valid @RequestBody ReservationRequest req,
            @AuthenticationPrincipal UserDetails userDetails) {
        Long userId = resolveUserId(userDetails);
        Reservation saved = meetingRoomService.reserveRoom(
                req.getRoomId(), userId, req.getStartTime(), req.getEndTime());
        // Populate optional fields from request
        saved.setAttendeeCount(req.getAttendeeCount());
        saved.setMeetingPurpose(req.getMeetingPurpose());
        saved.setClientCompany(req.getClientCompany());
        return ResponseEntity.status(HttpStatus.CREATED).body(ReservationResponse.from(saved));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get reservation by ID")
    public ResponseEntity<ReservationResponse> getById(@PathVariable Long id) {
        return ResponseEntity.ok(meetingRoomService.getReservationById(id));
    }

    @GetMapping
    @Operation(summary = "List reservations with optional filters (4.4 support)")
    public ResponseEntity<List<ReservationResponse>> list(
            @RequestParam(required = false) ReservationStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to) {
        return ResponseEntity.ok(meetingRoomService.getAllReservations(status, from, to));
    }

    @PutMapping("/{id}/review")
    @Operation(summary = "Approve or reject a reservation (4.2 - ADMIN only)")
    public ResponseEntity<ReservationResponse> review(
            @PathVariable Long id,
            @Valid @RequestBody ReviewRequest req,
            @AuthenticationPrincipal UserDetails userDetails) {
        Long reviewerId = resolveUserId(userDetails);
        Reservation updated = meetingRoomService.reviewReservation(
                id, reviewerId, req.getStatus(), req.getRejectionReason(), req.getRejectionNotes());
        return ResponseEntity.ok(ReservationResponse.from(updated));
    }

    @GetMapping("/timeline")
    @Operation(summary = "Daily timeline of approved reservations grouped by room (4.3)")
    public ResponseEntity<TimelineResponse> timeline(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ResponseEntity.ok(meetingRoomService.getDailyTimeline(date));
    }

    @GetMapping("/monthly")
    @Operation(summary = "Monthly reservation status breakdown (4.4)")
    public ResponseEntity<MonthlyStatusResponse> monthly(
            @RequestParam int year,
            @RequestParam int month) {
        return ResponseEntity.ok(meetingRoomService.getMonthlyStatus(year, month));
    }

    private Long resolveUserId(UserDetails userDetails) {
        return userRepository.findByEmail(userDetails.getUsername())
                .orElseThrow()
                .getId();
    }
}
