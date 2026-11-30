# React 통합 SPA 실행과 REST API

## 무엇이 구현되어 있나요?

`frontend/` React 19 SPA가 캠퍼스 리마켓의 **전체 13개 화면**을 제공합니다. 화면의 API 함수(`frontend/src/api/`)가 Spring Boot에 HTTP 요청을 보내면, 기존 Controller → Service → MyBatis DAO/Mapper → DB 흐름으로 처리한 결과가 JSON으로 돌아옵니다. 운영 DB는 MySQL이며 별도 Node.js API 서버는 두지 않습니다. Node.js는 React 개발 서버·빌드·테스트 실행에만 사용합니다.

- **학생 화면**: 중고거래(`/`), 상품 상세/등록/수정, 학교 일정(`/calendar`), 커뮤니티(`/community`), 주변 가게(`/shops`), 거래·알림(`/trades`), 프로필(`/profile`), 계정 설정(`/mypage`)
- **인증 화면**: 로그인·계정 복구(`/login`), 학생·사장 회원가입(`/signup`)
- **포털 화면**: 사장·매니저 센터(`/owner`, `pages/owner/` 탭 분리), 관리자 센터(`/admin`, `pages/admin/` 탭 분리)
- **안정성·성능**: 최상위 `ErrorBoundary`, `React.lazy`/`Suspense` 라우트 코드 스플리팅, CSRF 이중 헤더 자동 주입, 멱등성 키(`Idempotency-Key`) 적용
- **호환성**: 루트(`/`) 접속 시 `/react/index.html#/`로 리다이렉트되며, 기존 HTML 화면(`/sales/selectAll`, `/owner/`, `/admin/`)도 그대로 접근할 수 있습니다.

## 전체 프로젝트 실행

JDK 25와 Node.js 24+(npm 포함)를 설치합니다. IntelliJ의 Gradle JVM도 JDK 25로 지정합니다. `node --version`, `npm --version`, `java --version`으로 확인할 수 있습니다.

프로젝트 최상위 폴더에서 실행합니다.

```powershell
.\gradlew.bat demo
```

- React 통합 화면: http://127.0.0.1:8091/ (자동으로 `/react/index.html#/` 이동)
- 기존 학생 HTML 화면: http://127.0.0.1:8091/sales/selectAll
- 시연 계정과 로그인 절차: [실행과 시연](실행과-시연.md)

`demo`는 테스트 전용 H2와 예시 계정을 사용합니다. 일반 실행과 기존 MySQL 데이터에는 영향을 주지 않습니다.

MySQL을 연결한 일반 실행은 기존 환경변수를 설정하고 `.\gradlew.bat bootRun`을 사용합니다. 기본 포트에서는 http://localhost:8080/ 에서 열립니다.

Gradle은 `npm ci` → `npm run build` → 결과물 복사를 순서대로 실행합니다. `bootJar`로 생성한 실행 JAR에도 React의 HTML·JavaScript·CSS가 포함됩니다. 빌드에 사용한 Node.js와 npm은 JAR 실행 서버에는 필요하지 않습니다.

## React 화면을 수정하면서 실행

터미널 1에서 Spring Boot를 켭니다.

```powershell
.\gradlew.bat demo
```

터미널 2에서 React 개발 서버를 켭니다.

```powershell
cd frontend
npm ci
npm run dev
```

Vite가 출력한 `/react/` 주소를 사용합니다. 기본 프록시 대상은 `http://127.0.0.1:8091`입니다. 일반 MySQL 서버를 8080번 포트에서 실행했다면 React 터미널에서 아래처럼 대상을 지정합니다.

```powershell
$env:CAMPUS_BACKEND_URL = 'http://127.0.0.1:8080'
npm run dev
```

로그인과 API 요청은 프록시를 통해 같은 Spring Boot 서버로 전달되어야 합니다. 개발 중 브라우저 주소의 `localhost`와 `127.0.0.1`을 섞으면 로그인 쿠키가 공유되지 않을 수 있습니다.

## 폴더 구조

- `frontend/src/App.jsx`: 전역 세션·네비게이션·미읽음 알림 배지·`ErrorBoundary`·`React.lazy` 라우팅
- `frontend/src/api/`: 도메인별 REST API 클라이언트 (`client.js`, `auth.js`, `products.js`, `trades.js`, `boards.js`, `shops.js`, `social.js`, `events.js`, `portal.js`)
- `frontend/src/components/`: 공용 UI (`ErrorBoundary.jsx`, `Feedback.jsx`, `ProductImage.jsx`, `EngagementBar.jsx`)
- `frontend/src/pages/`: 학생/인증 화면 및 모듈화된 포털 (`pages/owner/`, `pages/admin/`)
- `e2e/`: 로컬 Chrome/Edge 기반 Playwright E2E 브라우저 시나리오 테스트 (`npm --prefix e2e test`)

## Git과 Docker

`frontend/src`, `package.json`, `package-lock.json`, `index.html`, `vite.config.js`를 Git에 포함합니다. `frontend/node_modules`, `frontend/dist`, `e2e/node_modules`는 Git에서 제외합니다. DB 비밀번호는 프런트 소스나 Vite 환경변수에 넣지 않고 기존 서버 환경변수로만 설정합니다.

기존 `docker compose up --build -d` 명령을 그대로 사용할 수 있습니다. Dockerfile은 Node 빌드 단계에서 React를 만들고 Java 빌드 단계에서 JAR에 포함합니다. 마지막 실행 이미지에는 Java 앱과 React 정적 결과물만 들어갑니다.

### 별도 npm 경로를 사용해야 할 때

기본적으로 PATH의 `npm`을 사용합니다. 별도 위치의 npm이 필요할 때는 아래처럼 실행합니다.

```powershell
.\gradlew.bat '-PnpmExecutable=C:\도구\nodejs\npm.cmd' demo
```

`-PfrontendPrebuilt=true`는 Docker처럼 미리 검증한 `frontend/dist`가 있을 때만 사용하는 빌드 옵션입니다. 결과물에 `index.html`이 없으면 JAR 빌드도 실패하도록 되어 있습니다.

## 검증 범위

- 전체 빌드 및 단위·통합 테스트: `.\gradlew.bat clean check bootJar` (프론트 API 단위 테스트 + Vite 프로덕션 빌드 + 백엔드 121개 테스트 + 실행 JAR 생성)
- 실제 브라우저 E2E 시나리오: `.\gradlew.bat demo` 실행 상태에서 `npm --prefix e2e test` 실행 (학생·사장·관리자 핵심 흐름 검증)
- 실제 외부 MySQL 및 SMTP 서버 연결은 접속 정보 설정 후 대상 환경에서 별도 확인이 필요합니다.
