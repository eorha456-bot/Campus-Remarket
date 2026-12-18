package com.campus.remarket.config;

import com.campus.remarket.board.dao.BoardDao;
import com.campus.remarket.board.dto.BoardCommentDto;
import com.campus.remarket.board.dto.BoardDto;
import com.campus.remarket.campus.dao.CampusEventDao;
import com.campus.remarket.campus.dto.StudentEvent;
import com.campus.remarket.market.dao.SalesDao;
import com.campus.remarket.market.dto.SalesDto;
import com.campus.remarket.member.dao.MemberDao;
import com.campus.remarket.member.dao.SchoolDao;
import com.campus.remarket.member.model.Member;
import com.campus.remarket.member.model.School;
import com.campus.remarket.member.model.StudentStatus;
import com.campus.remarket.member.service.StudentMemberLink;
import com.campus.remarket.shop.dao.ShopDao;
import com.campus.remarket.shop.dao.ShopReviewDao;
import com.campus.remarket.shop.dto.ShopDto;
import com.campus.remarket.shop.dto.ShopReviewDto;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

/**
 * 클라우드(Render 등) 발표·시연 전용 1회성 데이터 시드.
 *
 * <p>기본값은 비활성(false)이며, 환경변수 {@code CAMPUS_PRESENTATION_SEED=true}를 명시한 경우에만
 * 최초 1회 실행된다. {@code catalog_meta} 마커를 남겨 재시작·재배포 시 중복 투입이나 기존 데이터 덮어쓰기를 막는다.
 */
@Component
@ConditionalOnProperty(name = "campus.presentation-seed.enabled", havingValue = "true")
public class PresentationDemoSeed {
    private static final Logger log = LoggerFactory.getLogger(PresentationDemoSeed.class);
    static final String MARKER = "presentation-seed-v1";
    static final String INU_MARKER = "presentation-seed-inu-v1";
    static final String SHOP_BADGE_MARKER = "presentation-seed-shop-badges-v1";

    private final JdbcTemplate db;
    private final SchoolDao schools;
    private final MemberDao members;
    private final StudentMemberLink studentLinks;
    private final SalesDao sales;
    private final ShopDao shops;
    private final ShopReviewDao shopReviews;
    private final BoardDao boards;
    private final CampusEventDao events;
    private final PasswordEncoder passwords;
    private final TransactionTemplate transaction;
    private final String defaultPassword;

    public PresentationDemoSeed(
            JdbcTemplate db,
            SchoolDao schools,
            MemberDao members,
            StudentMemberLink studentLinks,
            SalesDao sales,
            ShopDao shops,
            ShopReviewDao shopReviews,
            BoardDao boards,
            CampusEventDao events,
            PasswordEncoder passwords,
            TransactionTemplate transaction,
            @Value("${campus.presentation-seed.password:campus1234!}") String defaultPassword) {
        this.db = db;
        this.schools = schools;
        this.members = members;
        this.studentLinks = studentLinks;
        this.sales = sales;
        this.shops = shops;
        this.shopReviews = shopReviews;
        this.boards = boards;
        this.events = events;
        this.passwords = passwords;
        this.transaction = transaction;
        this.defaultPassword =
                (defaultPassword == null || defaultPassword.isBlank())
                        ? "campus1234!"
                        : defaultPassword;
    }

    @EventListener(ApplicationReadyEvent.class)
    @Order(500)
    public void onReady() {
        seedOnce();
    }

    public boolean seedOnce() {
        boolean baseSeeded = seedBaseOnce();
        boolean inuSeeded = seedInuOnce();
        boolean shopBadgesSynced = seedShopBadgesOnce();
        return baseSeeded || inuSeeded || shopBadgesSynced;
    }

    private boolean seedShopBadgesOnce() {
        Boolean synced =
                transaction.execute(
                        status -> {
                            Integer existingMarker =
                                    db.queryForObject(
                                            "SELECT COUNT(*) FROM catalog_meta WHERE name=?",
                                            Integer.class,
                                            SHOP_BADGE_MARKER);
                            if (existingMarker != null && existingMarker > 0) {
                                return false;
                            }

                            School inha =
                                    schools.findByCampusCode("INHA")
                                            .or(() -> schools.findByName("인하대학교"))
                                            .orElse(null);
                            if (inha == null) {
                                return false;
                            }

                            String updateSql =
                                    "UPDATE shops SET status=?, availablespace=?, specialevent=?, checked=TRUE "
                                            + "WHERE school_id=? AND shopname=?";
                            db.update(
                                    updateSql,
                                    "영업중",
                                    "여유 (12석)",
                                    "학생증 제시 시 라면사리 1개 무료",
                                    inha.getId(),
                                    "이태리부대찌개 인하대역점");
                            db.update(
                                    updateSql,
                                    "혼잡",
                                    "대기 2팀",
                                    "학생 테이블 음료 1캔 서비스",
                                    inha.getId(),
                                    "고수찜닭 본점");
                            db.update(
                                    updateSql,
                                    "영업종료",
                                    "금일 마감",
                                    "재료 소진으로 오늘 영업 마감",
                                    inha.getId(),
                                    "양궈푸마라탕 인하대점");
                            db.update(
                                    updateSql,
                                    "휴무",
                                    "정기 휴무",
                                    "매주 일요일 정기 휴무 안내",
                                    inha.getId(),
                                    "멘지");

                            db.update("INSERT INTO catalog_meta(name) VALUES(?)", SHOP_BADGE_MARKER);
                            log.info(
                                    "Presentation shop 4-color status badges synced (marker={}).",
                                    SHOP_BADGE_MARKER);
                            return true;
                        });
        return Boolean.TRUE.equals(synced);
    }

