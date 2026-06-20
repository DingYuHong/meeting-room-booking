# 會議室預約系統後端 (Meeting Room Booking System)

## 系統架構說明

```
┌─────────────────────────────────────────────────────┐
│                   Client / Frontend                  │
└───────────────────────┬─────────────────────────────┘
                        │ HTTP / REST
┌───────────────────────▼─────────────────────────────┐
│             Spring Boot Application (port 8080)      │
│  ┌──────────┐  ┌──────────────┐  ┌───────────────┐  │
│  │ Security │  │  Controllers │  │ Swagger UI    │  │
│  │ JWT Auth │  │  REST APIs   │  │ /swagger-ui   │  │
│  └────┬─────┘  └──────┬───────┘  └───────────────┘  │
│       │               │                              │
│  ┌────▼───────────────▼──────────┐                  │
│  │        Service Layer          │                  │
│  │   MeetingRoomService          │                  │
│  │   (Business Logic + Locking)  │                  │
│  └────────────────┬──────────────┘                  │
│                   │ JPA / Hibernate                 │
│  ┌────────────────▼──────────────┐                  │
│  │      Repository Layer         │                  │
│  │  (JPQL + Pessimistic Lock)    │                  │
│  └────────────────┬──────────────┘                  │
└───────────────────┼─────────────────────────────────┘
                    │
┌───────────────────▼─────────────────────────────────┐
│              PostgreSQL (port 5432)                  │
│  rooms │ users │ reservations                        │
│  (Flyway 管理 DB Schema 版本)                        │
└─────────────────────────────────────────────────────┘
```

## 快速啟動 (Docker Compose)

```bash
docker compose up --build
```

啟動後可訪問:
- **API**: http://localhost:8080
- **Swagger UI**: http://localhost:8080/swagger-ui.html
- **OpenAPI JSON**: http://localhost:8080/api-docs

預設帳號:
| Email | Password | Role |
|-------|----------|------|
| admin@company.com | admin123 | ADMIN |
| huang@company.com | password123 | USER |

## DB Schema 設計

```
rooms
  id, name (unique), capacity, location, active, created_at

users
  id, username, email (unique), password (bcrypt),
  employee_id (unique), phone, department, role (USER/ADMIN)

reservations
  id, reservation_code (MTGRES0001), room_id (FK), user_id (FK),
  start_time, end_time, attendee_count, meeting_purpose, client_company,
  status (PROCESSING/APPROVED/REJECTED),
  rejection_reason, rejection_notes,
  reviewed_by (FK→users), reviewed_at,
  created_at, updated_at
```

Constraints:
- `CHECK (end_time > start_time)` 確保時間合法
- 索引: `(room_id, start_time, end_time)` 加速衝突查詢

## 核心設計決策

### 1. 預約衝突防止 (4.1) — 悲觀鎖 (Pessimistic Locking)

**問題**: 多個請求同時預約同一會議室的同一時段，兩個 transaction 都看到「無衝突」然後都成功建立，造成 double-booking。

**解法**: 在同一個 `@Transactional` 內，先用 `SELECT ... FOR UPDATE` 鎖定 Room 那一行，再做衝突檢查，最後插入 Reservation。其他 thread 的同一請求會在鎖定步驟等待，確保串行執行。

```java
// RoomRepository
@Lock(LockModeType.PESSIMISTIC_WRITE)
@Query("SELECT r FROM Room r WHERE r.id = :id")
Optional<Room> findByIdWithLock(@Param("id") Long id);

// MeetingRoomService
@Transactional
public Reservation reserveRoom(...) {
    Room room = roomRepository.findByIdWithLock(roomId); // 取得 row-level lock
    List<Reservation> conflicts = reservationRepository.findConflictingReservations(...);
    if (!conflicts.isEmpty()) throw new RoomNotAvailableException(...);
    return reservationRepository.save(...);
}
```

衝突查詢邏輯 (排除 REJECTED):
```
start < 請求結束時間 AND end > 請求開始時間 AND status != REJECTED
```

### 2. 審核流程 (4.2)

```
使用者 → POST /api/reservations         → status: PROCESSING
管理員 → PUT /api/reservations/{id}/review → status: APPROVED 或 REJECTED
```

- 只有 `ADMIN` role 可以呼叫 review endpoint (Spring Security `hasRole("ADMIN")`)
- 拒絕時 `rejection_reason` 必填
- 只有 `PROCESSING` 的預約可以被審核

### 3. Timeline API (4.3)

`GET /api/reservations/timeline?date=2026-01-04`

回傳該日所有 **APPROVED** 的預約，按會議室分組、按時間排序，對應畫面 (C) 的時段甘特圖格式。

### 4. 月度狀態查詢 (4.4)

`GET /api/reservations/monthly?year=2026&month=1`

回傳該月份所有預約，按 status 分組 (processing / approved / rejected)，含各組數量統計。

### 5. JWT 認證流程

```
POST /api/auth/login → 取得 Bearer Token
Authorization: Bearer <token> → 後續所有 API 請求
```

Token 有效期預設 24 小時。

### 6. Flyway DB 版本控制

| Migration | 內容 |
|-----------|------|
| V1__init_schema.sql | 建立 rooms / users / reservations 表格與索引 |
| V2__seed_rooms.sql | 插入 16 間測試會議室 |

啟動時 Flyway 自動執行，確保 DB schema 與程式碼同步。

## API 端點一覽

| Method | Endpoint | 說明 | Auth |
|--------|----------|------|------|
| POST | /api/auth/login | 登入取得 JWT | 公開 |
| GET | /api/rooms | 列出所有會議室 | 公開 |
| GET | /api/rooms/{id}/reservations | 查詢會議室預約 (JOIN) | JWT |
| POST | /api/reservations | 建立預約 (含衝突檢查) | JWT |
| GET | /api/reservations | 列出預約 (可過濾) | JWT |
| GET | /api/reservations/{id} | 查詢單筆預約 | JWT |
| PUT | /api/reservations/{id}/review | 審核預約 | ADMIN |
| GET | /api/reservations/timeline | 當日時程總覽 | JWT |
| GET | /api/reservations/monthly | 月度狀態統計 | JWT |

## 技術棧

- **Spring Boot 3.2** + Java 17
- **Spring Security** + JWT (JJWT 0.12)
- **Spring Data JPA** + Hibernate + PostgreSQL
- **Flyway** (DB migration)
- **SpringDoc OpenAPI** (Swagger UI)
- **Testcontainers** (整合測試用真實 PostgreSQL)
- **Docker Compose** (一鍵啟動)
- **Lombok** (減少樣板程式碼)
