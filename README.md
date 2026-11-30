# 캠퍼스 리마켓

학생 중고거래, 학교생활, 사장·매니저 센터, 관리자 화면을 하나의 Spring Boot 앱에서 제공합니다. IntelliJ에서는 `build.gradle`과 `src`가 있는 이 폴더를 열고 Gradle JVM을 JDK 25로 선택하세요. 실행 클래스는 `com.campus.remarket.CampusApplication`입니다.

코드는 `com.campus.remarket` 아래에서 회원·상품·거래·후기·게시판·학교·가게 등 기능별로 분류하며, 운영 DB 접근은 모두 MyBatis DAO와 Mapper XML로 통일했습니다. [패키지 구조](docs/패키지-구조.md)와 [Java 파일별 역할](docs/파일별-역할.md)에서 수정할 위치를 찾을 수 있습니다.

별도 MySQL 연결 전 로컬 시연은 `.\gradlew.bat demo`로 실행합니다. 학생 화면은 http://127.0.0.1:8091/sales/selectAll 입니다. [실행 방법·시연 계정·외부 MySQL 설정](docs/실행과-시연.md)을 참고하세요. 일반 실행은 MySQL을 계속 사용합니다.

## React 통합 SPA와 REST API

`frontend/`에 전체 화면을 통합한 React 19 SPA를 구현했습니다. 루트 주소(`/`)로 접속하면 `/react/index.html#/`로 자동 이동하며, 학생(중고거래·타임할인·학교 일정·커뮤니티·주변 가게·거래/알림·매너온도 프로필·계정 설정), 사장·매니저 센터, 관리자 센터, 로그인/회원가입까지 13개 화면이 기존 Spring Boot REST API·세션·MyBatis·MySQL을 공유합니다.

- `ErrorBoundary` 및 `React.lazy`/`Suspense` 라우트 코드 스플리팅을 적용해 초기 번들을 경량화했습니다.
- 기존 Thymeleaf/HTML 화면(`/sales/selectAll`, `/owner/`, `/admin/`)도 호환성을 위해 그대로 유지됩니다.

JDK 25와 Node.js 24+(npm 포함)를 준비한 뒤 `.\gradlew.bat demo`로 실행하면 React도 함께 빌드됩니다. 주소는 http://127.0.0.1:8091/ (또는 http://127.0.0.1:8091/react/index.html#/)입니다. 일반 MySQL 실행에서는 http://localhost:8080/ 을 사용합니다. [React 실행·코드 흐름](docs/React-실행.md)에 개발 서버 실행, 주요 파일, Playwright E2E 검증 방법을 정리했습니다.

별도 서버의 DB·계정·네트워크 준비와 IntelliJ 설정 순서는 [MySQL 연결 절차](docs/MySQL-연결.md)에 정리했습니다. 실제 외부 서버 작업은 대상과 적용 범위를 확인하고 동의받은 뒤 진행합니다.

## 처음 열어 볼 파일

| 화면 | React 진입 경로 | 레거시 HTML 경로 |
| --- | --- | --- |
| 통합 홈(학생 마켓) | `/` → `/react/index.html#/` | `/sales/selectAll` ([student.html](src/main/resources/templates/pages/student.html)) |
| 사장·매니저 센터 | `/react/index.html#/owner` | `/owner/` ([owner.html](src/main/resources/templates/pages/owner.html)) |
| 관리자 센터 | `/react/index.html#/admin` | `/admin/` ([admin.html](src/main/resources/templates/pages/admin.html)) |

화면 라우팅과 루트 리다이렉트는 [PortalPageController.java](src/main/java/com/campus/remarket/shared/controller/PortalPageController.java)와 [App.jsx](frontend/src/App.jsx)에 있습니다. 기본 기능과 개선점, DB 연결 방식, 게시판 CRUD와 역할별 REST 요청 예시는 [팀원용 코드 설명서](docs/코드와-API.md)에 정리했습니다.

## 시스템 아키텍처