    private boolean seedBaseOnce() {
        Boolean seeded =
                transaction.execute(
                        status -> {
                            Integer existingMarker =
                                    db.queryForObject(
                                            "SELECT COUNT(*) FROM catalog_meta WHERE name=?",
                                            Integer.class,
                                            MARKER);
                            if (existingMarker != null && existingMarker > 0) {
                                return false;
                            }

                            School inha =
                                    schools.findByCampusCode("INHA")
                                            .or(() -> schools.findByName("인하대학교"))
                                            .orElse(null);
                            if (inha == null) {
                                log.warn("Presentation seed skipped: default campus INHA not found.");
                                return false;
                            }
                            School inu =
                                    schools.findByCampusCode("INU")
                                            .or(() -> schools.findByName("인천대학교"))
                                            .orElse(null);

                            String encodedPw = passwords.encode(defaultPassword);

                            // 1. 시연 계정 (관리자, 학생, 사장, 매니저)
                            Member admin = ensureAdmin("admin1", "관리자1", "admin1@campus.local", encodedPw);
                            Member studentMain =
                                    ensureStudent(inha, "20261234", "김인하", "student1@inha.edu", encodedPw);
                            Member studentA =
                                    ensureStudent(inha, "20261231", "이민수", "student2@inha.edu", encodedPw);
                            Member studentB =
                                    ensureStudent(inha, "20261232", "박서연", "student3@inha.edu", encodedPw);
                            Member inuStudent =
                                    inu == null
                                            ? null
                                            : ensureStudent(
                                                    inu,
                                                    "20262001",
                                                    "정송도",
                                                    "student1@inu.ac.kr",
                                                    encodedPw);

                            Member ownerItaly =
                                    ensureOwner(
                                            inha,
                                            "owner_italy",
                                            "김사장",
                                            "owner_italy@campus.local",
                                            "010-2100-1001",
                                            "121-81-10001",
                                            encodedPw);
                            ensureManager("manager1", "매니저1", ownerItaly.getId(), encodedPw);

                            Member ownerGosu =
                                    ensureOwner(
                                            inha,
                                            "owner_gosu",
                                            "박사장",
                                            "owner_gosu@campus.local",
                                            "010-2100-1002",
                                            "121-81-10002",
                                            encodedPw);
                            Member ownerMala =
                                    ensureOwner(
                                            inha,
                                            "owner_mala",
                                            "최사장",
                                            "owner_mala@campus.local",
                                            "010-2100-1003",
                                            "121-81-10003",
                                            encodedPw);
                            Member ownerMenji =
                                    ensureOwner(
                                            inha,
                                            "owner_menji",
                                            "정사장",
                                            "owner_menji@campus.local",
                                            "010-2100-1004",
                                            "121-81-10004",
                                            encodedPw);

                            ensureBusinessCategory("음식점");

                            // 2. 주변 가게 (PPT S21 기준 4색 상태 배지: 영업중·혼잡·영업종료·휴무 4곳 모두 공개)
                            ShopDto italyShop =
                                    ensureShop(
                                            inha,
                                            ownerItaly,
                                            "이태리부대찌개 인하대역점",
                                            "인천 미추홀구 소성로 16 인하아리스타 1층 121호",
                                            "032-866-5525",
                                            "37.4474897",
                                            "126.6515439",
                                            "음식점",
                                            "부대찌개 · 부대전골 · 우삼겹부대찌개",
                                            "매일 11:00~21:00 (라스트오더 20:30)",
                                            "연중무휴",
                                            "학생증 제시 시 라면사리 1개 무료",
                                            "영업중",
                                            "여유 (12석)",
                                            true);

                            ShopDto gosuShop =
                                    ensureShop(
                                            inha,
                                            ownerGosu,
                                            "고수찜닭 본점",
                                            "인천 미추홀구 경인남길30번길 34 1층",
                                            "032-867-9982",
                                            "37.4518537",
                                            "126.6562930",
                                            "음식점",
                                            "순살찜닭 · 치즈찜닭 · 납작당면 추가",
                                            "매일 11:00~21:50",
                                            "연중무휴",
                                            "학생 테이블 음료 1캔 서비스",
                                            "혼잡",
                                            "대기 2팀",
                                            true);

                            ShopDto malaShop =
                                    ensureShop(
                                            inha,
                                            ownerMala,
                                            "양궈푸마라탕 인하대점",
                                            "인천 미추홀구 경인남길30번길 70 1층",
                                            "0507-1493-9026",
                                            "37.4513726",
                                            "126.6581712",
                                            "음식점",
                                            "마라탕 · 마라샹궈 · 꿔바로우",
                                            "일~금 12:00~22:00",
                                            "매주 토요일",
                                            "재료 소진으로 오늘 영업 마감",
                                            "영업종료",
                                            "금일 마감",
                                            true);

                            ensureShop(
                                    inha,
                                    ownerMenji,
                                    "멘지",
                                    "인천 미추홀구 인하로77번길 6-19 1층 102호",
                                    "032-865-7719",
                                    "37.4511000",
                                    "126.6568000",
                                    "음식점",
                                    "토리파이탄 라멘 · 차슈동",
                                    "매일 11:30~21:00",
                                    "매주 일요일",
                                    "매주 일요일 정기 휴무 안내",
                                    "휴무",
                                    "정기 휴무",
                                    true);

                            // 3. 가게 리뷰 시드 (AI 리뷰 요약 즉시 시연)
                            seedShopReviews(
                                    italyShop,
                                    List.of(
                                            new ReviewSample(
                                                    studentA,
                                                    5,
                                                    "가성비,양많음,재방문의사",
                                                    "부대찌개 양이 정말 푸짐하고 밥·라면사리 리필이 돼서 학생 가성비 최고예요!"),
                                            new ReviewSample(
                                                    studentB,
                                                    4,
                                                    "양많음,웨이팅있음",
                                                    "부대전골 국물이 얼큰하고 맛있어요. 점심 12시쯤 가면 웨이팅이 있어서 조금 일찍 가는 걸 추천합니다."),
                                            new ReviewSample(
                                                    studentMain,
                                                    5,
                                                    "가성비,친절함,학생할인",
                                                    "직원분들이 친절하고 회전율이 빨라서 공강 시간에 부대찌개 먹기 딱 좋아요.")));

                            seedShopReviews(
                                    gosuShop,
                                    List.of(
                                            new ReviewSample(
                                                    studentA,
                                                    5,
                                                    "양많음,재방문의사",
                                                    "순살찜닭에 납작당면 추가하면 둘이서 정말 배부르게 먹어요. 단짠 양념이 중독적입니다."),
                                            new ReviewSample(
                                                    studentB,
                                                    4,
                                                    "청결함,친절함",
                                                    "매장이 깔끔하고 치즈찜닭이 맛있어요. 저녁 피크 시간에는 조금 대기할 수 있어요."),
                                            new ReviewSample(
                                                    studentMain,
                                                    5,
                                                    "학생할인,친절함",
                                                    "학생 음료 서비스도 챙겨주시고 음식도 금방 나와서 자주 방문합니다.")));

                            seedShopReviews(
                                    malaShop,
                                    List.of(
                                            new ReviewSample(
                                                    studentA,
                                                    5,
                                                    "혼밥추천,청결함",
                                                    "재료가 신선하고 매장도 깨끗해서 혼밥하기 좋아요. 마라탕 1단계가 담백하고 딱 좋습니다."),
                                            new ReviewSample(
                                                    studentB,
                                                    4,
                                                    "가성비,웨이팅있음",
                                                    "마라샹궈랑 꿔바로우 조합이 맛있어요. 점심시간에는 줄 서서 기다릴 때가 있습니다.")));

                            // 4. 중고거래 상품 시드 (실제 번들 이미지 4종 + 1건 20% 타임할인)
                            SalesDto bookSale =
                                    seedSale(
                                            inha,
                                            studentA,
                                            "전공서적",
                                            "자료구조 & 알고리즘 전공서적",
                                            18000,
                                            32000,
                                            15000,
                                            "필기 거의 없는 깨끗한 상태입니다. 인하대 정문이나 정석학술정보관 앞에서 직거래 가능해요.",
                                            "인하대 정석학술정보관",
                                            "/preview/images/products/01-algorithm-books.jpg",
                                            "book");
                            if (bookSale != null && bookSale.getSelno() != null) {
                                sales.discountStart(bookSale.getSelno(), 20);
                            }

                            seedSale(
                                    inha,
                                    studentB,
                                    "조리·실습복",
                                    "조리 실습복 세트 · M 사이즈",
                                    25000,
                                    58000,
                                    22000,
                                    "한 학기만 착용하고 세탁 보관했습니다. 모자·앞치마까지 풀세트예요.",
                                            "인하대 학생회관",
                                            "/preview/images/products/02-chef-uniform-m.jpg",
                                            "shirt");

                            seedSale(
                                    inha,
                                    studentA,
                                    "제도·자격증",
                                    "실내건축산업기사 제도도구 세트",
                                    32000,
                                    75000,
                                    28000,
                                    "자격증 합격해서 정리합니다. 삼각자·템플릿·제도샤프 모두 빠짐없이 들어 있어요.",
                                    "인하대 하이테크센터",
                                    "/preview/images/products/03-drafting-kit.jpg",
                                    "ruler");

                            seedSale(
                                    inha,
                                    studentMain,
                                    "노트북·디지털",
                                    "LG 그램 14인치 · 충전기 포함",
                                    650000,
                                    1350000,
                                    620000,
                                    "강의 필기 및 과제용으로 가볍게 사용했습니다. 배터리 상태 양호하고 정품 충전기 포함입니다.",
                                    "인하대 후문 카페거리",
                                    "/preview/images/products/04-lg-gram-laptop.jpg",
                                    "laptop");

                            if (inu != null && inuStudent != null) {
                                seedSale(
                                        inu,
                                        inuStudent,
                                        "전공서적",
                                        "컴퓨터네트워크 전공 원서 (8판)",
                                        22000,
                                        45000,
                                        20000,
                                        "인천대 송도캠퍼스 정보기술대학 앞 직거래 가능합니다.",
                                        "인천대 정보기술대학",
                                        "/preview/images/products/01-algorithm-books.jpg",
                                        "book");
                            }

                            // 5. 학교생활 커뮤니티 게시글 및 댓글
                            BoardDto noticePost =
                                    seedPost(
                                            inha,
                                            admin,
                                            9,
                                            "캠퍼스 리마켓 이용 안내",
                                            "같은 학교 학생끼리 안전하게 전공서적·실습용품을 직거래하고, 학교 주변 제휴 가게의 실시간 영업 상태와 AI 리뷰 요약을 확인해 보세요!");
                            BoardDto foodPost =
                                    seedPost(
                                            inha,
                                            studentA,
                                            6,
                                            "인하대 후문 공강 점심 맛집 추천",
                                            "이태리부대찌개는 가성비 좋고 양이 많아서 2~3명이 가기 좋고, 혼밥할 때는 양궈푸마라탕 추천해요! 주변 가게 탭에서 AI 리뷰 요약도 바로 볼 수 있네요.");
                            seedPost(
                                    inha,
                                    studentB,
                                    10,
                                    "기말고사 끝나고 전공책 거래하실 분!",
                                    "이번 학기 끝나면 자료구조·운영체제 교재 올릴 예정입니다. 중고거래 탭에서 타임할인도 자주 확인해 보세요.");

                            if (foodPost != null && foodPost.getPostId() != null) {
                                seedComment(
                                        foodPost.getPostId(),
                                        studentB,
                                        "저도 이태리부대찌개 자주 가요! 12시 전에 가면 웨이팅 없이 바로 먹을 수 있어요.");
                                seedComment(
                                        foodPost.getPostId(),
                                        studentMain,
                                        "꿀팁 감사합니다! 오늘 점심에 바로 가봐야겠네요.");
                            }
                            if (noticePost != null && noticePost.getPostId() != null) {
                                seedComment(
                                        noticePost.getPostId(),
                                        studentA,
                                        "학교별로 글이랑 가게가 깔끔하게 분리돼서 보기 편하네요!");
                            }

                            // 6. 학교 일정 달력 (현재 날짜 기준으로 이번 달에 바로 노출)
                            LocalDate today = LocalDate.now(ZoneId.of("Asia/Seoul"));
                            if (events.list(inha.getId()).isEmpty()) {
                                events.insert(
                                        inha.getId(),
                                        studentMain.getId(),
                                        new StudentEvent(
                                                "전공서적 중고 나눔 장터",
                                                today.plusDays(2),
                                                "행사",
                                                "학생회관 앞 광장",
                                                "인하대 재학생 전체"));
                                events.insert(
                                        inha.getId(),
                                        studentA.getId(),
                                        new StudentEvent(
                                                "선배와 함께하는 취업 멘토링",
                                                today.plusDays(5),
                                                "행사",
                                                "본관 대강당",
                                                "취업 준비 재학생·졸업생"));
                                events.insert(
                                        inha.getId(),
                                        studentB.getId(),
                                        new StudentEvent(
                                                "기말고사 응원 간식 나눔 축제",
                                                today.plusDays(9),
                                                "축제",
                                                "정석학술정보관 1층 로비",
                                                "시험기간 열람실 이용 학생"));
                            }

                            db.update("INSERT INTO catalog_meta(name) VALUES(?)", MARKER);
                            log.info("Presentation demo seed completed (marker={}).", MARKER);
                            return true;
                        });
        return Boolean.TRUE.equals(seeded);
    }

