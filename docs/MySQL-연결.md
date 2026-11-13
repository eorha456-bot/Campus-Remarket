# 별도 MySQL 서버 연결 절차

이 문서는 MyBatis 통일 이후의 연결 계획이다. 외부 서버 생성·접속·계정 발급·테이블 초기화는 아직 실행하지 않았다. 실제 서버와 대상 DB를 확인하고 사용자 동의를 받은 뒤 진행한다.

## 1. 서버에서 받을 정보

| 항목 | 예시와 확인 내용 |
| --- | --- |
| 서버 주소 | `db.example.com` 또는 서버 IP. 다른 PC의 DB에는 `localhost`를 쓰지 않는다. |
| 포트 | 기본 3306. 서버 운영자가 지정한 포트가 우선이다. |
| DB 이름 | `campus_remarket`. 첫 연결은 이 프로젝트 전용 빈 DB를 사용한다. |
| 사용자명 | 프로젝트 전용 계정. 아래 SQL에서는 `campus_app`이다. |
| 비밀번호 | IntelliJ 실행 구성에 직접 입력한다. 소스나 문서에 기록하지 않는다. |
| 네트워크 | 이 PC의 접속을 허용할 IP, VPN 또는 SSH 터널 필요 여부 |
| TLS | 서버가 안내한 SSL 모드·인증서·인증서에 등록된 호스트 이름 |

이 프로젝트의 SQL과 Docker 예시는 MySQL 8.4를 기준으로 작성했다. 실제 서버 버전도 먼저 확인한다. MyBatis는 Java에서 SQL을 실행하는 방식이고, MySQL은 연결할 DB 서버이므로 둘을 함께 사용한다. MySQL JDBC 드라이버는 이미 Gradle에 포함되어 있다.

## 2. DB와 계정 준비

서버 관리자가 DB와 계정을 이미 발급했다면 그 정보를 사용한다. 새로 준비할 경우 아래는 **관리자에게 요청할 예시**다. `접속_PC의_IP`는 MySQL이 실제로 보는 클라이언트 주소로 바꾼다. 클라우드 DB라면 해당 서비스의 DB·사용자·접속 IP 설정 화면을 이용할 수 있다.

```sql
CREATE DATABASE campus_remarket CHARACTER SET utf8mb4 COLLATE utf8mb4_bin;
CREATE USER 'campus_app'@'접속_PC의_IP' IDENTIFIED BY RANDOM PASSWORD;
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, REFERENCES,
      CREATE VIEW, SHOW VIEW, DROP
ON campus_remarket.* TO 'campus_app'@'접속_PC의_IP';
```

