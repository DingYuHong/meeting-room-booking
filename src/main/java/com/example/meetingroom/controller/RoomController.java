package com.example.meetingroom.controller;

import com.example.meetingroom.dto.response.ReservationResponse;
import com.example.meetingroom.entity.Room;
import com.example.meetingroom.repository.RoomRepository;
import com.example.meetingroom.service.MeetingRoomService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/rooms")
@RequiredArgsConstructor
@Tag(name = "Rooms", description = "Meeting room information")
public class RoomController {

    private final RoomRepository roomRepository;
    private final MeetingRoomService meetingRoomService;

    @GetMapping
    @Operation(summary = "List all active rooms")
    public ResponseEntity<List<Room>> listRooms() {
        return ResponseEntity.ok(roomRepository.findByActiveTrue());
    }

    @GetMapping("/{id}/reservations")
    @Operation(summary = "Get all reservations for a room with user info (JOIN query)")
    public ResponseEntity<List<ReservationResponse>> getRoomReservations(@PathVariable Long id) {
        List<ReservationResponse> result = meetingRoomService.getReservationsByRoomId(id).stream()
                .map(ReservationResponse::from)
                .toList();
        return ResponseEntity.ok(result);
    }
}
