package com.example.meetingroom;

import com.example.meetingroom.entity.Reservation;
import com.example.meetingroom.entity.Room;
import com.example.meetingroom.entity.User;
import com.example.meetingroom.enums.ReservationStatus;
import com.example.meetingroom.enums.UserRole;
import com.example.meetingroom.repository.ReservationRepository;
import com.example.meetingroom.repository.RoomRepository;
import com.example.meetingroom.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final UserRepository userRepository;
    private final RoomRepository roomRepository;
    private final ReservationRepository reservationRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public void run(String... args) {
        if (userRepository.count() > 0) {
            log.info("Data already initialized, skipping.");
            return;
        }
        seedUsers();
        seedReservations();
        log.info("Seed data initialized.");
    }

    private void seedUsers() {
        String adminPw = passwordEncoder.encode("admin123");
        String userPw  = passwordEncoder.encode("password123");

        User admin = userRepository.save(User.builder()
                .username("管理員").email("admin@company.com").password(adminPw)
                .employeeId("00000001").phone("#000").department("資訊室").role(UserRole.ADMIN).build());

        userRepository.saveAll(List.of(
                User.builder().username("黃維典").email("huang@company.com").password(userPw)
                        .employeeId("10010001").phone("#123").department("資訊室").role(UserRole.USER).build(),
                User.builder().username("梁思青").email("liang@company.com").password(userPw)
                        .employeeId("10010002").phone("#123").department("績務部").role(UserRole.USER).build(),
                User.builder().username("張艷照").email("zhang@company.com").password(userPw)
                        .employeeId("10010003").phone("#123").department("績務部").role(UserRole.USER).build(),
                User.builder().username("陳優凱").email("chen@company.com").password(userPw)
                        .employeeId("10010004").phone("#123").department("人資部").role(UserRole.USER).build(),
                User.builder().username("許析元").email("xu@company.com").password(userPw)
                        .employeeId("10010005").phone("#123").department("績務部").role(UserRole.USER).build()
        ));
    }

    private void seedReservations() {
        Room room0304 = roomRepository.findByName("會議室0304").orElseThrow();
        Room room0310 = roomRepository.findByName("會議室0310").orElseThrow();

        User user1 = userRepository.findByEmployeeId("10010001").orElseThrow();
        User user2 = userRepository.findByEmployeeId("10010002").orElseThrow();
        User user3 = userRepository.findByEmployeeId("10010003").orElseThrow();
        User user4 = userRepository.findByEmployeeId("10010004").orElseThrow();
        User user5 = userRepository.findByEmployeeId("10010005").orElseThrow();

        LocalDateTime base = LocalDateTime.of(2026, 1, 19, 10, 0);

        List<Reservation> reservations = List.of(
                buildReservation(room0310, user5, base,            base.plusHours(1),  "客戶訪談", ReservationStatus.APPROVED),
                buildReservation(room0310, user4, base.plusHours(1), base.plusHours(3), "部門例會", ReservationStatus.APPROVED),
                buildReservation(room0310, user2, base.plusHours(3), base.plusHours(5), "客戶訪談", ReservationStatus.PROCESSING),
                buildReservation(room0310, user3, base.plusHours(5), base.plusHours(7), "客戶訪談", ReservationStatus.REJECTED),
                buildReservation(room0304, user1, base.plusDays(1), base.plusDays(1).plusHours(1),  "客戶訪談", ReservationStatus.APPROVED),
                buildReservation(room0304, user2, base.plusDays(1).plusHours(1), base.plusDays(1).plusHours(3), "客戶訪談", ReservationStatus.APPROVED),
                buildReservation(room0304, user3, base.plusDays(1).plusHours(3), base.plusDays(1).plusHours(5), "部門例會", ReservationStatus.PROCESSING),
                buildReservation(room0304, user1, base.plusDays(1).plusHours(5), base.plusDays(1).plusHours(7), "客戶訪談", ReservationStatus.APPROVED)
        );

        for (int i = 0; i < reservations.size(); i++) {
            Reservation r = reservationRepository.save(reservations.get(i));
            r.setReservationCode(String.format("MTGRES%04d", r.getId()));
            reservationRepository.save(r);
        }
    }

    private Reservation buildReservation(Room room, User user, LocalDateTime start, LocalDateTime end,
                                          String purpose, ReservationStatus status) {
        return Reservation.builder()
                .room(room).user(user)
                .startTime(start).endTime(end)
                .meetingPurpose(purpose)
                .clientCompany("意恣企業有限公司")
                .attendeeCount(5)
                .status(status)
                .build();
    }
}
