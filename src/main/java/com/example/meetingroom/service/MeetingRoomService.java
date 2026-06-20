package com.example.meetingroom.service;

import com.example.meetingroom.dto.response.MonthlyStatusResponse;
import com.example.meetingroom.dto.response.ReservationResponse;
import com.example.meetingroom.dto.response.TimelineResponse;
import com.example.meetingroom.entity.Reservation;
import com.example.meetingroom.entity.Room;
import com.example.meetingroom.entity.User;
import com.example.meetingroom.enums.ReservationStatus;
import com.example.meetingroom.exception.ResourceNotFoundException;
import com.example.meetingroom.exception.RoomNotAvailableException;
import com.example.meetingroom.repository.ReservationRepository;
import com.example.meetingroom.repository.RoomRepository;
import com.example.meetingroom.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class MeetingRoomService {

    private final ReservationRepository reservationRepository;
    private final RoomRepository roomRepository;
    private final UserRepository userRepository;

    /**
     * 4.1 Reserve a room.
     * Uses pessimistic write lock on the Room row to prevent concurrent double-bookings.
     * Checks for overlapping PROCESSING or APPROVED reservations before saving.
     */
    @Transactional
    public Reservation reserveRoom(Long roomId, Long userId, LocalDateTime start, LocalDateTime end) {
        if (!start.isBefore(end)) {
            throw new IllegalArgumentException("Start time must be before end time");
        }

        // Acquire pessimistic lock on the room row — blocks concurrent threads trying to book the same room
        Room room = roomRepository.findByIdWithLock(roomId)
                .orElseThrow(() -> new ResourceNotFoundException("Room not found: " + roomId));

        if (!room.getActive()) {
            throw new IllegalArgumentException("Room is not available for booking");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));

        // Check for time-slot conflicts within the same transaction / lock scope
        List<Reservation> conflicts = reservationRepository.findConflictingReservations(roomId, start, end);
        if (!conflicts.isEmpty()) {
            throw new RoomNotAvailableException(
                    String.format("Room '%s' is already booked from %s to %s", room.getName(), start, end));
        }

        Reservation reservation = Reservation.builder()
                .room(room)
                .user(user)
                .startTime(start)
                .endTime(end)
                .status(ReservationStatus.PROCESSING)
                .build();

        Reservation saved = reservationRepository.save(reservation);
        // Generate human-readable code based on the auto-generated ID
        saved.setReservationCode(String.format("MTGRES%04d", saved.getId()));
        return reservationRepository.save(saved);
    }

    /**
     * 4.2 Approve or reject a reservation. Only admins should call this.
     */
    @Transactional
    public Reservation reviewReservation(Long reservationId, Long reviewerId,
                                         ReservationStatus newStatus, String reason, String notes) {
        if (newStatus == ReservationStatus.PROCESSING) {
            throw new IllegalArgumentException("Cannot set status back to PROCESSING");
        }

        Reservation reservation = reservationRepository.findById(reservationId)
                .orElseThrow(() -> new ResourceNotFoundException("Reservation not found: " + reservationId));

        if (reservation.getStatus() != ReservationStatus.PROCESSING) {
            throw new IllegalArgumentException("Only PROCESSING reservations can be reviewed");
        }

        if (newStatus == ReservationStatus.REJECTED && (reason == null || reason.isBlank())) {
            throw new IllegalArgumentException("Rejection reason is required when rejecting a reservation");
        }

        User reviewer = userRepository.findById(reviewerId)
                .orElseThrow(() -> new ResourceNotFoundException("Reviewer not found: " + reviewerId));

        reservation.setStatus(newStatus);
        reservation.setReviewedBy(reviewer);
        reservation.setReviewedAt(LocalDateTime.now());
        if (newStatus == ReservationStatus.REJECTED) {
            reservation.setRejectionReason(reason);
            reservation.setRejectionNotes(notes);
        }
        return reservationRepository.save(reservation);
    }

    /**
     * 4.3 Timeline API: all approved reservations for a given date, grouped by room, sorted by time.
     */
    @Transactional(readOnly = true)
    public TimelineResponse getDailyTimeline(LocalDate date) {
        LocalDateTime startOfDay = date.atStartOfDay();
        LocalDateTime endOfDay = date.plusDays(1).atStartOfDay();

        List<Reservation> reservations = reservationRepository.findApprovedByDate(startOfDay, endOfDay);

        Map<Long, List<Reservation>> byRoom = reservations.stream()
                .collect(Collectors.groupingBy(r -> r.getRoom().getId()));

        List<TimelineResponse.RoomTimeline> roomTimelines = byRoom.entrySet().stream()
                .map(entry -> {
                    Reservation first = entry.getValue().get(0);
                    List<TimelineResponse.TimeSlot> slots = entry.getValue().stream()
                            .map(r -> TimelineResponse.TimeSlot.builder()
                                    .reservationCode(r.getReservationCode())
                                    .startTime(r.getStartTime().toLocalTime())
                                    .endTime(r.getEndTime().toLocalTime())
                                    .bookerName(r.getUser().getUsername())
                                    .bookerDepartment(r.getUser().getDepartment())
                                    .meetingPurpose(r.getMeetingPurpose())
                                    .clientCompany(r.getClientCompany())
                                    .attendeeCount(r.getAttendeeCount())
                                    .build())
                            .toList();
                    return TimelineResponse.RoomTimeline.builder()
                            .roomId(first.getRoom().getId())
                            .roomName(first.getRoom().getName())
                            .capacity(first.getRoom().getCapacity())
                            .timeslots(slots)
                            .build();
                })
                .sorted((a, b) -> a.getRoomName().compareTo(b.getRoomName()))
                .toList();

        return TimelineResponse.builder()
                .date(date)
                .rooms(roomTimelines)
                .build();
    }

    /**
     * 4.4 Monthly status: breakdown of reservations by status for a given year/month.
     */
    @Transactional(readOnly = true)
    public MonthlyStatusResponse getMonthlyStatus(int year, int month) {
        YearMonth ym = YearMonth.of(year, month);
        LocalDateTime start = ym.atDay(1).atStartOfDay();
        LocalDateTime end = ym.atEndOfMonth().plusDays(1).atStartOfDay();

        List<Reservation> all = reservationRepository.findByMonth(start, end);

        Map<ReservationStatus, List<ReservationResponse>> grouped = all.stream()
                .collect(Collectors.groupingBy(
                        Reservation::getStatus,
                        Collectors.mapping(ReservationResponse::from, Collectors.toList())
                ));

        List<ReservationResponse> processing = grouped.getOrDefault(ReservationStatus.PROCESSING, List.of());
        List<ReservationResponse> approved   = grouped.getOrDefault(ReservationStatus.APPROVED,   List.of());
        List<ReservationResponse> rejected   = grouped.getOrDefault(ReservationStatus.REJECTED,   List.of());

        return MonthlyStatusResponse.builder()
                .year(year)
                .month(month)
                .totalCount(all.size())
                .processingCount(processing.size())
                .approvedCount(approved.size())
                .rejectedCount(rejected.size())
                .processing(processing)
                .approved(approved)
                .rejected(rejected)
                .build();
    }

    /**
     * JOIN query: all reservations for a specific room with user info (as required by spec).
     */
    @Transactional(readOnly = true)
    public List<Reservation> getReservationsByRoomId(Long roomId) {
        if (!roomRepository.existsById(roomId)) {
            throw new ResourceNotFoundException("Room not found: " + roomId);
        }
        return reservationRepository.findByRoomIdWithUser(roomId);
    }

    @Transactional(readOnly = true)
    public List<ReservationResponse> getAllReservations(ReservationStatus status,
                                                        LocalDateTime from, LocalDateTime to) {
        return reservationRepository.findAllWithFilters(status, from, to).stream()
                .map(ReservationResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public ReservationResponse getReservationById(Long id) {
        Reservation r = reservationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Reservation not found: " + id));
        return ReservationResponse.from(r);
    }
}