```mermaid
flowchart TB
    subgraph Client["클라이언트 (Browser)"]
        SPA["React 19 통합 SPA<br/>HashRouter · TanStack Query<br/>ErrorBoundary · React.lazy 코드 스플리팅"]
        Legacy["레거시 Thymeleaf HTML<br/>/sales/selectAll · /owner/ · /admin/"]
    end

    subgraph Edge["리버스 프록시 (선택 · --profile https)"]
        Caddy["Caddy 2<br/>HTTPS 80/443 자동 인증서"]
    end

    subgraph App["Spring Boot 4.0.2 / Java 25 (단일 bootJar)"]
        Sec["보안·세션 경계<br/>Spring Security · HttpOnly/SameSite 쿠키<br/>CSRF 이중 검증 · Idempotency-Key"]
        API["REST API & Portal Controllers<br/>인증 · 상품/할인 · 직거래/후기<br/>커뮤니티/좋아요 · 학교 일정 · 사장/관리자 포털"]
        Svc["Service & Domain Layer<br/>학교 범위 검증(CampusScope) · 파일 업로드 검증<br/>예약 알림 아웃박스 스케줄러"]
        DAO["MyBatis 4.0.1<br/>DAO & Mapper XML"]
    end

    subgraph Storage["데이터 · 저장소"]
        DB[("MySQL 8.4<br/>campus_remarket<br/>(로컬 demo·테스트: H2 MySQL 모드)")]
        Uploads[("파일 스토리지<br/>./uploads 또는<br/>/var/lib/campus/uploads")]
    end

    subgraph External["외부 연동 (선택 · 환경변수 설정 시 활성)"]
        SMTP["SMTP 메일 서버<br/>이메일 인증 · 계정 복구 · 알림"]
        Solapi["Solapi API<br/>SMS · 카카오 알림톡"]
        Maps["Kakao Geocoding / Google Maps<br/>주소 ↔ 좌표 변환"]
    end

    SPA -->|"/api/* JSON + 쿠키"| Caddy
    Legacy -->|"HTML/정적 리소스"| Caddy
    Caddy -->|"HTTP :8080"| Sec
    SPA -.->|"로컬 실행 직접 연결"| Sec
    Sec --> API --> Svc --> DAO --> DB
    Svc --> Uploads
    Svc -.->|"STARTTLS :587"| SMTP
    Svc -.->|"HTTPS Outbox"| Solapi
    Svc -.->|"REST API"| Maps
```

- **빌드 통합**: Gradle(`build.gradle`)과 멀티스테이지 `Dockerfile`이 `frontend/` React 앱을 Vite로 번들링해 `static/react`에 포함하므로 운영 서버에 별도 Node.js 프로세스가 필요하지 않습니다.
- **검증 체계**: 백엔드 121개 JUnit 테스트(`H2`), 프론트엔드 12개 API 단위 테스트(`node --test`), 실제 브라우저 5개 Playwright E2E 시나리오(`e2e/`)로 회귀를 검증합니다.

## 데이터베이스 ERD

실제 운영 스키마([schema.sql](src/main/resources/schema.sql), [calendar-schema.sql](src/main/resources/calendar-schema.sql)) 기준 전체 테이블 관계도입니다.

