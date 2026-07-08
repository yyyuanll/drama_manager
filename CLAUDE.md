# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

A store management platform for 剧本杀 (murder mystery / script-killing game) venues. Handles membership management, script catalog, DM (Dungeon Master) scheduling, shift management, and payroll.

## Tech Stack

- **Backend**: Spring Boot 3.2 + Java 17 + MyBatis-Plus 3.5 + MySQL 8.0 + Redis
- **Frontend**: Vue 3 + Vite + Element Plus
- **Deployment**: Docker Compose (MySQL 8.0, Redis 7, Nginx, multi-stage Dockerfiles)

## Project Structure

```
drama-manager/
├── dm-store-admin/          # Spring Boot backend
│   ├── pom.xml
│   ├── Dockerfile
│   ├── docker-compose.dev.yml
│   └── src/main/java/com/dmstore/
│       ├── DmStoreApplication.java
│       ├── config/           # Security, JWT, MyBatis-Plus, Redis, WebMvc
│       ├── controller/       # REST controllers (member, script, schedule, payroll, admin, auth)
│       ├── service/          # Service interfaces + impl/
│       ├── mapper/           # MyBatis-Plus mappers + resources/mapper/*.xml for complex SQL
│       ├── entity/           # DB entities with Lombok
│       ├── dto/request/ + dto/response/  # Request/Response DTOs
│       ├── enums/            # Status/type enumerations
│       ├── exception/        # BusinessException, GlobalExceptionHandler, ErrorCode
│       └── util/             # JWT, Money, Date, Snowflake ID, Security utils
├── dm-store-web/             # Vue 3 frontend
│   ├── package.json
│   ├── vite.config.ts
│   ├── Dockerfile
│   ├── nginx.conf
│   └── src/
│       ├── api/              # Axios API wrappers per module
│       ├── views/            # Page components (login, dashboard, member, script, schedule, payroll, admin)
│       ├── components/       # Shared components
│       ├── router/           # Vue Router
│       ├── stores/           # Pinia stores (auth, app)
│       └── utils/            # request.js (Axios instance), auth.js (token), money.js (cents<->yuan)
├── 剧本杀管理平台_产品需求文档_v3.0.pages    # PRD v3.0
└── 剧本杀管理平台_技术文档.docx            # Technical design doc (DB schema, API design, Docker)
```

## Commands

### Backend (dm-store-admin/)

```bash
# Start infrastructure (MySQL + Redis + optional Adminer on :8081)
docker-compose -f docker-compose.dev.yml up -d

# Dev mode with hot reload
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev

# Build (skip tests)
./mvnw clean package -DskipTests

# Run built jar
java -jar target/dm-store-admin-1.0.0.jar --spring.profiles.active=dev
```

### Frontend (dm-store-web/)

```bash
npm install
npm run dev        # Dev server at http://localhost:5173
npm run build      # Production build to dist/
```

### Restart Services (dev)

```bash
# Restart backend (kill existing + start new)
lsof -ti:8080 | xargs kill -9; cd dm-store-admin && ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev

# Restart frontend (kill existing + start new)
lsof -ti:5173 | xargs kill -9; cd dm-store-web && npm run dev
```

### Docker (full stack)

```bash
docker-compose up -d --build       # Full stack: MySQL + Redis + API + Nginx
docker-compose logs -f dm-store-api
docker-compose exec mysql mysqldump -u root -p dm_store > backup_$(date +%Y%m%d).sql
```

## Architecture Conventions

### Money Handling
All monetary values are stored as `INT` in **cents (分)**. The `MoneyUtil` util and `MoneyDisplay.vue` component handle conversion to/from yuan. All balance, pay, and price fields throughout the codebase use this convention.

### Soft Delete
All database tables use a `deleted` TINYINT column (0 = not deleted, 1 = deleted). MyBatis-Plus is configured for logical delete. Queries automatically filter `deleted=0`.

### ID Generation
Snowflake algorithm via `SnowflakeIdUtil` — used for all entity primary keys.

### Authentication
Spring Security + JWT (via `com.auth0:java-jwt`). Token passed in `Authorization: Bearer <token>` header. JWT secret and expiration are configured in application.yml under `jwt.*`.

### API Response Format
Unified `ApiResult<T>` wrapper: `{ "code": 200, "message": "success", "data": {}, "timestamp": ... }`. Error codes are defined in `ErrorCode.java`.

### Frontend API Layer
Each backend domain module has a corresponding JS API file in `src/api/`. The shared Axios instance in `utils/request.js` handles JWT token injection and response unwrapping.

## Key Business Modules

| Module | Backend Controller | Key Entities | Description |
|--------|-------------------|--------------|-------------|
| Auth | `AuthController` | `SysUser` | Login/auth, JWT token issuance |
| Member | `MemberController` | `Member`, `TransactionRecord`, `SeatActivity`, `SeatGrantRecord`, `SeatLockRecord` | Member CRUD, recharge, level config, seat (free session) grants |
| Script | `ScriptController` | `Script`, `NightShiftConfig`, `NightShiftOverride` | Script catalog with difficulty/duration/player count, night-shift surcharge rules |
| Schedule | `ScheduleController` | `Schedule`, `Shift`, `DmStaff`, `DmSkill`, `LeaveRecord` | Daily session scheduling, DM skill matrix, leave management, shift tracking |
| Payroll | `PayrollController` | `Payslip`, `PayslipDetail`, `PayslipAdjustment` | Monthly payroll: base pay + lead/support/cameo fees + night-shift bonuses + seniority |
| Admin | `AdminController` | `Store`, `Expense` | Store settings, expense tracking, business analytics |

## Design Documents

The `剧本杀管理平台_技术文档.docx` contains the complete database DDL, API design specs, Docker configuration, and deployment guide. The PRD (`.pages` file) contains detailed product requirements. Both serve as the source of truth before any code is written.
