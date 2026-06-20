package com.example.meetingroom.dto.request;

import jakarta.validation.constraints.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ReservationRequest {

    @NotNull(message = "Room ID is required")
    private Long roomId;

    @NotNull(message = "Start time is required")
    private LocalDateTime startTime;

    @NotNull(message = "End time is required")
    private LocalDateTime endTime;

    @Min(value = 1, message = "Attendee count must be at least 1")
    private Integer attendeeCount;

    @Size(max = 500, message = "Meeting purpose must be 500 characters or less")
    private String meetingPurpose;

    @Size(max = 200, message = "Client company must be 200 characters or less")
    private String clientCompany;
}
