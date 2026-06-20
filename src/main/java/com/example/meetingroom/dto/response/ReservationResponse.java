package com.example.meetingroom.dto.response;

import com.example.meetingroom.entity.Reservation;
import com.example.meetingroom.enums.ReservationStatus;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ReservationResponse {

    private Long id;
    private String reservationCode;
    private Long roomId;
    private String roomName;
    private Integer roomCapacity;
    private Long userId;
    private String bookerName;
    private String bookerEmployeeId;
    private String bookerPhone;
    private String bookerDepartment;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private Integer attendeeCount;
    private String meetingPurpose;
    private String clientCompany;
    private ReservationStatus status;
    private String rejectionReason;
    private String rejectionNotes;
    private String reviewedByName;
    private LocalDateTime reviewedAt;
    private LocalDateTime createdAt;

    public static ReservationResponse from(Reservation r) {
        ReservationResponse dto = new ReservationResponse();
        dto.setId(r.getId());
        dto.setReservationCode(r.getReservationCode());
        dto.setRoomId(r.getRoom().getId());
        dto.setRoomName(r.getRoom().getName());
        dto.setRoomCapacity(r.getRoom().getCapacity());
        dto.setUserId(r.getUser().getId());
        dto.setBookerName(r.getUser().getUsername());
        dto.setBookerEmployeeId(r.getUser().getEmployeeId());
        dto.setBookerPhone(r.getUser().getPhone());
        dto.setBookerDepartment(r.getUser().getDepartment());
        dto.setStartTime(r.getStartTime());
        dto.setEndTime(r.getEndTime());
        dto.setAttendeeCount(r.getAttendeeCount());
        dto.setMeetingPurpose(r.getMeetingPurpose());
        dto.setClientCompany(r.getClientCompany());
        dto.setStatus(r.getStatus());
        dto.setRejectionReason(r.getRejectionReason());
        dto.setRejectionNotes(r.getRejectionNotes());
        if (r.getReviewedBy() != null) {
            dto.setReviewedByName(r.getReviewedBy().getUsername());
        }
        dto.setReviewedAt(r.getReviewedAt());
        dto.setCreatedAt(r.getCreatedAt());
        return dto;
    }
}
