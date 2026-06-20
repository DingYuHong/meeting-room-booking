package com.example.meetingroom.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MonthlyStatusResponse {

    private int year;
    private int month;
    private long totalCount;
    private long processingCount;
    private long approvedCount;
    private long rejectedCount;
    private List<ReservationResponse> processing;
    private List<ReservationResponse> approved;
    private List<ReservationResponse> rejected;
}