```mermaid
erDiagram
    school {
        BIGINT id PK
        VARCHAR name UK
        VARCHAR region
        VARCHAR email_domain
        VARCHAR address
        DECIMAL latitude
        DECIMAL longitude
        VARCHAR campus_code UK
        BIGINT version
    }

    member {
        BIGINT id PK
        VARCHAR login_id
        VARCHAR account_key UK
        VARCHAR password
        VARCHAR name
        VARCHAR email UK
        ENUM role
        ENUM student_status
        BIGINT school_id FK
        VARCHAR business_no UK
        BIGINT owner_id FK
        BOOLEAN withdrawn
    }

    student {
        VARCHAR unisno PK
        BIGINT member_id FK,UK
        INT temp "0~990 (365 = 36.5C)"
    }

    shops {
        BIGINT shopId PK
        BIGINT school_id FK
        BIGINT owner_member_id FK,UK
        VARCHAR shopname
        VARCHAR busi_kind
        VARCHAR status
        BOOLEAN checked
        BIGINT version
    }

    sales {
        BIGINT selno PK
        BIGINT school_id FK
        VARCHAR seller
        BIGINT seller_member_id FK
        VARCHAR category
        VARCHAR name
        INT oprice
        INT discount
        VARCHAR status
        TIMESTAMP bumped_at
    }

    trade_orders {
        VARCHAR order_id PK
        BIGINT selno FK
        VARCHAR buyer
        INT agreed_price
        VARCHAR status
        VARCHAR meeting_place
        TIMESTAMP meeting_time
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
        VARCHAR recipient_unisno FK
        VARCHAR feedback
        INT delta
    }

    trade_reviews {
        BIGINT review_id PK
        VARCHAR order_id FK
        VARCHAR reviewer_id FK
        VARCHAR target_id FK
        INT score
        VARCHAR attitude
        INT temperature_delta
    }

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
        TEXT content
    }

    board_comments {
        BIGINT comment_id PK
        BIGINT post_id FK
        BIGINT member_id
        VARCHAR content
    }

    student_campus_events {
        BIGINT id PK
        BIGINT school_id FK
        BIGINT author_member_id FK
        VARCHAR title
        DATE event_date
        VARCHAR category
    }

    content_reactions {
        BIGINT member_id PK,FK
        VARCHAR target_type PK "SALE|POST|SHOP|COMMENT"
        BIGINT target_id PK
        VARCHAR kind PK "LIKE|BOOKMARK"
    }

    seller_notifications {
        VARCHAR notification_id PK
        VARCHAR order_id FK
        BIGINT seller_member_id FK
        BIGINT sale_id FK
        TIMESTAMP read_at
    }

    notification_deliveries {
        VARCHAR delivery_id PK
        VARCHAR notification_id FK
        VARCHAR channel "SMS|EMAIL|KAKAO"
        VARCHAR status
    }

    notification_settings {
        BIGINT member_id PK,FK
        BOOLEAN sms_enabled
        BOOLEAN email_enabled
        BOOLEAN kakao_enabled
    }

    shop_change_logs {
        BIGINT change_id PK
        BIGINT shop_id FK
        BIGINT actor_member_id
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
    school ||--o{ sales : "캠퍼스 상품"
    school ||--o{ board_posts : "학교 게시판"
    school ||--o{ student_campus_events : "학교 행사"

    member ||--o{ member : "사장-매니저"
    member ||--o| student : "학생 프로필"
    member ||--o| shops : "사장 소유"
    member ||--o| notification_settings : "알림 설정"
    member ||--o{ content_reactions : "좋아요/반응"
    member ||--o{ board_posts : "작성"
    member ||--o{ student_campus_events : "행사 등록"
    member ||--o{ reservation_requests : "예약 멱등성"
    member ||--o{ seller_notifications : "수신"
    member ||--o{ admin_action_logs : "승인/배정 이력"

    student ||--o{ sales : "판매"
    student ||--o{ manner_ratings : "평가/피평가"
    student ||--o{ trade_reviews : "후기 작성/수신"

    sales ||--o{ trade_orders : "직거래 주문"
    sales ||--o{ seller_notifications : "예약 알림"
    trade_orders ||--o| reservation_requests : "중복 예약 방지"
    trade_orders ||--o{ manner_ratings : "매너 평가"
    trade_orders ||--o{ trade_reviews : "별점 후기"
    trade_orders ||--o{ seller_notifications : "주문 알림"
    seller_notifications ||--o{ notification_deliveries : "채널별 발송"

    board_categories ||--o{ board_posts : "분류"
    board_posts ||--o{ board_comments : "댓글"
    shops ||--o{ shop_change_logs : "운영 변경 이력"
    shops ||--o{ admin_action_logs : "관리자 심사 이력"
```

### 보조 테이블 및 SQL 뷰

