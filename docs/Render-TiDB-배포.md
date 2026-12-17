# Render + TiDB Cloud Serverless 연동 · 배포 가이드

> **대상 구성**: **Render Free Tier (Docker · 512MB RAM · Singapore)** + **TiDB Cloud Serverless Starter (무료 · MySQL 호환 · Singapore)**  
> 기존 Railway 및 로컬 Docker Compose 설정(`SPRING_PROFILES_ACTIVE=hosted`)은 그대로 유지하면서, 포트폴리오 상시 무료 운영을 위한 `render` 프로파일과 `render.yaml` Blueprint를 추가한 구성입니다.

---

## 1. 사전 준비 요약

| 구성 요소 | 선택 옵션 | 설정 이유 |
| --- | --- | --- |
| **TiDB Cloud Serverless** | AWS · **Singapore (`ap-southeast-1`)** | Render 싱가포르 리전과 동일 리전 배치 시 DB 왕복 지연 최소화(1~5ms), 기본 콜레이션 `utf8mb4_bin` 일치 |
| **Render Web Service** | Docker · **Free** · **Singapore** | `render.yaml` 자동 인식, `Dockerfile` 멀티스테이지 빌드, `/api/health` 헬스체크 |
| **Spring 프로파일** | `hosted,render` | HTTPS 프록시 헤더(`framework`), 512MB RAM용 Tomcat 스레드(32)·HikariCP 풀(5), TiDB TLS/유휴 끊김 방지(`max-lifetime=4분`) 자동 적용 |
| **시연 데이터** | `CAMPUS_PRESENTATION_SEED=true` | 최초 기동 시 25테이블·2뷰 + 인하대·인천대 시연 데이터 1회 자동 투입 (`catalog_meta` 마커로 재시작 시 중복 투입 방지) |

---

## 2. 1단계: TiDB Cloud Serverless 클러스터 생성

1. [TiDB Cloud 콘솔](https://tidbcloud.com/) 로그인 → **Create Cluster** → **Serverless (Starter · 무료)** 선택.
2. **Cloud Provider**: `AWS` / **Region**: **`Singapore (ap-southeast-1)`** 선택 후 클러스터 생성.
3. 생성 완료 후 우측 상단 **Connect** 클릭:
   - **Connect With**: `Java (JDBC)` 선택
   - **Generate Password** 클릭 후 아래 3개 값을 메모(비밀번호는 창을 닫으면 다시 볼 수 없음):
     - **Host**: 예) `gateway01.ap-southeast-1.prod.aws.tidbcloud.com`
     - **Port**: `4000`
     - **User**: 예) `xxxxxxxxx.root`
     - **Password**: 생성된 비밀번호
4. *(권장)* 좌측 **SQL Editor**에서 아래 1줄을 실행해 전용 DB를 미리 만듭니다. *(생략해도 앱 기동 시 `createDatabaseIfNotExist=true`로 자동 생성됩니다.)*
   ```sql
   CREATE DATABASE IF NOT EXISTS campus_remarket;
   ```
5. **Networking (Public Endpoint)**: Render 무료 티어는 고정 아웃바운드 IP를 제공하지 않으므로, TiDB Cloud 기본 Public Endpoint(TLS + 사용자 비밀번호 인증 필수)를 유지합니다.

---

## 3. 2단계: Render 배포 (Blueprint 1-클릭 권장)

