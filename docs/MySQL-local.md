# 이 PC의 프로젝트 전용 MySQL

기존 MySQL 8.4 실행 파일을 사용하며 다른 MySQL의 데이터와 설정은 변경하지 않습니다.

- 주소: `127.0.0.1`, 포트: `3307`
- DB: `campus_remarket`, 앱 계정: `campus`
- 데이터·서버 설정·관리자 접속 설정: `storage/mysql-local/`
- 앱 접속 정보: `config/local.properties`

두 폴더의 로컬 설정과 DB 파일은 Git에서 제외합니다. 비밀번호는 자동 생성되며 공유하지 마세요. DB 자료는 프로젝트 폴더 아래에 남으므로 해당 폴더를 삭제하면 안 됩니다.

## 실행

프로젝트 루트에서 `실행하기.cmd`를 실행하면 DB를 시작한 뒤 앱을 실행합니다. JDK 25가 필요합니다.

IntelliJ에서 `CampusApplication`을 실행할 때는 먼저 다음 명령으로 DB를 시작합니다. 실행 구성의 Working directory는 프로젝트 루트로 지정하세요. 앱이 `config/local.properties`를 자동으로 읽습니다.

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\start-local-mysql.ps1
```

학생 화면: http://localhost:8080/sales/selectAll

새 DB에는 시연 계정이 없습니다. 회원가입의 이메일 인증에는 별도의 SMTP 설정이 필요합니다.

## 종료

앱은 실행 창에서 Ctrl+C 또는 IntelliJ의 정지 버튼으로 종료합니다. DB는 아래 명령으로 별도 종료합니다.

```powershell
& 'C:\Program Files\MySQL\MySQL Server 8.4\bin\mysqladmin.exe' "--defaults-file=$((Get-Location).Path)\storage\mysql-local\admin.ini" shutdown
```

DB는 Windows 서비스로 등록하지 않았으므로 PC를 다시 켜면 실행 도구로 시작해야 합니다. 이 설정은 이 PC의 개발용이며 외부 배포에 사용하지 않습니다.
