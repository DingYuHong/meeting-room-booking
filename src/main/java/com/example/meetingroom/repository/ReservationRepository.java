package com.example.meetingroom.repository;

import com.example.meetingroom.entity.Reservation;
import com.example.meetingroom.enums.ReservationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface ReservationRepository extends JpaRepository<Reservation, Long> {

    // 4.1 Conflict check: find overlapping non-rejected reservations for a room
    @Query("""
            SELECT r FROM Reservation r
            WHERE r.room.id = :roomId
              AND r.status <> com.example.meetingroom.enums.ReservationStatus.REJECTED
              AND r.startTime < :endTime
              AND r.endTime   > :startTime
            """)
    List<Reservation> findConflictingReservations(
            @Param("roomId") Long roomId,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime);

    // 4.2 Find by room with user info (JOIN query as required by spec)
    @Query("""
            SELECT r FROM Reservation r
            JOIN FETCH r.user
            JOIN FETCH r.room
            WHERE r.room.id = :roomId
            ORDER BY r.startTime
            """)
    List<Reservation> findByRoomIdWithUser(@Param("roomId") Long roomId);

    // 4.3 Timeline: approved reservations on a given day, sorted by time
    @Query("""
            SELECT r FROM Reservation r
            JOIN FETCH r.room
            JOIN FETCH r.user
            WHERE r.status = com.example.meetingroom.enums.ReservationStatus.APPROVED
              AND r.startTime >= :startOfDay
              AND r.startTime <  :endOfDay
            ORDER BY r.room.name, r.startTime
            """)
    List<Reservation> findApprovedByDate(
            @Param("startOfDay") LocalDateTime startOfDay,
            @Param("endOfDay") LocalDateTime endOfDay);

    // 4.4 Monthly status: all reservations within a month
    @Query("""
            SELECT r FROM Reservation r
            JOIN FETCH r.room
            JOIN FETCH r.user
            WHERE r.startTime >= :start
              AND r.startTime <  :end
            ORDER BY r.status, r.startTime
            """)
    List<Reservation> findByMonth(
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end);

    // Overview list with optional date range and status filter
    @Query("""
            SELECT r FROM Reservation r
            JOIN FETCH r.room
            JOIN FETCH r.user
            WHERE (:status IS NULL OR r.status = :status)
              AND (:from IS NULL OR r.startTime >= :from)
              AND (:to   IS NULL OR r.endTime   <= :to)
            ORDER BY r.startTime DESC
            """)
    List<Reservation> findAllWithFilters(
            @Param("status") ReservationStatus status,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to);
}
