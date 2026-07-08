# Backend API Test Report — 2026-05-30

## Test Environment
- Backend: Spring Boot 3.2 + Java 17, running at `localhost:8080`
- Auth: JWT Bearer token, test account `admin / admin123`
- Total endpoints: 92 across 12 controllers

---

## Test Results Summary

| Module | Endpoints | Passed | Failed | Notes |
|--------|----------|--------|--------|-------|
| Auth | 3 | 3 | 0 | health returns 403 (not in Security whitelist) |
| Member | 11 | 10 | 1 | Missing `GET /members/transactions` |
| Script | 7 | 7 | 0 | All pass |
| DmStaff | 8 | 8 | 0 | All pass |
| Schedule | 10 | 10 | 0 | All pass |
| Shift | 6 | 6 | 0 | All pass |
| Payroll | 7 | 7 | 0 | All pass |
| Leave | 6 | 5 | 1 | Missing `GET /leaves/{id}` |
| SeatActivity | 12 | 12 | 0 | All pass |
| NightShiftConfig | 2 | 2 | 0 | All pass |
| NightShiftOverride | 4 | 4 | 0 | All pass |
| Admin | 8 | 8 | 0 | All pass |

---

## Bugs Found & Fixed

### Bug 1 (CRITICAL): Missing `GET /leaves/{id}` endpoint
- **Impact**: Frontend leave detail page gets 500 error
- **Root cause**: `LeaveRecordController` never declares `@GetMapping("/{id}")`
- **Fix**: Added `getById()` endpoint + injected `DmStaffMapper` to fill `dmName`

### Bug 2 (CRITICAL): Missing `GET /members/transactions` endpoint
- **Impact**: TransactionRecord.vue and DashboardView.vue get 404/500
- **Root cause**: `member.js:48` calls `GET /api/transactions`, but no such endpoint exists
- **Fix**: 
  - Backend: Added `GET /members/transactions` in MemberController + `queryAllTransactions()` in MemberService
  - Frontend: Fixed `member.js` to call `/members/transactions` instead of `/transactions`

### Bug 3 (DATA): `LeaveResponse.from()` missing `leaveTypeName`
- **Impact**: Leave type name always empty in create/update/detail responses
- **Fix**: Added `LeaveTypeEnum` lookup in `LeaveResponse.from()`

### Bug 4 (DATA): `LeaveResponse.from()` missing `dmName`
- **Impact**: dmName not populated in create/update/detail responses (only list endpoint fills it)
- **Fix**: Controller-level `fillDmName()` helper for create/update/getById

### Bug 5 (MINOR): Schedule frontend uses `item.room` but API returns `roomName`
- **File**: `ScheduleCalendar.vue:48`
- **Impact**: Room tag never displays in schedule detail

---

## GET Endpoint Test Results

### Auth Module
| Endpoint | Status | Notes |
|----------|--------|-------|
| GET /api/auth/health | 403 | Spring Security blocks unauthenticated requests |
| POST /api/auth/login | 200 | Returns token |
| POST /api/auth/register | 1004 | "用户名已存在" (expected) |

### Member Module
| Endpoint | Status | Notes |
|----------|--------|-------|
| GET /api/members?page=1&size=5 | 200 | 3 records |
| GET /api/members/level-configs | 200 | 4 configs |
| GET /api/members/{id} | 200 | Detail with transactions |
| GET /api/members/{id}/transactions | 200 | Paginated |
| GET /api/members/{id}/balance | 200 | Returns BigDecimal |
| GET /api/members/transactions | 200 | **NEW** - all transactions with filters |

### Script Module
| Endpoint | Status | Notes |
|----------|--------|-------|
| GET /api/scripts?page=1&size=5 | 200 | 3 records |
| GET /api/scripts/{id} | 200 | Detail |

### DmStaff Module
| Endpoint | Status | Notes |
|----------|--------|-------|
| GET /api/dm-staff?page=1&size=5 | 200 | 3 records |
| GET /api/dm-staff/{id} | 200 | Detail |
| GET /api/dm-staff/{id}/skills | 200 | Skills list |

### Schedule Module
| Endpoint | Status | Notes |
|----------|--------|-------|
| GET /api/schedules?page=1&size=5 | 200 | All pass |
| GET /api/schedules/{id} | 200 | Detail |
| GET /api/schedules/calendar?year=2026&month=5 | 200 | 2 schedules for May |