    private boolean seedInuOnce() {
        Boolean seeded =
                transaction.execute(
                        status -> {
                            Integer existingMarker =
                                    db.queryForObject(
                                            "SELECT COUNT(*) FROM catalog_meta WHERE name=?",
                                            Integer.class,
                                            INU_MARKER);
                            if (existingMarker != null && existingMarker > 0) {
                                return false;
                            }

                            School inu =
                                    schools.findByCampusCode("INU")
                                            .or(() -> schools.findByName("인천대학교"))
                                            .orElse(null);
                            if (inu == null) {
                                log.warn("INU presentation seed skipped: campus INU not found.");
                                return false;
                            }

                            String encodedPw = passwords.encode(defaultPassword);

                            // 1. 인천대 시연 계정 (학생 3명, 사장 4명, 매니저 1명)
                            Member admin =
                                    ensureAdmin("admin1", "관리자1", "admin1@campus.local", encodedPw);
                            Member inuMain =
                                    ensureStudent(
                                            inu,
                                            "20262001",
                                            "정송도",
                                            "student1@inu.ac.kr",
                                            encodedPw);
                            Member inuSellerA =
                                    ensureStudent(
                                            inu,
                                            "20262002",
                                            "최연수",
                                            "student2@inu.ac.kr",
                                            encodedPw);
                            Member inuSellerB =
                                    ensureStudent(
                                            inu,
                                            "20262003",
                                            "한지우",
                                            "student3@inu.ac.kr",
                                            encodedPw);

                            Member ownerAprok =
                                    ensureOwner(
                                            inu,
                                            "owner_inu_aprok",
                                            "송사장",
                                            "owner_inu_aprok@campus.local",
                                            "010-2200-2001",
                                            "121-82-20001",
                                            encodedPw);
                            ensureManager(
                                    "manager_inu1", "인천매니저", ownerAprok.getId(), encodedPw);

                            Member ownerJitsugen =
                                    ensureOwner(
                                            inu,
                                            "owner_inu_jitsugen",
                                            "강사장",
                                            "owner_inu_jitsugen@campus.local",
                                            "010-2200-2002",
                                            "121-82-20002",
                                            encodedPw);
                            Member ownerObong =
                                    ensureOwner(
                                            inu,
                                            "owner_inu_obong",
                                            "윤사장",
                                            "owner_inu_obong@campus.local",
                                            "010-2200-2003",
                                            "121-82-20003",
                                            encodedPw);
                            Member ownerMokhyang =
                                    ensureOwner(
                                            inu,
                                            "owner_inu_mokhyang",
                                            "조사장",
                                            "owner_inu_mokhyang@campus.local",
                                            "010-2200-2004",
                                            "121-82-20004",
                                            encodedPw);

                            ensureBusinessCategory("음식점");
                            ensureBusinessCategory("중식");

                            // 2. 인천대 송도캠퍼스 주변 가게 (승인 3곳 + 관리자 심사 시연용 미승인 1곳)
                            ShopDto aprokShop =
                                    ensureShop(
                                            inu,
                                            ownerAprok,
                                            "압록순대국 송도본점",
                                            "인천 연수구 테크노파크로111번길 12 102호, 103호",
                                            "032-831-2226",
                                            "37.3854600",
                                            "126.6435983",
                                            "음식점",
                                            "순대 · 순댓국 · 수육 · 보쌈",
                                            "월~토 10:00~23:00 (브레이크 15:00~17:00)",
                                            "연중무휴",
                                            "학생증 제시 시 공깃밥 추가 무료",
                                            "영업중",
                                            "여유 (14석)",
                                            true);

                            ShopDto jitsugenShop =
                                    ensureShop(
                                            inu,
                                            ownerJitsugen,
                                            "지츠겐",
                                            "인천 연수구 하모니로 144 지웰푸르지오시티 A동 128호",
                                            "070-8633-0761",
                                            "37.3840647",
                                            "126.6432114",
                                            "음식점",
                                            "돈까스 · 우동 · 가츠동",
                                            "평일 11:30~21:00 (브레이크 14:30~17:30)",
                                            "토·일",
                                            "인천대 학생 우동 사리 무료 추가",
                                            "영업중",
                                            "보통 (6석)",
                                            true);

                            ShopDto obongShop =
                                    ensureShop(
                                            inu,
                                            ownerObong,
                                            "오봉집 송도인천대입구역점",
                                            "인천 연수구 하모니로 158 송도타임스페이스 C동 1층 120,121호",
                                            "032-832-5056",
                                            "37.3832947",
                                            "126.6422560",
                                            "음식점",
                                            "직화낙지 · 보쌈 · 쟁반막국수",
                                            "매일 11:00~22:00 (브레이크 15:00~17:00)",
                                            "연중무휴",
                                            "2인 이상 학생 테이블 음료 1캔 서비스",
                                            "영업중",
                                            "여유 (10석)",
                                            true);

                            ensureShop(
                                    inu,
                                    ownerMokhyang,
                                    "목향 중식당",
                                    "인천 연수구 하모니로178번길 6 중앙타워 2층 201~206호",
                                    "0507-1447-8012",
                                    "37.3823401",
                                    "126.6413688",
                                    "중식",
                                    "딤섬 · 짜장 · 짬뽕 · 탕수육",
                                    "매일 11:00~21:30 (브레이크 15:00~17:00)",
                                    "연중무휴",
                                    "오픈 기념 군만두 서비스",
                                    "영업중",
                                    "여유 (16석)",
                                    false);

                            // 3. 인천대 가게 리뷰 시드 (AI 리뷰 요약 즉시 시연)
                            seedShopReviews(
                                    aprokShop,
                                    List.of(
                                            new ReviewSample(
                                                    inuSellerA,
                                                    5,
                                                    "가성비,양많음,재방문의사",
                                                    "순댓국 국물이 진하고 건더기가 푸짐해요. 인천대입구역 근처라 공강 시간에 들르기 딱 좋습니다."),
                                            new ReviewSample(
                                                    inuSellerB,
                                                    4,
                                                    "양많음,웨이팅있음",
                                                    "수육이랑 순대 정식이 든든해서 자주 가요. 점심 12시에는 웨이팅이 조금 있습니다."),
                                            new ReviewSample(
                                                    inuMain,
                                                    5,
                                                    "학생할인,친절함,혼밥추천",
                                                    "학생증 보여드리면 공깃밥도 챙겨주시고 회전율이 빨라 혼밥하기 좋아요.")));

                            seedShopReviews(
                                    jitsugenShop,
                                    List.of(
                                            new ReviewSample(
                                                    inuSellerA,
                                                    5,
                                                    "청결함,재방문의사,혼밥추천",
                                                    "돈까스 튀김옷이 바삭하고 우동 면발도 쫄깃해요. 매장 분위기가 깔끔합니다."),
                                            new ReviewSample(
                                                    inuSellerB,
                                                    4,
                                                    "친절함,웨이팅있음",
                                                    "가츠동 소스가 자극적이지 않고 맛있어요. 평일 점심 피크에는 조금 기다릴 수 있어요."),
                                            new ReviewSample(
                                                    inuMain,
                                                    5,
                                                    "학생할인,가성비",
                                                    "우동 사리 추가 서비스 덕분에 배부르게 먹었습니다. 송도 캠퍼스 최애 식당이에요.")));

                            seedShopReviews(
                                    obongShop,
                                    List.of(
                                            new ReviewSample(
                                                    inuSellerA,
                                                    5,
                                                    "양많음,친절함",
                                                    "직화낙지 불향이 제대로고 보쌈이랑 같이 먹으면 조합이 최고예요! 조모임 뒤풀이로 추천합니다."),
                                            new ReviewSample(
                                                    inuSellerB,
                                                    4,
                                                    "가성비,재방문의사",
                                                    "송도타임스페이스 안에 있어서 접근성이 좋고 음식도 빨리 나와서 만족스러웠어요.")));

                            // 4. 인천대 중고거래 상품 시드 (기존 1건 보장 + 신규 4건, 1건 20% 타임할인)
                            seedSale(
                                    inu,
                                    inuMain,
                                    "전공서적",
                                    "컴퓨터네트워크 전공 원서 (8판)",
                                    22000,
                                    45000,
                                    20000,
                                    "인천대 송도캠퍼스 정보기술대학 앞 직거래 가능합니다.",
                                    "인천대 정보기술대학",
                                    "/preview/images/products/01-algorithm-books.jpg",
                                    "book");

                            SalesDto osBook =
                                    seedSale(
                                            inu,
                                            inuSellerA,
                                            "전공서적",
                                            "운영체제 & 리눅스 시스템 전공교재",
                                            20000,
                                            36000,
                                            16000,
                                            "밑줄 거의 없는 깔끔한 상태예요. 송도캠퍼스 학산도서관 1층 앞에서 공강 직거래 가능합니다.",
                                            "인천대 학산도서관",
                                            "/preview/images/products/01-algorithm-books.jpg",
                                            "book");
                            if (osBook != null && osBook.getSelno() != null) {
                                sales.discountStart(osBook.getSelno(), 20);
                            }

                            seedSale(
                                    inu,
                                    inuSellerB,
                                    "조리·실습복",
                                    "실험·조리 실습복 세트 · M 사이즈",
                                    24000,
                                    55000,
                                    21000,
                                    "한 학기 실습 후 깨끗하게 세탁 보관했습니다. 학생회관 앞에서 직거래해요.",
                                    "인천대 학생회관",
                                    "/preview/images/products/02-chef-uniform-m.jpg",
                                    "shirt");

                            seedSale(
                                    inu,
                                    inuSellerA,
                                    "제도·자격증",
                                    "건축·도시설계 제도도구 세트",
                                    30000,
                                    72000,
                                    26000,
                                    "설계 수업 끝나서 정리합니다. 삼각스케일·템플릿·제도샤프 구성품 모두 있어요.",
                                    "인천대 도시과학대학",
                                    "/preview/images/products/03-drafting-kit.jpg",
                                    "ruler");

                            seedSale(
                                    inu,
                                    inuSellerB,
                                    "노트북·디지털",
                                    "LG 그램 14인치 · 파우치 포함",
                                    620000,
                                    1320000,
                                    590000,
                                    "송도 통학용으로 가볍게 사용했습니다. 배터리 컨디션 좋고 충전기·파우치 함께 드려요.",
                                    "인천대입구역 1번 출구",
                                    "/preview/images/products/04-lg-gram-laptop.jpg",
                                    "laptop");

                            // 5. 인천대 학교생활 커뮤니티 게시글 및 댓글
                            BoardDto noticePost =
                                    seedPost(
                                            inu,
                                            admin,
                                            9,
                                            "인천대 송도캠퍼스 리마켓 이용 안내",
                                            "인천대학교 재학생끼리 공강 시간을 맞춰 전공서적·실습용품을 안전하게 직거래하고, 인천대입구역·송도타임스페이스 제휴 가게의 AI 리뷰 요약을 확인해 보세요!");
                            BoardDto foodPost =
                                    seedPost(
                                            inu,
                                            inuSellerA,
                                            6,
                                            "인천대입구역·송도타임스페이스 공강 점심 추천",
                                            "든든하게 먹고 싶을 땐 압록순대국, 깔끔한 일식 땡길 땐 지츠겐, 팀플 뒤풀이엔 오봉집 추천해요! 주변 가게 탭에서 AI 리뷰 요약도 바로 확인할 수 있네요.");
                            seedPost(
                                    inu,
                                    inuSellerB,
                                    10,
                                    "기말고사 끝나고 송도캠퍼스 전공책 직거래하실 분!",
                                    "종강 후 전공 교재랑 실습도구 정리할 예정입니다. 마이페이지에 공강 시간표 등록해 두면 겹치는 시간에 원클릭 예약도 가능하네요.");

                            if (foodPost != null && foodPost.getPostId() != null) {
                                seedComment(
                                        foodPost.getPostId(),
                                        inuSellerB,
                                        "지츠겐 돈까스 저도 최애예요! 11시 반에 맞춰 가면 웨이팅 없이 바로 먹어요.");
                                seedComment(
                                        foodPost.getPostId(),
                                        inuMain,
                                        "좋은 추천 감사해요! 화요일 공강에 압록순대국 바로 가봐야겠네요.");
                            }
                            if (noticePost != null && noticePost.getPostId() != null) {
                                seedComment(
                                        noticePost.getPostId(),
                                        inuSellerA,
                                        "인천대 전용으로 게시글이랑 주변 가게가 분리돼서 보기 훨씬 편하네요!");
                            }

                            // 6. 인천대 학교 일정 달력 (오늘 기준 이번 달에 바로 노출)
                            LocalDate today = LocalDate.now(ZoneId.of("Asia/Seoul"));
                            if (events.list(inu.getId()).isEmpty()) {
                                events.insert(
                                        inu.getId(),
                                        inuMain.getId(),
                                        new StudentEvent(
                                                "송도캠퍼스 전공서적 나눔 장터",
                                                today.plusDays(2),
                                                "행사",
                                                "인천대 학생회관 앞 광장",
                                                "인천대 재학생 전체"));
                                events.insert(
                                        inu.getId(),
                                        inuSellerA.getId(),
                                        new StudentEvent(
                                                "인천대 선배 직무·취업 토크콘서트",
                                                today.plusDays(6),
                                                "행사",
                                                "송도캠퍼스 대강당",
                                                "취업 준비 재학생·졸업생"));
                                events.insert(
                                        inu.getId(),
                                        inuSellerB.getId(),
                                        new StudentEvent(
                                                "학산도서관 기말고사 응원 간식 축제",
                                                today.plusDays(10),
                                                "축제",
                                                "학산도서관 1층 로비",
                                                "시험기간 열람실 이용 학생"));
                            }

                            db.update("INSERT INTO catalog_meta(name) VALUES(?)", INU_MARKER);
                            log.info("INU presentation demo seed completed (marker={}).", INU_MARKER);
                            return true;
                        });
        return Boolean.TRUE.equals(seeded);
    }