| 구분 | 이름 | 역할 |
| --- | --- | --- |
| 테이블 | `email_verification` | 회원가입·계정 복구 6자리 이메일 인증 코드 및 시도 횟수 관리 |
| 테이블 | `business_categories` | 관리자 관리 가게 업종 카탈로그 (`version` 낙관적 락 포함) |
| 테이블 | `catalog_meta` | 초기 참조 데이터 시드 완료 여부 메타 테이블 |
| 뷰(View) | `sale_listing` | `sales` + `student` 조인, 만료 시간 반영 실시간 할인가(`current_price`) 및 노출 우선순위(`exposure_priority`) 계산 |
| 뷰(View) | `engagement_targets` | `SALE`·`POST`·`SHOP`·`COMMENT` 좋아요 대상 통합 조회 뷰 |

## Docker로 실행

Docker Compose에서 MySQL 8.4와 앱을 함께 실행할 수 있습니다. PowerShell에서 프로젝트 폴더로 이동한 뒤 환경설정 파일을 복사합니다.

```powershell
Copy-Item .env.example .env
```

`.env`의 `CAMPUS_DB_PASSWORD`와 `MYSQL_ROOT_PASSWORD`에 서로 다른 비밀번호를 입력합니다. 학생 회원가입에 사용할 학교 이메일 인증을 위해 `SMTP_HOST`, `SMTP_USERNAME`, `SMTP_PASSWORD`, `MAIL_FROM`도 메일 서비스 설정에 맞게 입력하세요. 기본 메일 연결은 587번 포트와 STARTTLS를 사용합니다.

```powershell
docker compose up --build -d
docker compose logs -f app
```

| 화면 | 기본 로컬 주소 |
| --- | --- |
| 학생 마켓 | http://localhost:8080/sales/selectAll |
| 학교 달력 | http://localhost:8080/sales/selectAll#life/calendar |
| 사장·매니저 | http://localhost:8080/owner/ |
| 관리자 | http://localhost:8080/admin/ |

회원, 거래, 학생 행사는 `mysql_data` 볼륨에 저장하고 업로드한 사진은 `campus_uploads` 볼륨에 저장합니다. `docker compose down` 이후 같은 프로젝트에서 `docker compose up -d`로 다시 시작할 수 있습니다. `down -v`는 볼륨과 그 안의 데이터를 삭제합니다. 기존 MySQL이 PC의 3306번을 사용한다면 `.env`에서 `CAMPUS_MYSQL_PORT`를 다른 포트로 지정하세요.

## IntelliJ 또는 Gradle로 실행

이 PC에 준비한 프로젝트 전용 MySQL은 `127.0.0.1:3307`을 사용합니다. `실행하기.cmd`는 로컬 DB를 먼저 시작하며, IntelliJ 실행 방법과 종료 방법은 [이 PC의 MySQL 설정](docs/MySQL-local.md)을 참고하세요. 접속 정보는 Git에서 제외된 `config/local.properties`에서 읽습니다.

독립 MySQL 8.4 서버를 사용하거나, 위 설정 후 `docker compose up -d db`로 DB만 실행합니다. 아래 SQL은 **같은 PC의 MySQL**을 처음 준비하는 예시입니다. 별도 서버는 [MySQL 연결 절차](docs/MySQL-연결.md)의 접속 호스트·권한 설정을 따르세요. 두 번째 문장이 출력한 비밀번호를 복사해 앱의 `CAMPUS_DB_PASSWORD`에 설정하세요.

```sql
CREATE DATABASE campus_remarket CHARACTER SET utf8mb4 COLLATE utf8mb4_bin;
CREATE USER 'campus'@'localhost' IDENTIFIED BY RANDOM PASSWORD;
GRANT ALL PRIVILEGES ON campus_remarket.* TO 'campus'@'localhost';
```

PowerShell에서 아래 환경변수를 설정합니다. IntelliJ를 사용한다면 실행 구성의 환경변수에 같은 값을 입력하세요. Compose의 `.env`는 Docker Compose가 읽는 파일입니다.