두 번째 문장의 결과에서 생성된 비밀번호를 받는다. 별도 PC에서 접속할 계정은 `'사용자'@'localhost'`만 만들어서는 접속할 수 없다. MySQL 계정에는 사용자명과 접속 호스트가 함께 포함된다. [MySQL 계정 생성 문서](https://dev.mysql.com/doc/refman/8.4/en/create-user.html)

현재 앱은 시작 시 테이블 준비와 `CREATE OR REPLACE VIEW`를 실행한다. 따라서 데이터 조회·변경 권한 외에 스키마 준비 권한도 필요하며, 뷰 교체에는 `CREATE VIEW`와 `DROP` 권한이 필요하다. 위 권한은 이 프로젝트 DB로 한정한다. [MySQL 뷰 생성 문서](https://dev.mysql.com/doc/refman/8.4/en/create-view.html)

운영자가 스키마를 별도로 관리하려면 최초 스키마와 기존 데이터 보정을 먼저 적용하고, 앱의 자동 초기화 정책까지 별도로 정해야 한다. 지금은 실행만을 위해 `spring.sql.init.mode`를 임의로 끄지 않는다.

## 3. 네트워크와 계정 접속 확인

동의 후 이 PC에서 서버 주소·포트까지 접속 가능한지 확인한다. 서버 방화벽·클라우드 허용 IP·MySQL 수신 주소와 계정의 접속 호스트가 모두 맞아야 한다. VPN·터널이 필요한 서버는 해당 경로를 먼저 준비한다.

MySQL 클라이언트로 접속한 뒤 다음 조회로 서버·계정·DB를 확인한다.

```sql
SELECT VERSION(), DATABASE(), CURRENT_USER();
```

이 단계의 조회가 성공해도 앱의 스키마 생성 권한까지 확인된 것은 아니다. 앱을 실행하기 전에 초기화 대상 DB가 맞는지 확인한다.

## 4. IntelliJ 실행 구성 설정

**Run → Edit Configurations → CampusApplication → Modify options → Environment variables**에서 다음 세 값을 설정한다. IntelliJ 버전에 따라 Environment variables 항목이 처음부터 보일 수도 있다.

```text
CAMPUS_DB_URL=jdbc:mysql://db.example.com:3306/campus_remarket?connectionTimeZone=%2B09:00&forceConnectionTimeZoneToSession=true&sslMode=VERIFY_IDENTITY
CAMPUS_DB_USER=campus_app
CAMPUS_DB_PASSWORD=발급받은비밀번호
```

주소·포트·DB 이름·사용자명을 실제 값으로 바꾼다. 위 URL의 `VERIFY_IDENTITY`는 TLS 인증서와 서버 호스트 이름을 검증한다. 사설 인증서를 쓰는 서버는 운영자가 제공한 CA를 Java 신뢰 저장소에 등록하는 설정이 추가로 필요할 수 있다. TLS 설정은 서버의 접속 안내에 맞춘다. [Connector/J 서버 인증 문서](https://dev.mysql.com/doc/connector-j/en/connector-j-server-authentication.html)

Gradle JVM과 애플리케이션 JRE는 Temurin 25를 사용한다. MySQL 실행은 **CampusApplication**을 선택한다. **Campus Demo**는 테스트용 H2 시연이므로 외부 MySQL 검증에 사용하지 않는다. Docker Compose용 `.env`는 IntelliJ가 자동으로 읽지 않는다.

## 5. 승인된 DB에서 앱 시작과 영속성 확인

앱 시작 시 `schema.sql`, `calendar-schema.sql`, `reference-data.sql`이 실행된다. 새 테이블·뷰·학교·분류가 준비되며, 이전 버전의 알림 유일 키나 북마크가 있으면 시작 시 보정 작업도 수행된다. `CREATE TABLE IF NOT EXISTS`는 기존 테이블을 현재 구조로 자동 업그레이드하지 않는다. 기존 데이터가 있는 DB는 스키마와 백업을 확인한 후 적용 범위를 먼저 정한다.

로그에 `Started CampusApplication`이 출력되고 초기화 오류 없이 실행되는지 확인한다. 이후 사용자 동의 범위에서 테스트 회원·상품을 등록하고 앱을 재시작해 자료가 남는지 확인한다. 기본 화면은 `http://localhost:8080/sales/selectAll`이다. 새 MySQL DB에는 H2 시연 계정이 자동으로 생기지 않으므로 학생·사장은 회원가입으로, 첫 관리자는 README의 별도 발급 절차로 준비한다. 실제 이메일 인증에는 SMTP 설정도 필요하다.

## 오류를 구분하는 기준

| 오류 | 먼저 확인할 것 |
| --- | --- |
| `Connection refused`, 연결 시간 초과 | 주소·포트·서버 실행·방화벽·허용 IP·VPN 경로 |
| `Access denied` | 사용자명·비밀번호와 해당 계정의 접속 호스트 |
| `Unknown database` | DB 이름·DB 생성 여부 |
| 인증서·호스트 이름 검증 실패 | 서버 DNS 이름, TLS 인증서, CA 신뢰 설정 |
| `CREATE`, `DROP`, `ALTER` 등의 권한 오류 | 현재 시작 시 초기화 SQL에 필요한 권한 |
| 열·테이블이 없거나 제약 조건 불일치 | 기존 DB 스키마와 이 프로젝트의 SQL 차이 |