    private record ReviewSample(Member author, int rating, String tagsCsv, String content) {}

    private Member ensureAdmin(String loginId, String name, String email, String encodedPw) {
        return members.findByAccountKey(Member.accountKey(null, loginId))
                .orElseGet(() -> members.save(Member.admin(loginId, encodedPw, name, email)));
    }

    private Member ensureStudent(
            School school, String studentNo, String name, String email, String encodedPw) {
        Member saved =
                members.findByAccountKey(Member.accountKey(school.getId(), studentNo))
                        .orElseGet(
                                () ->
                                        members.save(
                                                Member.student(
                                                        studentNo,
                                                        encodedPw,
                                                        name,
                                                        email,
                                                        "010-0000-0000",
                                                        StudentStatus.ENROLLED,
                                                        school)));
        studentLinks.link(saved);
        return saved;
    }

    private Member ensureOwner(
            School school,
            String loginId,
            String name,
            String email,
            String phone,
            String businessNo,
            String encodedPw) {
        return members.findByAccountKey(Member.accountKey(null, loginId))
                .orElseGet(
                        () -> {
                            Member owner =
                                    Member.owner(loginId, encodedPw, name, email, phone, businessNo);
                            owner.chooseSchool(school);
                            return members.save(owner);
                        });
    }

    private void ensureManager(String loginId, String name, Long ownerId, String encodedPw) {
        if (members.findByAccountKey(Member.accountKey(null, loginId)).isEmpty()) {
            members.save(Member.manager(loginId, encodedPw, name, ownerId));
        }
    }

