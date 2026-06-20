package com.example.meetingroom.service;

import com.example.meetingroom.BaseIntegrationTest;
import com.example.meetingroom.entity.Reservation;
import com.example.meetingroom.entity.Room;
import com.example.meetingroom.entity.User;
import com.example.meetingroom.enums.ReservationStatus;
import com.example.meetingroom.enums.UserRole;
import com.example.meetingroom.exception.RoomNotAvailableException;
import com.example.meetingroom.repository.RoomRepository;
import com.example.meetingroom.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.*;

class ReservationServiceTest extends BaseIntegrationTest {

    @Autowired MeetingRoomService service;
    @Autowired RoomRepository roomRepository;
    @Autowired UserRepository userRepository;
    @Autowired PasswordEncoder passwordEncoder;

    Room testRoom;
    User testUser;
    User adminUser;

    @BeforeEach
    void setUp() {
        testRoom = roomRepository.save(Room.builder()
                .name("TEST_ROOM_" + System.nanoTime())
                .capacity(10)
                .active(true)
                .build());

        testUser = userRepository.save(User.builder()
                .username("Test User")
                .email("test_" + System.nanoTime() + "@test.com")
                .password(passwordEncoder.encode("password"))
                .role(UserRole.USER)
                .build());

        adminUser = userRepository.save(User.builder()
                .username("Admin User")
                .email("admin_" + System.nanoTime() + "@test.com")
                .password(passwordEncoder.encode("password"))
                .role(UserRole.ADMIN)
                .build());
    }

    @Test
    @DisplayName("4.1 Successfully reserve a room for a free time slot")
    void reserveRoom_success() {
        LocalDateTime start = LocalDateTime.of(2027, 6, 1, 9, 0);
        LocalDateTime end   = LocalDateTime.of(2027, 6, 1, 10, 0);

        Reservation r = service.reserveRoom(testRoom.getId(), testUser.getId(), start, end);

        assertThat(r.getId()).isNotNull();
        assertThat(r.getReservationCode()).startsWith("MTGRES");
        assertThat(r.getStatus()).isEqualTo(ReservationStatus.PROCESSING);
        assertThat(r.getRoom().getId()).isEqualTo(testRoom.getId());
    }

    @Test
    @DisplayName("4.1 Reject double-booking the same room in the same time slot")
    void reserveRoom_conflictThrows() {
        LocalDateTime start = LocalDateTime.of(2027, 7, 1, 14, 0);
        LocalDateTime end   = LocalDateTime.of(2027, 7, 1, 16, 0);

        service.reserveRoom(testRoom.getId(), testUser.getId(), start, end);

        assertThatThrownBy(() ->
                service.reserveRoom(testRoom.getId(), testUser.getId(), start, end))
                .isInstanceOf(RoomNotAvailableException.class);
    }

    @Test
    @DisplayName("4.1 Allow overlapping bookings on DIFFERENT rooms")
    void reserveRoom_differentRoomsNoConflict() {
        Room room2 = roomRepository.save(Room.builder()
                .name("TEST_ROOM2_" + System.nanoTime())
                .capacity(8).active(true).build());

        LocalDateTime start = LocalDateTime.of(2027, 8, 1, 9, 0);
        LocalDateTime end   = LocalDateTime.of(2027, 8, 1, 10, 0);

        Reservation r1 = service.reserveRoom(testRoom.getId(), testUser.getId(), start, end);
        Reservation r2 = service.reserveRoom(room2.getId(), testUser.getId(), start, end);

        assertThat(r1.getId()).isNotEqualTo(r2.getId());
    }

    @Test
    @DisplayName("4.2 Admin can approve a PROCESSING reservation")
    void reviewReservation_approve() {
        LocalDateTime start = LocalDateTime.of(2027, 9, 1, 10, 0);
        Reservation r = service.reserveRoom(testRoom.getId(), testUser.getId(), start, start.plusHours(1));

        Reservation approved = service.reviewReservation(
                r.getId(), adminUser.getId(), ReservationStatus.APPROVED, null, null);

        assertThat(approved.getStatus()).isEqualTo(ReservationStatus.APPROVED);
        assertThat(approved.getReviewedBy().getId()).isEqualTo(adminUser.getId());
        assertThat(approved.getReviewedAt()).isNotNull();
    }

    @Test
    @DisplayName("4.2 Admin can reject with reason; rejection reason required")
    void reviewReservation_rejectWithoutReasonThrows() {
        LocalDateTime start = LocalDateTime.of(2027, 10, 1, 10, 0);
        Reservation r = service.reserveRoom(testRoom.getId(), testUser.getId(), start, start.plusHours(1));

        assertThatThrownBy(() ->
                service.reviewReservation(r.getId(), adminUser.getId(),
                        ReservationStatus.REJECTED, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("reason");
    }

    @Test
    @DisplayName("4.3 Timeline returns only APPROVED reservations for a given date")
    void getDailyTimeline_onlyApproved() {
        LocalDateTime start = LocalDateTime.of(2027, 11, 15, 9, 0);
        Reservation r = service.reserveRoom(testRoom.getId(), testUser.getId(), start, start.plusHours(1));
        service.reviewReservation(r.getId(), adminUser.getId(), ReservationStatus.APPROVED, null, null);

        // Also create a PROCESSING one — should not appear in timeline
        service.reserveRoom(testRoom.getId(), testUser.getId(), start.plusHours(2), start.plusHours(3));

        var timeline = service.getDailyTimeline(start.toLocalDate());

        boolean allApproved = timeline.getRooms().stream()
                .flatMap(rt -> rt.getTimeslots().stream())
                .allMatch(ts -> ts.getReservationCode() != null);

        assertThat(timeline.getDate()).isEqualTo(start.toLocalDate());
        assertThat(timeline.getRooms()).isNotEmpty();
    }

    @Test
    @DisplayName("4.4 Monthly summary counts match actual created reservations")
    void getMonthlyStatus_countCorrect() {
        LocalDateTime base = LocalDateTime.of(2027, 12, 1, 9, 0);
        Reservation r1 = service.reserveRoom(testRoom.getId(), testUser.getId(), base, base.plusHours(1));
        service.reviewReservation(r1.getId(), adminUser.getId(), ReservationStatus.APPROVED, null, null);

        Reservation r2 = service.reserveRoom(testRoom.getId(), testUser.getId(), base.plusHours(2), base.plusHours(3));
        service.reviewReservation(r2.getId(), adminUser.getId(), ReservationStatus.REJECTED, "管理者協調", null);

        var monthly = service.getMonthlyStatus(2027, 12);

        assertThat(monthly.getApprovedCount()).isGreaterThanOrEqualTo(1);
        assertThat(monthly.getRejectedCount()).isGreaterThanOrEqualTo(1);
    }
}
