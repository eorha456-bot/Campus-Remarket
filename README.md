# 캠퍼스 리마켓 (Campus ReMarket)

> **같은 캠퍼스 학생들의 겹치는 공강 시간을 활용한 신뢰 기반 직거래 · 캠퍼스 생활 통합 플랫폼**

![Java](https://img.shields.io/badge/Java-25-007396?style=flat-square&logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.0.2-6DB33F?style=flat-square&logo=springboot&logoColor=white)
![MyBatis](https://img.shields.io/badge/MyBatis-4.0.1-DC382C?style=flat-square)
![React](https://img.shields.io/badge/React-19.3-61DAFB?style=flat-square&logo=react&logoColor=black)
![Vite](https://img.shields.io/badge/Vite-8.3-646CFF?style=flat-square&logo=vite&logoColor=white)
![MySQL / TiDB](https://img.shields.io/badge/MySQL%208.4%20%7C%20TiDB-4479A1?style=flat-square&logo=mysql&logoColor=white)
![Tests](https://img.shields.io/badge/Tests-151%20Passed%20%2B%205%20E2E-24654f?style=flat-square)
[![Live Demo](https://img.shields.io/badge/Live%20Demo-Render%20%2B%20TiDB-1a5646?style=flat-square&logo=render&logoColor=white)](https://campus-remarket-t6vk.onrender.com)

학생 중고거래(**공강 시간 매칭 & 원클릭 직거래 예약**, 24시간 타임 할인, 매너온도), 학교 일정·커뮤니티, 주변 가게(AI 리뷰 요약), 사장·매니저 센터, 관리자 센터를 **단일 Spring Boot + React 19 통합 앱**으로 제공합니다.

> **실서비스 접속 (Render + TiDB)**: [https://campus-remarket-t6vk.onrender.com](https://campus-remarket-t6vk.onrender.com) *(무료 티어 슬립 특성상 최초 접속 시 30~60초 소요될 수 있습니다)*  
> **전체 DB ERD**: [docs/db-erd.png](docs/db-erd.png) · **배포 가이드**: [Render + TiDB 배포](docs/Render-TiDB-배포.md) · **시연 계정 안내**: [실행과 시연](docs/실행과-시연.md)

---

## 목차

1. [핵심 기능](#핵심-기능)
2. [기술 스택](#기술-스택)
3. [시스템 아키텍처](#시스템-아키텍처)
4. [데이터베이스 ERD](#데이터베이스-erd)
5. [주요 화면 및 REST API](#주요-화면-및-rest-api)
6. [빠른 시작 (로컬 시연 · Docker · MySQL)](#빠른-시작)
7. [클라우드 배포 (Render + TiDB / Railway)](#클라우드-배포-render--tidb--railway)
8. [자동화 테스트 및 검증](#자동화-테스트-및-검증)
9. [발표 피드백 반영 및 차후 고도화 설계](#발표-피드백-반영-및-차후-고도화-설계)
10. [프로젝트 구조 및 문서](#프로젝트-구조-및-문서)

---

## 핵심 기능

| 영역 | 주요 기능 | 구현 포인트 |
| --- | --- | --- |
| **공강 시간 매칭 & 원클릭 예약** | 개인 공강 시간표(`월~금`, `09~17시`) 설정, **`공강 겹치는 상품만`** 필터·배지, 상품 상세 겹치는 공강 클릭 시 약속 시간 자동 입력, 판매글별 **원클릭 공강 예약 ON/OFF** 체크박스(기본 ON) | `(day_of_week, hour_slot)` 복합 인덱스 단일 조인으로 N+1 제거, 연속 슬롯 병합(`화 13:00~15:00`), `SchemaIntegrityMigration` 멱등 운영 DB 컬럼 보강 |
| **상품 사진 업로드 & 영구 정리** | 모바일 카메라 촬영 및 앨범 선택 업로드(장당 **10MB 미만**, `jpg/png/webp/gif`), 최대 3장 미리보기·대표 사진 지정 | `TransactionSynchronization.afterCommit()`으로 DB 커밋 확정 후에만 참조 0건 파일 삭제 + `ProductPhotoCleanupJob` 24시간 주기 고아 파일 자동 정리 |
| **중고거래 · 타임할인 · 매너온도** | 같은 학교 범위(`CampusScope`) 판매글 CRUD(예약 취소 이력만 남은 글은 안전 삭제, 진행 중 예약·거래 완료 글은 보호), 24시간 타임 할인, 24시간 쿨다운 끌어올리기, 멱등성 키 기반 직거래 예약·완료·취소, 매너온도(`36.5°C`)·후기, 예약 알림(Outbox), **비속어·불법 품목 자동 필터링** | `sale_listing` 뷰 실시간 할인가 계산, 동시 예약·가격 변경·삭제 행 잠금(`SELECT ... FOR UPDATE`), 취소 주문 연관 FK 역순 정리, `ContentModerationService` 전 도메인 금칙어·불법 품목 차단, 계정·평가 전용 CSRF 분리 검증 |
| **주변 가게 · AI 리뷰 요약** | 캠퍼스별 가게 탐색, 실시간 영업상태·학생 할인 혜택, 학생 리뷰 작성 및 **AI 리뷰 요약** | 외부 LLM(Gemini/OpenAI) 호출을 DB 트랜잭션 밖으로 분리해 커넥션 점유 차단, API 키 미설정 시 로컬 규칙 분석기 자동 폴백 |
| **캠퍼스 생활 · 다중 포털** | 학교별 학사일정 달력·커뮤니티·좋아요/북마크, 사장·매니저 센터(가게 정보·영업상태·변경 이력), 관리자 센터(학교·가게 심사·업종 카탈로그·계정 관리) | React 19 SPA(`ErrorBoundary` + `React.lazy` 코드 스플리팅)와 세션·RBAC 권한 분리(`STUDENT` / `OWNER` / `MANAGER` / `ADMIN`) |

---

## 기술 스택

| 구분 | 기술 |
| --- | --- |
| **Backend** | Java 25, Spring Boot 4.0.2, Spring Security (Session + CSRF), Spring Web MVC, MyBatis 4.0.1 (XML Mapper) |
| **Frontend** | React 19.3, Vite 8.3, React Router 7 (`HashRouter`), TanStack Query 5 |
| **Database** | TiDB Cloud Serverless (운영 · MySQL 호환 · TLS), MySQL 8.4 (Docker · 로컬), H2 MySQL Mode (로컬 `demo` · 자동화 테스트) |
| **Infra & Deploy** | Docker Multi-stage Build (`node:24-alpine` → `temurin:25-jdk` → `temurin:25-jre`), Render Blueprint (`render.yaml`), Railway, Caddy 2 (선택 HTTPS) |
| **Testing** | JUnit 5 (33개 스위트, **136건**), Node `node:test` (**15건**), Playwright E2E (**5건**) |

---

## 시스템 아키텍처

```mermaid
flowchart LR
    subgraph Client["클라이언트"]
        SPA["React 19 통합 SPA<br/>HashRouter · TanStack Query<br/>공강 매칭 · 사진 업로드 · Lazy 분할"]
        Legacy["레거시 Thymeleaf<br/>/sales · /owner · /admin"]
    end

    Proxy["Render / Railway HTTPS · Caddy 2"]

    subgraph App["Spring Boot 4.0.2 / Java 25 (단일 bootJar)"]
        Sec["Security · CSRF · 멱등성"] --> API["REST API & Portal"] --> Svc["Service · CampusScope<br/>FreeTime · afterCommit 정리<br/>Outbox · AI 리뷰 요약"] --> DAO["MyBatis 4.0.1<br/>DAO / XML"]
    end

    subgraph Data["저장소 · 외부 연동"]
        DB[("TiDB Cloud Serverless / MySQL 8.4<br/>(demo/test: H2)")]
        Uploads[("영구 파일 볼륨<br/>/var/lib/campus/uploads")]
        Ext["외부 연동 (선택)<br/>SMTP · Solapi · Maps<br/>AI LLM (Gemini/OpenAI)"]
    end

    SPA -->|"/api/* JSON & Multipart"| Proxy --> Sec
    Legacy --> Proxy
    SPA -.->|"로컬 직결"| Sec
    DAO --> DB
    Svc --> Uploads
    Svc -.-> Ext
```

- **단일 아티팩트 배포**: Gradle/`Dockerfile`이 `frontend/`를 Vite로 번들링해 `static/react`에 포함하므로 운영 시 별도 Node.js 서버가 필요 없습니다.
- **무중단 스키마 관리**: `spring.sql.init.mode=always`로 기본 테이블·뷰를 유지하고, [`SchemaIntegrityMigration`](src/main/java/com/campus/remarket/config/SchemaIntegrityMigration.java)이 기존 운영 DB의 신규 컬럼(`member.credentials_version`, `sales.freetime_booking_enabled`)과 컬럼 길이를 시작 시 멱등적으로 보강합니다.

---

## 데이터베이스 ERD

실제 운영 스키마([schema.sql](src/main/resources/schema.sql) 24T+2V, [calendar-schema.sql](src/main/resources/calendar-schema.sql) 1T) 기준 **전체 25개 테이블 · 2개 뷰 Crow's-Foot ERD**입니다.

![Campus ReMarket 전체 DB ERD](docs/db-erd.png)

> 고해상도 원본 이미지: [docs/db-erd.png](docs/db-erd.png) · 아래는 GitHub 텍스트 검색·확인을 위한 도메인별 Mermaid ERD입니다.

### 1) 중고거래 · 공강 시간 매칭 · 직거래 · 알림

```mermaid
erDiagram
    direction LR
    member {
        BIGINT id PK
        VARCHAR account_key UK
        ENUM role "STUDENT|OWNER|MANAGER|ADMIN"
        BIGINT school_id FK
    }
    student_free_slots {
        BIGINT member_id PK,FK
        TINYINT day_of_week PK "1(월)~5(금)"
        TINYINT hour_slot PK "9~17시"
    }
    sales {
        BIGINT selno PK
        BIGINT school_id FK
        BIGINT seller_member_id FK
        INT oprice
        INT discount
        VARCHAR status
        BOOLEAN freetime_booking_enabled "DEFAULT TRUE"
    }
    trade_orders {
        VARCHAR order_id PK
        BIGINT selno FK
        VARCHAR buyer
        INT agreed_price
        VARCHAR status
    }
    reservation_requests {
        BIGINT buyer_member_id PK,FK
        VARCHAR request_key PK
        VARCHAR order_id FK,UK
    }
    manner_ratings {
        BIGINT rating_id PK
        VARCHAR order_id FK
        VARCHAR reviewer_unisno FK
        INT delta
    }
    trade_reviews {
        BIGINT review_id PK
        VARCHAR order_id FK
        VARCHAR reviewer_id FK
        INT score
    }
    seller_notifications {
        VARCHAR notification_id PK
        VARCHAR order_id FK
        BIGINT seller_member_id FK
        TIMESTAMP read_at
    }
    notification_deliveries {
        VARCHAR delivery_id PK
        VARCHAR notification_id FK
        VARCHAR channel "SMS|EMAIL|KAKAO"
        VARCHAR status
    }

    member ||--o{ student_free_slots : "공강 시간표"
    sales ||--o{ trade_orders : "직거래 주문"
    trade_orders ||--o| reservation_requests : "멱등성 키"
    trade_orders ||--o{ manner_ratings : "매너 평가"
    trade_orders ||--o{ trade_reviews : "별점 후기"
    trade_orders ||--o{ seller_notifications : "예약 알림"
    seller_notifications ||--o{ notification_deliveries : "채널 발송"
```

<details>
<summary><strong>2) 회원 · 학교 · 상점 포털 · AI 리뷰 요약 ERD 펼치기</strong></summary>

```mermaid
erDiagram
    direction LR
    school {
        BIGINT id PK
        VARCHAR name UK
        VARCHAR campus_code UK
        VARCHAR email_domain
    }
    member {
        BIGINT id PK
        VARCHAR account_key UK
        ENUM role "STUDENT|OWNER|MANAGER|ADMIN"
        BIGINT school_id FK
        BIGINT owner_id FK
    }
    student {
        VARCHAR unisno PK
        BIGINT member_id FK,UK
        INT temp "0~990 (36.5C=365)"
    }
    shops {
        BIGINT shopId PK
        BIGINT school_id FK
        BIGINT owner_member_id FK,UK
        VARCHAR status
        BOOLEAN checked
    }
    shop_reviews {
        BIGINT review_id PK
        BIGINT shop_id FK
        BIGINT member_id FK
        INT rating "1~5"
        VARCHAR tags
    }
    shop_review_summaries {
        BIGINT shop_id PK,FK
        INT review_count
        DECIMAL average_rating
        VARCHAR provider "GEMINI|OPENAI|FALLBACK"
        BOOLEAN stale
    }
    shop_change_logs {
        BIGINT change_id PK
        BIGINT shop_id FK
        VARCHAR field_key
    }
    admin_action_logs {
        BIGINT action_id PK
        BIGINT shop_id FK
        BIGINT actor_member_id FK
        VARCHAR action
    }

    school ||--o{ member : "소속"
    school ||--o{ shops : "캠퍼스 상점"
    member ||--o{ member : "사장-매니저"
    member ||--o| student : "학생"
    member ||--o| shops : "소유"
    member ||--o{ shop_reviews : "리뷰 작성"
    shops ||--o{ shop_reviews : "가게 리뷰"
    shops ||--o| shop_review_summaries : "AI 요약 캐시"
    shops ||--o{ shop_change_logs : "운영 이력"
    shops ||--o{ admin_action_logs : "심사 이력"
```

</details>

<details>
<summary><strong>3) 커뮤니티 · 학교 일정 · 반응 ERD 및 보조 테이블·뷰 펼치기</strong></summary>

```mermaid
erDiagram
    direction LR
    board_categories {
        INT category_id PK
        VARCHAR category_name UK
    }
    board_posts {
        BIGINT post_id PK
        BIGINT school_id FK
        INT category_id FK
        BIGINT author_member_id FK
        VARCHAR title
    }
    board_comments {
        BIGINT comment_id PK
        BIGINT post_id FK
        BIGINT member_id
    }
    student_campus_events {
        BIGINT id PK
        BIGINT school_id FK
        BIGINT author_member_id FK
        DATE event_date
    }
    content_reactions {
        BIGINT member_id PK,FK
        VARCHAR target_type PK "SALE|POST|SHOP|COMMENT"
        BIGINT target_id PK
        VARCHAR kind PK "LIKE|BOOKMARK"
    }
    notification_settings {
        BIGINT member_id PK,FK
        BOOLEAN sms_enabled
        BOOLEAN email_enabled
        BOOLEAN kakao_enabled
    }

    board_categories ||--o{ board_posts : "분류"
    board_posts ||--o{ board_comments : "댓글"
```

| 구분 | 이름 | 역할 |
| --- | --- | --- |
| 테이블 | `email_verification` | 회원가입·계정 복구 6자리 이메일 인증 코드 및 시도 횟수 관리 |
| 테이블 | `business_categories` | 관리자 관리 가게 업종 카탈로그 (`version` 낙관적 락 포함) |
| 테이블 | `catalog_meta` | 초기 참조 데이터·시연 시드(`presentation-seed-v1`, `presentation-seed-inu-v1`, `student-free-slots-seed-v1`, `student-free-slots-seed-inu-v1`) 1회 실행 마커 |
| 뷰(View) | `sale_listing` | `sales` + `student` 조인, 만료 시간 반영 실시간 할인가(`current_price`) 및 노출 우선순위 계산 |
| 뷰(View) | `engagement_targets` | `SALE`·`POST`·`SHOP`·`COMMENT` 좋아요·북마크 대상 통합 조회 뷰 |

</details>

---

## 주요 화면 및 REST API

### 화면 진입 경로
| 화면 | React SPA 경로 (기본) | 레거시 HTML 경로 (호환용) |
| --- | --- | --- |
| 학생 마켓 홈 (공강 매칭 필터) | `/` → `/react/index.html#/` | `/sales/selectAll` ([student.html](src/main/resources/templates/pages/student.html)) |
| 내 공강 시간표 · 계정 설정 | `/react/index.html#/mypage#freetime` | — |
| 판매글 작성 (사진 업로드 · 공강 예약 ON/OFF) | `/react/index.html#/products/new` | — |
| 사장·매니저 센터 | `/react/index.html#/owner` | `/owner/` ([owner.html](src/main/resources/templates/pages/owner.html)) |
| 관리자 센터 | `/react/index.html#/admin` | `/admin/` ([admin.html](src/main/resources/templates/pages/admin.html)) |

### 핵심 REST API 요약
| 도메인 | 주요 엔드포인트 |
| --- | --- |
| **공강 매칭** | `GET / PUT /api/freetime/me`, `GET /api/freetime/matches/products`, `GET /api/freetime/matches/products/{saleId}` |
| **중고거래 & 사진** | `GET / POST /api/products`, `PUT / DELETE /api/products/{id}`, `POST /api/products/photos`, `GET /api/products/photo/{name}`, `POST /api/products/{id}/discount`, `POST /api/products/{id}/bump` |
| **직거래 & 매너** | `POST /api/trades`, `POST /api/trades/{orderId}/complete`, `POST /api/trades/{orderId}/cancel`, `POST /api/reviews`, `GET /api/profiles/me` |
| **가게 & AI 요약** | `GET /api/shops`, `GET / POST /api/shops/{id}/reviews`, `DELETE /api/shops/{id}/reviews/{reviewId}`, `POST /api/shops/{id}/reviews/summary/refresh` |
| **계정 & 보안** | `GET /api/security/csrf`, `POST /api/members/login`, `POST /api/members/logout`, `GET /api/members/me` |

> 전체 API 명세와 역할별 요청 예시는 [팀원용 코드 설명서](docs/코드와-API.md)를 참고하세요.

---

## 빠른 시작

### 사전 요구사항
- **JDK 25** (IntelliJ 사용 시 Gradle JVM을 JDK 25로 설정)
- **Node.js 24+** (`npm` 포함, Gradle 빌드 시 React 자동 번들링)
- (선택) **Docker Desktop** 또는 **MySQL 8.4**

### 1) 로컬 즉시 시연 (H2 내장 DB, MySQL 불필요)
```powershell
.\gradlew.bat demo
```
- React 자동 빌드 후 `http://127.0.0.1:8091/`에서 바로 실행됩니다.
- 시연 계정과 상세 실행 방법은 [실행 방법·시연 계정 안내](docs/실행과-시연.md)를 참고하세요.

### 2) Docker Compose로 실행 (MySQL 8.4 + 앱)
```powershell
Copy-Item .env.example .env
# .env에 CAMPUS_DB_PASSWORD, MYSQL_ROOT_PASSWORD 및 필요 시 SMTP/AI 키 입력
docker compose up --build -d
docker compose logs -f app
```
- 접속 주소: `http://localhost:8080/`
- 데이터는 `mysql_data`, 업로드 사진은 `campus_uploads` 볼륨에 영구 보관됩니다. (`docker compose down -v`는 볼륨 데이터를 삭제하므로 주의)

### 3) 로컬 MySQL + IntelliJ / Gradle 직접 실행
```powershell
$env:CAMPUS_DB_URL = 'jdbc:mysql://localhost:3306/campus_remarket?connectionTimeZone=%2B09:00&forceConnectionTimeZoneToSession=true'
$env:CAMPUS_DB_USER = 'campus'
$env:CAMPUS_DB_PASSWORD = [Net.NetworkCredential]::new('', (Read-Host 'MySQL 비밀번호' -AsSecureString)).Password
.\gradlew.bat bootRun
```
- 접속 주소: `http://localhost:8080/`
- 로컬 전용 설정(`config/local.properties`, Git 제외) 및 외부 MySQL 권한 설정은 [MySQL 연결 절차](docs/MySQL-연결.md) · [로컬 MySQL 설정](docs/MySQL-local.md)을 참고하세요.

<details>
<summary><strong>초기 MySQL 데이터베이스 및 첫 관리자 계정 생성 SQL 펼치기</strong></summary>

```sql
CREATE DATABASE campus_remarket CHARACTER SET utf8mb4 COLLATE utf8mb4_bin;
CREATE USER 'campus'@'localhost' IDENTIFIED BY RANDOM PASSWORD;
GRANT ALL PRIVILEGES ON campus_remarket.* TO 'campus'@'localhost';
```

첫 관리자 계정은 BCrypt 해시를 생성해 직접 등록할 수 있습니다.
```powershell
docker run --rm -it httpd:2.4-alpine htpasswd -nBC 12 campusadmin
docker compose exec db mysql -u campus -p campus_remarket
```
```sql
SET @admin_hash = '<BCrypt 해시>';
INSERT INTO member (login_id, account_key, password, name, email, role, created_at, withdrawn)
SELECT 'campusadmin', 'staff:campusadmin', @admin_hash, '운영 관리자', 'admin@example.org',
       'ADMIN', CURRENT_TIMESTAMP(6), FALSE
WHERE @admin_hash REGEXP '^[$]2[aby][$][0-9]{2}[$][./A-Za-z0-9]{53}$';
```

</details>

---

## 클라우드 배포 (Render + TiDB / Railway)

### 1) Render Blueprint + TiDB Cloud Serverless *(현재 상시 운영)*
- **운영 접속 주소**: [https://campus-remarket-t6vk.onrender.com](https://campus-remarket-t6vk.onrender.com) *(무료 티어 15분 유휴 슬립 — 최초 접속 시 30~60초 소요 가능)*
- **헬스체크**: [https://campus-remarket-t6vk.onrender.com/api/health](https://campus-remarket-t6vk.onrender.com/api/health)
- **구성 요약**: 저장소 루트 [`render.yaml`](render.yaml) Blueprint + [`application-render.properties`](src/main/resources/application-render.properties) (`SPRING_PROFILES_ACTIVE=hosted,render`) 기반 자동 배포, Render 512MB RAM JVM 튜닝, TiDB Serverless TLS·HikariCP 유휴 연결 관리, `CAMPUS_PRESENTATION_SEED=true` 1회성 시연 데이터 자동 투입.
- 상세 설정 및 트러블슈팅은 [Render + TiDB 배포 가이드](docs/Render-TiDB-배포.md)를 참고하세요.

### 2) Railway / 자체 Docker HTTPS 배포 *(대안 구성)*
`Dockerfile` 기반 멀티스테이지 빌드로 동일하게 배포할 수 있으며, 영구 볼륨이 필요한 환경에서는 아래 환경변수와 볼륨을 설정합니다.

| 항목 | 설정값 | 설명 |
| --- | --- | --- |
| **Volume Mount** | `/var/lib/campus/uploads` | 업로드된 상품·가게·학교 사진 영구 저장 경로 |
| `RAILWAY_RUN_UID` | `0` | Railway 볼륨 마운트 쓰기 권한 확보 |
| `CAMPUS_DB_URL` | `jdbc:mysql://...` | MySQL 연결 JDBC URL (`connectionTimeZone=%2B09:00` 권장) |
| `CAMPUS_DB_USER` / `CAMPUS_DB_PASSWORD` | DB 계정 정보 | MySQL 접속 자격 증명 |
| `CAMPUS_PRESENTATION_SEED` | `true` (시연 시) / `false` (실운영) | 1회성 시연 데이터 자동 시드 스위치 (`catalog_meta` 마커로 중복 투입 방지) |
| `GEMINI_API_KEY` / `OPENAI_API_KEY` | 선택 | 미설정 시 가게 리뷰 AI 요약 로컬 분석기 자동 폴백 |

> 자체 서버에서 HTTPS를 직접 구성할 경우 `.env`의 `CAMPUS_DOMAIN` 설정 후 `docker compose --profile https up -d --build`로 Caddy 자동 인증서를 발급할 수 있습니다.

---

## 자동화 테스트 및 검증

```powershell
# 전체 검증 (JUnit 136건 + 프론트엔드 단위 테스트 15건 + Vite 번들 + bootJar)
.\gradlew.bat check bootJar

# 프론트엔드 단위 테스트만 빠르게 실행
npm --prefix frontend test

# 주요 도메인 통합 테스트 개별 실행 예시
.\gradlew.bat test --tests com.campus.remarket.FreeTimeMatchingTests
.\gradlew.bat test --tests com.campus.remarket.ProductPhotoUploadTests
.\gradlew.bat test --tests com.campus.remarket.SaleDeletionPolicyTests
.\gradlew.bat test --tests com.campus.remarket.RenderTidbConfigTests
.\gradlew.bat test --tests com.campus.remarket.ContentModerationTests
```

| 테스트 계층 | 스위트 / 건수 | 주요 검증 범위 |
| --- | --- | --- |
| **백엔드 JUnit 5 (H2)** | **33 suites · 136 tests** | 보안/CSRF/RBAC, 공강 매칭·ON/OFF·원클릭 예약, 사진 업로드·`afterCommit` 삭제·24h 고아 정리, 취소 예약 판매글 삭제·FK 정리, 가게 리뷰 동시성·AI 요약, 비속어·불법 품목 필터링(`ContentModerationService`), 멱등 스키마 마이그레이션, 시연 시드(4색 가게 배지 포함), Render+TiDB 프로파일·`/api/health` |
| **프론트엔드 `node:test`** | **15 tests** | API CSRF 자동 첨부, FormData 사진 업로드, 공강 저장·매칭 API, `productInput` ON/OFF 보존 |
| **Playwright E2E (`e2e/`)** | **5 specs** | 실제 브라우저 기반 학생/사장/관리자 핵심 시나리오 ([React 실행·검증 문서](docs/React-실행.md)) |

---

## 발표 피드백 반영 및 차후 고도화 설계

최종 발표 심사 과정에서 수렴한 6가지 현업·운영 피드백 중 즉시 효과가 높은 신뢰·안전 기능은 코드로 우선 구현했고, 중장기 운영 확장 과제는 기존 아키텍처에 맞춘 고도화 설계로 정리했습니다.

### 1) 즉시 구현 반영 완료 (신뢰 · 안전 필터)
- **비속어·욕설 자동 필터링 ([`ContentModerationService.java`](src/main/java/com/campus/remarket/shared/service/ContentModerationService.java))**: 판매글(`SalesService`), 커뮤니티 게시글·댓글(`BoardService`), 학교 일정(`CampusEventService`), 가게 리뷰(`ShopReviewService`), 거래 후기(`TradeReviewService`) 저장 시 공백·특수문자 우회 입력까지 정규화하여 차단하고, `시발점`·`전자공학` 등 정상 캠퍼스 어휘의 오탐을 방지했습니다.
- **불법·거래금지 품목 1차 차단**: 중고거래 판매글 등록·수정 시 담배·주류, 의약품·마약류, 위조품·불법복제, 무기·위험물, 개인정보·학사부정(대리시험·과제대행 등) 키워드를 검출해 `HTTP 400`으로 즉시 차단합니다.

### 2) 차후 아키텍처 고도화 설계
| 피드백 영역 | 현재 기반 구조 | 고도화 설계 방향 |
| --- | --- | --- |
| **편입·자퇴 시 학적 진위 검증** | `StudentStatus` (`ENROLLED`/`GRADUATED`), 대학 이메일 6자리 인증 | `StudentStatus` 확장(`ON_LEAVE`·`TRANSFERRED`·`WITHDRAWN`) 및 **학기 단위(6개월) 학교 이메일 재인증 만료일(`verified_until`)** 도입. 만료 시 신규 거래·글쓰기를 자동 제한하고, 편입 시 새 대학 이메일 인증으로 소속(`school_id`)만 이관해 거래 이력 보존 |
| **불법·유해 상품 다층 검증** | 1단계 금칙어·품목 필터(`ContentModerationService`), 실제 이미지 바이트 검사 | **2단계 신고 누적 자동 블라인드(`BLINDED`) + 관리자 센터 검토 로그** → **3단계 외부 이미지 유해성 검사 API(SafeSearch/Moderation)** 연동으로 텍스트·이미지 이중 검증 |
| **상품성 · 접속률(리텐션) 강화** | 24시간 타임할인, 끌올, 히어로 캐러셀, 가게온 학생 혜택 | 개강·시험기간 전공책 프로모션 배너, 첫 공강 거래·후기 작성 시 **주변 가게 제휴 쿠폰 발급(사장님 센터 연동)**으로 학생 재방문율과 상권 유입을 동시 견인 |
| **학과·조교 조직 소통 및 담당자 인수인계** | 사장님-매니저 위임(`owner_id`) 및 변경 감사 로그 패턴 | 권한을 개인 계정이 아닌 **`학과/조직(Department)` 엔티티에 귀속**시켜 조교가 교체되더라도 학과 공지·회식 제휴·행사 일정 이력이 단절되지 않는 **무중단 역할 인수인계** 구조 적용 |
| **지역구 · 어린이집 등 타 도메인 확장** | `school_id` + `CampusScope` 멀티 테넌트 완전 데이터 격리 | `school` 도메인을 **`organization(대학·지역구·어린이집·학부모회)`**으로 일반화하고 진입 인증 수단(학교 이메일 → 초대코드·지역 인증)만 교체해 핵심 코드 재작성 없이 폐쇄형 신뢰 커뮤니티 플랫폼으로 수평 확장 |

---

## 프로젝트 구조 및 문서

```text
campus-remarket/
├── src/main/java/com/campus/remarket/
│   ├── freetime/       # 공강 시간표, 매칭 서비스, REST API, 초기 시연 시드
│   ├── market/         # 판매글, 타임할인, 사진 업로드/afterCommit 정리/고아 배치
│   ├── trade/          # 멱등 직거래 예약, 매너온도, 거래 후기, 알림 Outbox
│   ├── shop/           # 캠퍼스 가게, 리뷰, AI 리뷰 요약(Gemini/OpenAI/Fallback)
│   ├── member/         # 학생/사장/매니저/관리자 인증, 학교 범위, 이메일 인증
│   ├── board/          # 캠퍼스 커뮤니티 게시판·댓글
│   ├── campus/         # 학교 학사일정 달력
│   ├── engagement/     # 통합 좋아요·북마크
│   └── config/         # Security, CSRF, 멱등 스키마 마이그레이션, 시연 시드
├── src/main/resources/
│   ├── schema.sql                      # MySQL 8.4 / TiDB 운영 스키마 & 뷰
│   ├── application-render.properties   # Render 512MB + TiDB Serverless 최적화 프로파일
│   └── mappers/                        # MyBatis XML Mapper
├── render.yaml                         # Render Blueprint (Docker · Free · Singapore)
├── frontend/                           # React 19 + Vite 통합 SPA
├── e2e/                                # Playwright E2E 테스트
└── docs/                               # 프로젝트 기술 문서, 전체 DB ERD(PNG), DDL/DML SQL 및 배포 가이드
```

### 추가 문서 링크
- [전체 DB ERD (Crow's-Foot PNG, 25T · 2V)](docs/db-erd.png) · [테이블 생성 SQL (DDL)](docs/sql/01_create_tables.sql) · [초기·시연 데이터 SQL (DML)](docs/sql/02_insert_data.sql)
- [패키지 구조](docs/패키지-구조.md) · [Java 파일별 역할](docs/파일별-역할.md)
- [팀원용 코드·API 설명서](docs/코드와-API.md) · [React 실행·코드 흐름](docs/React-실행.md)
- [실행 방법·시연 계정 안내](docs/실행과-시연.md) · [MySQL 연결 절차](docs/MySQL-연결.md) · [Render + TiDB 배포 가이드](docs/Render-TiDB-배포.md) · [H2 자료 이관 안내](tools/H2-이관.md)
