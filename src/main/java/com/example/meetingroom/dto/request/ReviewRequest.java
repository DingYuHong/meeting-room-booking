package com.example.meetingroom.dto.request;

import com.example.meetingroom.enums.ReservationStatus;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ReviewRequest {

    @NotNull(message = "Status is required")
    private ReservationStatus status;

    private String rejectionReason;

    private String rejectionNotes;
}
