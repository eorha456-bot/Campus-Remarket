package com.campus.remarket.member.model;


import java.time.LocalDateTime;

/**
 * member 테이블의 회원 도메인 객체. 학생·사장·매니저·관리자별 생성 규칙과 계정 키, 소속 학교, 탈퇴 상태를 보관한다.
 */
public class Member {
    private Long id; // 회원 번호: 상품 판매자·게시글 작성자 등은 이 번호로 연결
    private String loginId; // 학생 = 학번, 사장·매니저·관리자 = 직접 정한 아이디
    private String accountKey; // 학생 "학교번호:학번"(예: 1:20261234), 그 외 "staff:아이디"(예: staff:owner1)
    private String password; // BCrypt로 암호화된 값 (원래 비밀번호는 저장하지 않음)
    private String name; // 이름 (사장은 대표자명)
    private String email; // 이메일 (중복 금지). 매니저는 없어서 null 허용
    private String phone; // 전화번호. 매니저는 없음
    private Role role; // 회원 종류
    private StudentStatus studentStatus; // 재학/졸업 (학생만)
    private School school; // 학생·사장의 소속 학교. 매니저는 사장의 학교를 사용
    private String businessNo; // 사장만: 123-45-67890 모양으로 저장, 나머지는 null
    private Long ownerId; // 매니저만: 나를 등록한 사장의 회원 번호, 나머지는 null

    private Long shopId; // 사장 가입 시 생성한 가게 번호
    private LocalDateTime createdAt; // 가입(등록) 시각
    private boolean withdrawn;
    private long credentialsVersion;

    protected Member() {
    } // MyBatis 결과 매핑용 기본 생성자

    private Member(
            String loginId,
            String password,
            String name,
            String email,
            String phone,
            Role role) { // 공통 부분만
        this.loginId = loginId;
        this.password = password;
        this.name = name;
        this.email = email;
        this.phone = phone;
        this.role = role;
        this.accountKey = accountKey(null, loginId); // 기본은 "staff:아이디" (학생은 아래 student()에서 다시 정함)
        this.createdAt = LocalDateTime.now();
    }

    // ===================== 종류별로 만드는 메서드 (role을 밖에서 마음대로 못 정하게) =====================

    /**
     * 학생: 회원가입 화면에서 "일반회원"
     */
    public static Member student(
            String studentNo,
            String encodedPassword,
            String name,
            String email,
            String phone,
            StudentStatus status,
            School school) {
        Member m = new Member(studentNo, encodedPassword, name, email, phone, Role.STUDENT);
        m.studentStatus = status;
        m.school = school;
        m.accountKey = accountKey(school.getId(), studentNo); // 학생은 "학교번호:학번"
        return m;
    }

    /**
     * 사장: 회원가입 화면에서 "사장님"
     */
    public static Member owner(
            String loginId,
            String encodedPassword,
            String name,
            String email,
            String phone,
            String businessNo) {
        Member m = new Member(loginId, encodedPassword, name, email, phone, Role.OWNER);
        m.businessNo = businessNo;
        return m;
    }

    /**
     * 매니저: 로그인한 사장이 등록 (이름·아이디·비밀번호만)
     */
    public static Member manager(
            String loginId, String encodedPassword, String name, Long ownerId) {
        Member m =
                new Member(loginId, encodedPassword, name, null, null, Role.MANAGER); // 이메일·전화 없음
        m.ownerId = ownerId; // 어느 사장의 매니저인지
        return m;
    }

    /**
     * 운영 담당자가 발급하는 관리자 계정.
     */
    public static Member admin(String loginId, String encodedPassword, String name, String email) {
        return new Member(loginId, encodedPassword, name, email, null, Role.ADMIN);
    }

    /**
     * 로그인·중복 검사에 쓰는 합친 글자. 가입 때와 로그인 때 같은 규칙을 쓰려고 한 곳에 둠. 학생: "학교번호:학번", 그 외(사장·매니저·관리자):
     * "staff:아이디"
     */
    public static String accountKey(Long schoolId, String loginId) {
        return (schoolId == null ? "staff" : schoolId.toString()) + ":" + loginId;
    }

    // ===================== 권한 확인 =====================
    public boolean isAdmin() {

        return role == Role.ADMIN;
    } // 슈퍼계정(운영자)인지

    public boolean isStudent() {
        return role == Role.STUDENT;
    } // 일반 학생인지

    public boolean isOwner() {
        return role == Role.OWNER;
    } // 사장인지

    public boolean isManager() {
        return role == Role.MANAGER;
    } // 매니저인지

    /**
     * 사장 가입 때 만든 가게 번호를 기록 (setter 대신 이름 있는 메서드)
     */
    public void linkShop(Long shopId) {
        this.shopId = shopId; // 처음부터 만들어 둔 shopId 칸을 드디어 사용 (서비스에서 DAO로 명시적으로 저장)
    }

    public void chooseSchool(School school) {
        this.school = school;
    }

    public void changePassword(String encoded) {
        this.password = encoded;
        this.credentialsVersion++;
    }

    /**
     * Used only by the explicit demonstration-data migration; member identity stays unchanged.
     */
    public void renameDemoStudent(String studentNo, String displayName) {
        if (!isStudent() || school == null || !studentNo.matches("[0-9]{8}"))
            throw new IllegalArgumentException("시연 학생 정보를 확인하세요.");
        this.loginId = studentNo;
        this.accountKey = accountKey(school.getId(), studentNo);
        this.name = displayName;
    }

    public void changePhone(String phone) {
        this.phone = phone;
    } // 마이페이지: 전화번호 수정 (트랜잭션 안에서 값만 바꾸면 DAO의 save 호출로 저장)

    public void changeStudentStatus(StudentStatus status) {
        this.studentStatus = status;
    } // 계정 설정: 재학/졸업 변경

    public void changeName(String name) {
        this.name = name;
    } // 계정 설정: 닉네임(이름) 수정

    public void withdraw() { // 계정 설정: 회원 탈퇴 (행을 지우지 않고 개인정보만 비움)
        this.withdrawn = true; // 로그인 막는 표시
        this.name = "탈퇴한 회원"; // 게시글·판매글에는 이 이름으로 남음
        this.phone = null; // 연락처 삭제
        this.email = null; // 이메일 삭제 (같은 이메일로 새로 가입 가능)
        this.credentialsVersion++;
    }

    public boolean isWithdrawn() {
        return withdrawn;
    }

    public long getCredentialsVersion() {
        return credentialsVersion;
    }

    public Long getId() {
        return id;
    }

    public String getLoginId() {
        return loginId;
    }

    public String getAccountKey() {
        return accountKey;
    }

    public String getPassword() {
        return password;
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }

    public String getPhone() {
        return phone;
    }

    public Role getRole() {
        return role;
    }

    public StudentStatus getStudentStatus() {
        return studentStatus;
    }

    public School getSchool() {
        return school;
    }

    public String getBusinessNo() {
        return businessNo;
    }

    public Long getOwnerId() {
        return ownerId;
    }

    public Long getShopId() {
        return shopId;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
