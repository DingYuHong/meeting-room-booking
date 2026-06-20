package com.example.meetingroom.controller;

import com.example.meetingroom.BaseIntegrationTest;
import com.example.meetingroom.dto.request.LoginRequest;
import com.example.meetingroom.entity.Room;
import com.example.meetingroom.entity.User;
import com.example.meetingroom.enums.UserRole;
import com.example.meetingroom.repository.RoomRepository;
import com.example.meetingroom.repository.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.*;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ReservationControllerTest extends BaseIntegrationTest {

    @Autowired TestRestTemplate restTemplate;
    @Autowired UserRepository userRepository;
    @Autowired RoomRepository roomRepository;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired ObjectMapper objectMapper;

    String userToken;
    Long roomId;

    @BeforeEach
    void setUp() throws Exception {
        long nano = System.nanoTime();

        User user = userRepository.save(User.builder()
                .username("API Test User")
                .email("apitest_" + nano + "@test.com")
                .password(passwordEncoder.encode("password123"))
                .role(UserRole.USER)
                .build());

        Room room = roomRepository.save(Room.builder()
                .name("API_TEST_" + nano)
                .capacity(10)
                .active(true)
                .build());

        roomId = room.getId();

        LoginRequest loginReq = new LoginRequest();
        loginReq.setEmail(user.getEmail());
        loginReq.setPassword("password123");

        ResponseEntity<Map> loginResp = restTemplate.postForEntity("/api/auth/login", loginReq, Map.class);
        userToken = (String) loginResp.getBody().get("token");
    }

    private HttpHeaders authHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(userToken);
        headers.setContentType(MediaType.APPLICATION_JSON);
        return headers;
    }

    @Test
    @DisplayName("POST /api/reservations - creates reservation and returns 201")
    void createReservation_returns201() {
        Map<String, Object> body = Map.of(
                "roomId", roomId,
                "startTime", "2028-03-01T09:00:00",
                "endTime",   "2028-03-01T10:00:00",
                "attendeeCount", 3,
                "meetingPurpose", "客戶訪談"
        );

        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(body, authHeaders());
        ResponseEntity<Map> resp = restTemplate.postForEntity("/api/reservations", entity, Map.class);

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(resp.getBody()).containsKey("reservationCode");
        assertThat((String) resp.getBody().get("status")).isEqualTo("PROCESSING");
    }

    @Test
    @DisplayName("POST /api/reservations - returns 409 on double-booking")
    void createReservation_conflictReturns409() {
        Map<String, Object> body = Map.of(
                "roomId", roomId,
                "startTime", "2028-04-01T14:00:00",
                "endTime",   "2028-04-01T16:00:00"
        );

        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(body, authHeaders());
        restTemplate.postForEntity("/api/reservations", entity, Map.class);
        ResponseEntity<Map> resp2 = restTemplate.postForEntity("/api/reservations", entity, Map.class);

        assertThat(resp2.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    @DisplayName("GET /api/reservations/timeline - returns timeline for date")
    void getTimeline_returnsOk() {
        HttpEntity<Void> entity = new HttpEntity<>(authHeaders());
        ResponseEntity<Map> resp = restTemplate.exchange(
                "/api/reservations/timeline?date=2028-01-15",
                HttpMethod.GET, entity, Map.class);

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(resp.getBody()).containsKey("date");
        assertThat(resp.getBody()).containsKey("rooms");
    }

    @Test
    @DisplayName("GET /api/reservations/monthly - returns monthly summary")
    void getMonthly_returnsOk() {
        HttpEntity<Void> entity = new HttpEntity<>(authHeaders());
        ResponseEntity<Map> resp = restTemplate.exchange(
                "/api/reservations/monthly?year=2028&month=1",
                HttpMethod.GET, entity, Map.class);

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(resp.getBody()).containsKeys("year", "month", "totalCount");
    }

    @Test
    @DisplayName("GET /api/reservations/timeline - 401 without token")
    void getTimeline_unauthorizedWithoutToken() {
        ResponseEntity<Map> resp = restTemplate.getForEntity(
                "/api/reservations/timeline?date=2028-01-15", Map.class);
        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }
}
