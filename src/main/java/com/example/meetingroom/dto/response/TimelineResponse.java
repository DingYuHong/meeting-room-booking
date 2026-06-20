package com.example.meetingroom.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TimelineResponse {

    private LocalDate date;
    private List<RoomTimeline> rooms;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RoomTimeline {
        private Long roomId;
        private String roomName;
        private Integer capacity;
        private List<TimeSlot> timeslots;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TimeSlot {
        private String reservationCode;
        private LocalTime startTime;
        private LocalTime endTime;
        private String bookerName;
        private String bookerDepartment;
        private String meetingPurpose;
        private String clientCompany;
        private Integer attendeeCount;
    }
}