    private void ensureBusinessCategory(String name) {
        Integer count =
                db.queryForObject(
                        "SELECT COUNT(*) FROM business_categories WHERE name=?",
                        Integer.class,
                        name);
        if (count == null || count == 0) {
            db.update("INSERT INTO business_categories(name) VALUES(?)", name);
        }
    }

    private ShopDto ensureShop(
            School school,
            Member owner,
            String shopname,
            String address,
            String phone,
            String lat,
            String lon,
            String category,
            String menu,
            String hours,
            String offday,
            String event,
            String status,
            String space,
            boolean approved) {
        ShopDto existing =
                shops.selectBySchool(school.getId()).stream()
                        .filter(s -> shopname.equals(s.getShopname()))
                        .findFirst()
                        .orElse(null);
        if (existing != null) return existing;

        ShopDto dto = new ShopDto();
        dto.setSchoolId(school.getId());
        dto.setOwnerMemberId(owner.getId());
        dto.setShopname(shopname);
        dto.setAddress(address);
        dto.setShopphone(phone);
        dto.setLatitude(new BigDecimal(lat));
        dto.setLongitude(new BigDecimal(lon));
        dto.setBusino(owner.getBusinessNo());
        dto.setCeoname(owner.getName());
        dto.setBusiKind(category);
        dto.setBmenu(menu);
        dto.setBusitime(hours);
        dto.setOffday(offday);
        dto.setSpecialevent(event);
        dto.setStatus(status);
        dto.setAvailablespace(space);
        shops.insert(dto);

        if (approved) {
            db.update("UPDATE shops SET checked=TRUE WHERE shopId=?", dto.getShopId());
            dto.setChecked(true);
        }
        owner.linkShop(dto.getShopId());
        members.save(owner);
        return dto;
    }

