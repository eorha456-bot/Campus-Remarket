# React 화면 실행과 REST API

## 무엇을 추가했나요?

React는 사용자에게 상품과 학교 행사 화면을 보여 줍니다. 화면의 API 함수가 Spring Boot에 HTTP 요청을 보내면, 기존 Controller → Service → MyBatis DAO/Mapper → DB 흐름으로 처리한 결과가 JSON으로 돌아옵니다. 운영 DB는 MySQL이며 별도 Node.js API 서버는 추가하지 않았습니다. Node.js는 React 개발 서버와 빌드 도구를 실행할 때 사용합니다.

기존 학생·사장·관리자 화면은 그대로 사용할 수 있습니다. React 화면은 `/react/index.html#/`에서 열고, 로그인은 기존 회원 계정과 세션을 이용합니다.

## 전체 프로젝트 실행

JDK 25와 Node.js 24(npm 포함)를 설치합니다. IntelliJ의 Gradle JVM도 JDK 25로 지정합니다. `node --version`, `npm --version`, `java --version`으로 확인할 수 있습니다.

프로젝트 최상위 폴더에서 실행합니다.

```powershell
.\gradlew.bat demo
```

- React 화면: http://127.0.0.1:8091/react/index.html#/
- 기존 학생 화면: http://127.0.0.1:8091/sales/selectAll
- 시연 계정과 로그인 절차: [실행과 시연](실행과-시연.md)

`demo`는 테스트 전용 H2와 예시 계정을 사용합니다. 일반 실행과 기존 MySQL 데이터에는 영향을 주지 않습니다.

MySQL을 연결한 일반 실행은 기존 환경변수를 설정하고 `.\gradlew.bat bootRun`을 사용합니다. 기본 포트에서는 http://localhost:8080/react/index.html#/ 에서 열립니다.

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

## 참고한 수업 구조

| `13students` 역할 | 캠퍼스 리마켓에 적용한 역할 |
| --- | --- |
| 학생 목록 컴포넌트 | 상품 목록 화면 |
| 학생 등록 컴포넌트 | 상품·학교 행사 등록 화면 |
| `src/api/students.js` | `frontend/src/api/`의 서버 요청 코드 |
| `App.jsx`의 라우팅 | React 화면 사이 이동 |

상품 목록은 `GET /api/products`, 상품 등록은 `POST /api/products`, 수정은 `PUT /api/products/{id}`, 삭제는 `DELETE /api/products/{id}`를 사용합니다. 학교 행사 조회·등록은 `/api/campus/events`의 GET·POST 요청을 사용합니다. 학교 행사 등록에는 로그인한 학생과 보안 토큰 검증이 적용됩니다.

## Git과 Docker

`frontend/src`, `package.json`, `package-lock.json`, `index.html`, `vite.config.js`를 Git에 포함합니다. `frontend/node_modules`와 `frontend/dist`는 설치·빌드 때 다시 생성하므로 Git에서 제외합니다. DB 비밀번호는 프런트 소스나 Vite 환경변수에 넣지 않고 기존 서버 환경변수로만 설정합니다.

기존 `docker compose up --build -d` 명령을 그대로 사용할 수 있습니다. Dockerfile은 Node 빌드 단계에서 React를 만들고 Java 빌드 단계에서 JAR에 포함합니다. 마지막 실행 이미지에는 Java 앱과 React 정적 결과물만 들어갑니다.

### 별도 npm 경로를 사용해야 할 때

기본적으로 PATH의 `npm`을 사용합니다. 별도 위치의 npm이 필요할 때는 아래처럼 실행합니다.

```powershell
.\gradlew.bat '-PnpmExecutable=C:\도구\nodejs\npm.cmd' demo
```

`-PfrontendPrebuilt=true`는 Docker처럼 미리 검증한 `frontend/dist`가 있을 때만 사용하는 빌드 옵션입니다. 결과물에 `index.html`이 없으면 JAR 빌드도 실패하도록 되어 있습니다.

## 이번 변경의 검증 범위

React 빌드와 실행 JAR의 정적 파일 포함을 확인했습니다. 이 PC에서는 원본의 한글·공백 경로에서 Gradle 테스트 실행기가 `ClassNotFoundException`을 일으켜, 동일하게 컴파일된 클래스와 리소스를 영문 경로의 빌드 폴더에 복사해 검증했습니다. `ReactAssetsTests` 2개와 React API 테스트 8개가 통과했습니다. HTTP 검증에는 테스트 전용 H2를 사용했고, 실제 운영 MySQL 연결은 이번 변경에서 별도로 테스트하지 않았습니다.