### 방법 A. `render.yaml` Blueprint로 자동 생성 (권장)
1. 이 저장소의 최신 변경 사항을 GitHub에 푸시합니다.
2. [Render 대시보드](https://dashboard.render.com/) → **New +** → **Blueprint** 선택.
3. GitHub 저장소(`campus-remarket`)를 연결하면 루트의 [`render.yaml`](../render.yaml)이 자동 인식됩니다.
4. 화면에 표시되는 필수 환경변수 **3개만 입력**합니다:

| 환경변수 키 | 입력값 |
| --- | --- |
| `TIDB_HOST` | TiDB 콘솔의 Host (예: `gateway01.ap-southeast-1.prod.aws.tidbcloud.com`) |
| `CAMPUS_DB_USER` | TiDB 콘솔의 User (예: `xxxxxxxxx.root`) |
| `CAMPUS_DB_PASSWORD` | TiDB 콘솔에서 생성한 Password |

5. **Apply**를 클릭하면 Docker 빌드 → TiDB 스키마/시연 데이터 자동 초기화 → `/api/health` 점검 통과 후 `https://<서비스명>.onrender.com` 주소로 배포됩니다.

### 방법 B. Render 대시보드에서 수동 Web Service 생성 시
Blueprint 대신 직접 **Web Service** (`Runtime: Docker`, `Region: Singapore`, `Instance Type: Free`, `Health Check Path: /api/health`)를 만든다면 아래 환경변수를 입력합니다.

| 환경변수 | 값 |
| --- | --- |
| `SPRING_PROFILES_ACTIVE` | `hosted,render` |
| `JAVA_TOOL_OPTIONS` | `-Xms64m -Xmx224m -XX:MaxMetaspaceSize=160m -XX:ReservedCodeCacheSize=48m -Xss512k -XX:+UseSerialGC` |
| `TIDB_HOST` | `gateway01.ap-southeast-1.prod.aws.tidbcloud.com` *(실제 호스트)* |
| `TIDB_PORT` | `4000` |
| `TIDB_DATABASE` | `campus_remarket` |
| `CAMPUS_DB_USER` | `<TiDB 사용자명>` |
| `CAMPUS_DB_PASSWORD` | `<TiDB 비밀번호>` |
| `CAMPUS_PRESENTATION_SEED` | `true` |
| `CAMPUS_PRESENTATION_PASSWORD` | `campus1234!` |
| `CAMPUS_AI_PROVIDER` | `auto` |

> 직접 JDBC URL을 지정하고 싶다면 `TIDB_HOST` 대신 `CAMPUS_DB_URL`을 아래 형식으로 입력할 수도 있습니다.  
> `jdbc:mysql://<TIDB_HOST>:4000/campus_remarket?sslMode=VERIFY_IDENTITY&enabledTLSProtocols=TLSv1.2,TLSv1.3&connectionTimeZone=%2B09:00&forceConnectionTimeZoneToSession=true`

---

## 4. 3단계: 배포 검증 체크리스트

1. **헬스체크 확인**: 브라우저에서 `https://<서비스명>.onrender.com/api/health` 접속 → 아래 JSON이 `200 OK`로 응답되면 앱 + TiDB 연동 성공입니다.
   ```json
   {"status":"UP","database":"UP"}
   ```
2. **시연 계정 로그인 확인** *(공통 비밀번호: `campus1234!`)*:
   - 인하대 학생: `20261234` (메인 마켓·공강 매칭·주변가게 AI 리뷰 요약·매너온도·달력 확인)
   - 인천대 학생: `20262001` (인하대 글 0건 · 송도 캠퍼스 데이터 완전 격리 확인)
   - 사장님: `owner_italy` (영업상태 1클릭 전환 → 15초 내 학생 화면 자동 반영)
   - 관리자: `admin1` (대시보드·가게 승인·학교/업종 관리)

---

## 5. 로컬에서 TiDB Cloud 사전 연결 테스트 (선택)

Render에 올리기 전에 내 PC에서 TiDB Cloud 접속과 스키마 초기화를 먼저 확인하려면 PowerShell에서 아래처럼 실행합니다.

```powershell
$env:SPRING_PROFILES_ACTIVE = 'render'
$env:TIDB_HOST = 'gateway01.ap-southeast-1.prod.aws.tidbcloud.com'
$env:TIDB_PORT = '4000'
$env:TIDB_DATABASE = 'campus_remarket'
$env:CAMPUS_DB_USER = '<TiDB 사용자명>'
$env:CAMPUS_DB_PASSWORD = [Net.NetworkCredential]::new('', (Read-Host 'TiDB 비밀번호' -AsSecureString)).Password
$env:CAMPUS_PRESENTATION_SEED = 'true'
.\gradlew.bat bootRun
```

실행 후 `http://localhost:8080/api/health`에서 `{"status":"UP","database":"UP"}`을 확인합니다. *(로컬 테스트는 HTTP이므로 `hosted` 프로파일을 빼고 `render`만 활성화해야 세션 쿠키가 정상 동작합니다.)*

---

## 6. 무료 티어 운영 시 유의사항 및 트러블슈팅

### 알아둘 제약 사항
- **15분 유휴 슬립 (Cold Start)**: Render Free 티어는 15분간 요청이 없으면 인스턴스가 절전되며, 다음 첫 요청 시 기동에 약 30~60초 걸립니다. **포트폴리오 시연·면접 2분 전에 `/api/health`를 한 번 열어 깨워 두세요.**
- **업로드 사진 휘발성**: Render Free 티어는 영구 디스크를 지원하지 않습니다. 기본 시연 상품·가게·학교 사진은 JAR 내부 정적 리소스라 슬립·재배포 후에도 항상 유지되지만, 사용자가 새로 업로드한 사진은 컨테이너 재시작 시 초기화됩니다.
- **512MB RAM 보호**: `render.yaml`의 `JAVA_TOOL_OPTIONS`(`-Xmx224m`, `UseSerialGC`)과 `application-render.properties`의 Tomcat 스레드(32)·HikariCP 풀(5) 제한을 제거하면 OOM(Exit 137)이 발생할 수 있으므로 기본값을 유지하세요.
- **선택 외부 API**: `GEMINI_API_KEY` / `OPENAI_API_KEY`를 넣지 않아도 가게 리뷰 요약은 로컬 규칙 분석기로 자동 동작합니다. 필요할 때만 Render → **Environment** 탭에서 추가하세요.

### 오류별 빠른 진단

| 증상 / 로그 | 원인 | 해결 방법 |
| --- | --- | --- |
| `Exit status 137` / `Out of memory` | 512MB 컨테이너 메모리 초과 | `JAVA_TOOL_OPTIONS`에 `-Xmx224m -XX:+UseSerialGC` 적용 여부와 `SPRING_PROFILES_ACTIVE=hosted,render` 확인 |
| `SSLHandshakeException` / `Connections using insecure transport are prohibited` | TiDB 필수 TLS 미적용 | `SPRING_PROFILES_ACTIVE=hosted,render` 확인 또는 `CAMPUS_DB_URL`에 `sslMode=VERIFY_IDENTITY&enabledTLSProtocols=TLSv1.2,TLSv1.3` 포함 |
| `Communications link failure` / `Broken pipe` | TiDB Serverless 유휴 연결 종료 | `render` 프로파일 활성 여부 확인 (`hikari.max-lifetime=240000`, `keepalive-time=60000`) |
| 로그인 후 새로고침 시 세션 풀림 | 프록시 HTTPS 헤더 미인식 | `render` 프로파일의 `server.forward-headers-strategy=framework` 적용 여부 및 `https://` 접속 확인 |
| `Access denied for user` | TiDB 계정/비밀번호 오타 | TiDB 콘솔의 prefix가 포함된 전체 User명(`xxxx.root`)과 비밀번호 재확인 |