    private void seedShopReviews(ShopDto shop, List<ReviewSample> samples) {
        if (shop == null || shop.getShopId() == null) return;
        for (ReviewSample sample : samples) {
            if (shopReviews.selectByShopAndMember(shop.getShopId(), sample.author().getId())
                    != null) {
                continue;
            }
            ShopReviewDto dto = new ShopReviewDto();
            dto.setShopId(shop.getShopId());
            dto.setMemberId(sample.author().getId());
            dto.setAuthorName(sample.author().getName());
            dto.setSchoolName(
                    sample.author().getSchool() == null
                            ? "인하대학교"
                            : sample.author().getSchool().getName());
            dto.setRating(sample.rating());
            dto.setTagsCsv(sample.tagsCsv());
            dto.setContent(sample.content());
            shopReviews.insert(dto);
        }
    }

    private SalesDto seedSale(
            School school,
            Member seller,
            String category,
            String name,
            int oprice,
            Integer buyprice,
            Integer wishprice,
            String detail,
            String location,
            String photo1,
            String icon) {
        boolean exists =
                sales.selectBySchool(school.getId()).stream()
                        .anyMatch(s -> name.equals(s.getName()));
        if (exists) return null;

        SalesDto dto = new SalesDto();
        dto.setSchoolId(school.getId());
        dto.setSeller(studentLinks.key(seller));
        dto.setSellerMemberId(seller.getId());
        dto.setCategory(category);
        dto.setName(name);
        dto.setOprice(oprice);
        dto.setBuyprice(buyprice);
        dto.setWishprice(wishprice);
        dto.setDetail(detail);
        dto.setLocation(location);
        dto.setPhoto1(photo1);
        dto.setIcon(icon);
        sales.insert(dto);
        return dto;
    }

    private BoardDto seedPost(
            School school, Member author, int categoryId, String title, String content) {
        if (!boards.categoryExists(categoryId)) return null;
        boolean exists =
                boards.selectAll(school.getId(), categoryId).stream()
                        .anyMatch(p -> title.equals(p.getTitle()));
        if (exists) return null;

        BoardDto dto = new BoardDto();
        dto.setSchoolId(school.getId());
        dto.setCategoryId(categoryId);
        dto.setWriter(author.isStudent() ? studentLinks.key(author) : author.getLoginId());
        dto.setAuthorMemberId(author.getId());
        dto.setAuthorName(author.getName());
        dto.setSchoolName(school.getName());
        dto.setTitle(title);
        dto.setContent(content);
        boards.insert(dto);
        return dto;
    }

    private void seedComment(Long postId, Member author, String content) {
        BoardCommentDto comment = new BoardCommentDto();
        comment.setPostId(postId);
        comment.setMemberId(author.getId());
        comment.setAuthorName(author.getName());
        comment.setSchoolName(author.getSchool() == null ? "인하대학교" : author.getSchool().getName());
        comment.setContent(content);
        boards.insertComment(comment);
    }
}