```powershell
$env:CAMPUS_DB_URL = 'jdbc:mysql://localhost:3306/campus_remarket?connectionTimeZone=%2B09:00&forceConnectionTimeZoneToSession=true'
$env:CAMPUS_DB_USER = 'campus'
$env:CAMPUS_DB_PASSWORD = [Net.NetworkCredential]::new('', (Read-Host 'MySQL 비밀번호' -AsSecureString)).Password
.\gradlew.bat bootRun
```

Gradle 래퍼가 프로젝트에서 지정한 Gradle 버전을 내려받습니다. 전체 빌드와 회귀 테스트는 `.\gradlew.bat build`로 실행합니다. 자동 테스트는 테스트 전용 H2와 예시 계정을 사용합니다. 배포 JAR는 `build/libs/`에 생성됩니다.

## 데이터 초기화와 기존 자료

서버는 `spring.sql.init.mode=always`로 테이블과 뷰를 준비합니다. 새 DB에는 가입과 게시판에 필요한 학교·분류가 등록됩니다. 회원 계정, 상품, 주문, 학생 행사는 사용자가 등록하면서 생깁니다.

이전 SQL의 `GENERATED BY DEFAULT AS IDENTITY`는 MySQL에서 구문 오류를 일으켰고, 예시 계정 `demo-buyer`를 넣는 `data.sql`은 두 번째 실행 시 기본 키와 충돌했습니다. 현재 스키마는 MySQL의 `AUTO_INCREMENT`를 사용하며, 테이블을 처음 만들 때 인덱스를 함께 생성합니다. 기존 파일형 H2 DB에 실제 자료가 있다면 원본 DB를 닫고 복사본과 **새 빈 MySQL DB**를 준비한 뒤 이관 안내를 따르세요. [H2 자료 이관 안내](tools/H2-이관.md)

새 DB에서 학생과 사장은 회원가입 화면을 이용하고, 매니저는 사장이 센터에서 발급합니다. 첫 관리자 계정은 운영 담당자가 직접 등록할 수 있습니다. 아래 명령은 암호를 대화형으로 입력받아 BCrypt 해시를 출력합니다.

```powershell
docker run --rm -it httpd:2.4-alpine htpasswd -nBC 12 campusadmin
docker compose exec db mysql -u campus -p campus_remarket
```

MySQL에서 아래 예문의 해시 자리에 앞 명령이 출력한 `campusadmin:` 뒤의 BCrypt 문자열을 입력합니다. 운영 담당자의 이메일로 바꾸면 계정 찾기에도 사용할 수 있습니다.

```sql
SET @admin_hash = '<BCrypt 해시>';
INSERT INTO member (login_id, account_key, password, name, email, role, created_at, withdrawn)
SELECT 'campusadmin', 'staff:campusadmin', @admin_hash, '운영 관리자', 'admin@example.org',
       'ADMIN', CURRENT_TIMESTAMP(6), FALSE
WHERE @admin_hash REGEXP '^[$]2[aby][$][0-9]{2}[$][./A-Za-z0-9]{53}$';
```

## 공개 HTTPS

공개 서버를 사용할 때는 도메인의 DNS를 서버 IP로 연결하고 80·443 포트를 열어 둡니다. `.env`의 `CAMPUS_DOMAIN`에 호스트 이름을 입력한 뒤 `docker compose --profile https up -d --build`를 실행하면 Caddy가 인증서를 발급하고 요청을 앱에 전달합니다. 배포 서비스가 HTTPS와 기본 도메인을 제공하는 경우에는 앱에 외부 MySQL 연결 정보를 환경변수로 설정하고 업로드 경로 `/var/lib/campus/uploads`에 영구 저장소를 연결하세요.

지도에 사용할 키는 `.env.example`에서 변수 이름을 확인할 수 있습니다. Git에는 Gradle 래퍼와 소스, 실행 예시를 포함하며 실제 비밀번호와 키는 실행 환경에서 설정합니다.