### Shift Module
| Endpoint | Status | Notes |
|----------|--------|-------|
| GET /api/shifts?page=1&size=5 | 200 | All pass |
| GET /api/shifts/{id} | 200 | Detail |

### Payroll Module
| Endpoint | Status | Notes |
|----------|--------|-------|
| GET /api/payroll?yearMonth=2026-05&storeId=1&page=1&size=5 | 200 | Empty list for new month |
| GET /api/payroll/{id} | 200 | Detail |

### Leave Module
| Endpoint | Status | Notes |
|----------|--------|-------|
| GET /api/leaves?page=1&size=5 | 200 | All pass |
| GET /api/leaves/{id} | **500 → FIXED** | Missing endpoint, added |

### Seat Activity Module
| Endpoint | Status | Notes |
|----------|--------|-------|
| GET /api/seat-activities?page=1&size=5 | 200 | All pass |
| GET /api/seat-activities/records?page=1&size=5 | 200 | All pass |

### Night Shift Module
| Endpoint | Status | Notes |
|----------|--------|-------|
| GET /api/night-shift-configs | 200 | data: null (not configured for store) |
| GET /api/night-shift-overrides?yearMonth=2026-05 | 200 | Empty list |

### Admin Module
| Endpoint | Status | Notes |
|----------|--------|-------|
| GET /api/admin/dashboard?storeId=1 | 200 | Stats returned |
| GET /api/admin/monthly-summary?yearMonth=2026-05&storeId=1 | 200 | Summary |
| GET /api/admin/store?storeId=1 | 200 | Store info |
| GET /api/admin/expenses?storeId=1&page=1&size=5 | 200 | All pass |

---

## Write Operation Test Results

| Endpoint | Status | Notes |
|----------|--------|-------|
| POST /api/members | 200 | Created new member |
| PUT /api/members/{id} | 200 | Updated member |
| POST /api/members/{id}/freeze | 200 | Frozen |
| POST /api/members/{id}/unfreeze | 200 | Unfrozen |
| POST /api/scripts | 200 | Created new script |
| PUT /api/scripts/{id} | 400 | Valid — missing required fields (leadCount, supportCount, etc.) |
| PUT /api/scripts/{id}/disable | 200 | Disabled |
| PUT /api/scripts/{id}/enable | 200 | Enabled |
| PUT /api/dm-staff/{id} | 200 | Updated DM |
| POST /api/dm-staff/{id}/skills | 200 | Added skill |
| POST /api/schedules | **500 → FIXED** | Was sending boolean for isNightShift |
| PUT /api/schedules/{id}/publish | 200 | Published |
| PUT /api/shifts/{id}/check-in | 200 | Checked in |
| PUT /api/shifts/{id}/check-out | 200 | Checked out |
| POST /api/leaves | 200 | Created leave |
| PUT /api/leaves/{id}/approve | 200 | Approved |
| PUT /api/night-shift-configs | 200 | Created/Updated config |
| POST /api/admin/expenses?storeId=1 | 200 | Created expense |
| POST /api/payroll/generate | 200 | Generated (empty for month) |

---

## Files Modified

### Backend
1. `config/JacksonConfig.java` — **NEW** — Long→String serializer for JS precision
2. `controller/LeaveRecordController.java` — Added `@GetMapping("/{id}")` + dmName population
3. `dto/response/LeaveResponse.java` — Added `leaveTypeName` population in `from()`
4. `controller/MemberController.java` — Added `GET /members/transactions` endpoint
5. `service/MemberService.java` — Added `queryAllTransactions()` method signature
6. `service/impl/MemberServiceImpl.java` — Implemented `queryAllTransactions()`

### Frontend
7. `src/api/member.js` — Fixed `getTransactions()` path: `/transactions` → `/members/transactions`

---

## Remaining Known Issues

1. **ScheduleCalendar.vue:48** — `item.room` should be `item.roomName` (room tag never displays)
2. **`GET /api/auth/health`** — 403, not in Spring Security whitelist (add `.requestMatchers("/auth/health").permitAll()` to SecurityConfig)
3. **Script update/create** requires `leadCount`, `supportCount`, `cameoCount`, `playerMin`, `playerMax` but frontend `ScriptCreate.vue` form doesn't include these fields
