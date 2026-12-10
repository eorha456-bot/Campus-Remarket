-- =============================================================================
-- Campus ReMarket (캠퍼스 리마켓) — 초기 참조 데이터 & 발표 시연 데이터 (DML)
-- =============================================================================
-- 실행 전제 : 01_create_tables.sql 선행 실행
-- 대상 DBMS : MySQL 8.4 (UTF8MB4) — H2 MySQL Mode 호환
-- 원본 기준 : src/main/resources/reference-data.sql
--           + src/main/java/com/campus/remarket/config/PresentationDemoSeed.java
--           + src/main/java/com/campus/remarket/freetime/service/FreeTimeSeed.java
-- 공통 비번 : campus1234! (Spring Security BCrypt 해시 적용)
--             $2a$10$JZQ53PGfmWMD5VIOGc.mUenjVaHm3oC0tHaem8O5NIoNC1ro82iES
-- =============================================================================

-- -----------------------------------------------------------------------------
-- 1. 기본 참조 카탈로그 (학교 9곳 · 게시판 카테고리 10종 · 업종 10종)
-- -----------------------------------------------------------------------------

INSERT INTO school (name, region, email_domain, campus_code, address, latitude, longitude, version)
SELECT s.name, s.region, s.domain, s.code, s.address, s.lat, s.lng, 0
FROM (
    SELECT '인하대학교' AS name, '인천 미추홀구' AS region, 'inha.edu,inha.ac.kr' AS domain,
           'INHA' AS code, '인천광역시 미추홀구 인하로 100' AS address, 37.4501000 AS lat, 126.6537000 AS lng
    UNION ALL SELECT '인천대학교','인천 연수구','inu.ac.kr','INU','인천광역시 연수구 아카데미로 119',37.3751446,126.6323415
    UNION ALL SELECT '연세대학교 국제캠퍼스','인천 연수구','yonsei.ac.kr',NULL,NULL,NULL,NULL
    UNION ALL SELECT '경인교육대학교','인천 계양구','ginue.ac.kr',NULL,NULL,NULL,NULL
    UNION ALL SELECT '인천가톨릭대학교','인천 연수구','iccu.ac.kr',NULL,NULL,NULL,NULL
    UNION ALL SELECT '청운대학교 인천캠퍼스','인천 미추홀구','chungwoon.ac.kr','CHUNGWOON','인천광역시 미추홀구 숙골로 113',37.4719042,126.6608009
    UNION ALL SELECT '인하공업전문대학','인천 미추홀구','inhatc.ac.kr',NULL,NULL,NULL,NULL
    UNION ALL SELECT '재능대학교','인천 동구','jeiu.ac.kr',NULL,NULL,NULL,NULL
    UNION ALL SELECT '경인여자대학교','인천 계양구','kiwu.ac.kr',NULL,NULL,NULL,NULL
) s
WHERE NOT EXISTS (SELECT 1 FROM school existing WHERE existing.name = s.name);

INSERT INTO board_categories (category_id, category_name)
SELECT d.id, d.name
FROM (
    SELECT 1 AS id, '학교' AS name
    UNION ALL SELECT 2,'주변'
    UNION ALL SELECT 3,'취업팁'
    UNION ALL SELECT 4,'고민상담'
    UNION ALL SELECT 5,'제안'
    UNION ALL SELECT 6,'맛집 추천'
    UNION ALL SELECT 7,'술집 추천'
    UNION ALL SELECT 8,'가성비'
    UNION ALL SELECT 9,'공지'
    UNION ALL SELECT 10,'자유게시판'
) d
WHERE NOT EXISTS (SELECT 1 FROM board_categories existing WHERE existing.category_id = d.id);

INSERT INTO business_categories (name, version)
SELECT d.name, 0
FROM (
    SELECT '카페' AS name UNION ALL SELECT '편의점' UNION ALL SELECT '중식' UNION ALL SELECT '양식'
    UNION ALL SELECT '디저트' UNION ALL SELECT '호프' UNION ALL SELECT '주점' UNION ALL SELECT '당구장'
    UNION ALL SELECT '탁구장' UNION ALL SELECT '음식점'
) d
WHERE NOT EXISTS (SELECT 1 FROM business_categories existing WHERE existing.name = d.name);

-- -----------------------------------------------------------------------------
-- 2. 시연 회원 계정 (총 17명: 관리자 1 · 학생 6 · 사장 8 · 매니저 2)
--    공통 비밀번호: campus1234!
-- -----------------------------------------------------------------------------

-- 2-1. 관리자 (1명)
INSERT INTO member (login_id, account_key, password, name, email, phone, role, student_status, school_id, business_no, owner_id, shop_id, created_at, withdrawn, credentials_version)
SELECT 'admin1', 'staff:admin1', '$2a$10$JZQ53PGfmWMD5VIOGc.mUenjVaHm3oC0tHaem8O5NIoNC1ro82iES',
       '관리자1', 'admin1@campus.local', NULL, 'ADMIN', NULL, NULL, NULL, NULL, NULL, CURRENT_TIMESTAMP(6), FALSE, 0
WHERE NOT EXISTS (SELECT 1 FROM member WHERE account_key = 'staff:admin1');

-- 2-2. 인하대학교 학생 (3명: 20261234, 20261231, 20261232)
INSERT INTO member (login_id, account_key, password, name, email, phone, role, student_status, school_id, business_no, owner_id, shop_id, created_at, withdrawn, credentials_version)
SELECT u.login_id, CONCAT(s.id, ':', u.login_id),
       '$2a$10$JZQ53PGfmWMD5VIOGc.mUenjVaHm3oC0tHaem8O5NIoNC1ro82iES',
       u.name, u.email, '010-0000-0000', 'STUDENT', 'ENROLLED', s.id, NULL, NULL, NULL, CURRENT_TIMESTAMP(6), FALSE, 0
FROM school s
JOIN (
    SELECT '20261234' AS login_id, '김인하' AS name, 'student1@inha.edu' AS email
    UNION ALL SELECT '20261231', '이민수', 'student2@inha.edu'
    UNION ALL SELECT '20261232', '박서연', 'student3@inha.edu'
) u ON s.campus_code = 'INHA'
WHERE NOT EXISTS (SELECT 1 FROM member existing WHERE existing.account_key = CONCAT(s.id, ':', u.login_id));

-- 2-3. 인천대학교 학생 (3명: 20262001, 20262002, 20262003)
INSERT INTO member (login_id, account_key, password, name, email, phone, role, student_status, school_id, business_no, owner_id, shop_id, created_at, withdrawn, credentials_version)
SELECT u.login_id, CONCAT(s.id, ':', u.login_id),
       '$2a$10$JZQ53PGfmWMD5VIOGc.mUenjVaHm3oC0tHaem8O5NIoNC1ro82iES',
       u.name, u.email, '010-0000-0000', 'STUDENT', 'ENROLLED', s.id, NULL, NULL, NULL, CURRENT_TIMESTAMP(6), FALSE, 0
FROM school s
JOIN (
    SELECT '20262001' AS login_id, '정송도' AS name, 'student1@inu.ac.kr' AS email
    UNION ALL SELECT '20262002', '최연수', 'student2@inu.ac.kr'
    UNION ALL SELECT '20262003', '한지우', 'student3@inu.ac.kr'
) u ON s.campus_code = 'INU'
WHERE NOT EXISTS (SELECT 1 FROM member existing WHERE existing.account_key = CONCAT(s.id, ':', u.login_id));

-- 2-4. 인하대학교 주변가게 사장님 (4명)
INSERT INTO member (login_id, account_key, password, name, email, phone, role, student_status, school_id, business_no, owner_id, shop_id, created_at, withdrawn, credentials_version)
SELECT u.login_id, CONCAT('staff:', u.login_id),
       '$2a$10$JZQ53PGfmWMD5VIOGc.mUenjVaHm3oC0tHaem8O5NIoNC1ro82iES',
       u.name, u.email, u.phone, 'OWNER', NULL, s.id, u.business_no, NULL, NULL, CURRENT_TIMESTAMP(6), FALSE, 0
FROM school s
JOIN (
    SELECT 'owner_italy' AS login_id, '김사장' AS name, 'owner_italy@campus.local' AS email, '010-2100-1001' AS phone, '121-81-10001' AS business_no
    UNION ALL SELECT 'owner_gosu',  '박사장', 'owner_gosu@campus.local',  '010-2100-1002', '121-81-10002'
    UNION ALL SELECT 'owner_mala',  '최사장', 'owner_mala@campus.local',  '010-2100-1003', '121-81-10003'
    UNION ALL SELECT 'owner_menji', '정사장', 'owner_menji@campus.local', '010-2100-1004', '121-81-10004'
) u ON s.campus_code = 'INHA'
WHERE NOT EXISTS (SELECT 1 FROM member existing WHERE existing.account_key = CONCAT('staff:', u.login_id));

-- 2-5. 인천대학교 주변가게 사장님 (4명)
INSERT INTO member (login_id, account_key, password, name, email, phone, role, student_status, school_id, business_no, owner_id, shop_id, created_at, withdrawn, credentials_version)
SELECT u.login_id, CONCAT('staff:', u.login_id),
       '$2a$10$JZQ53PGfmWMD5VIOGc.mUenjVaHm3oC0tHaem8O5NIoNC1ro82iES',
       u.name, u.email, u.phone, 'OWNER', NULL, s.id, u.business_no, NULL, NULL, CURRENT_TIMESTAMP(6), FALSE, 0
FROM school s
JOIN (
    SELECT 'owner_inu_aprok'    AS login_id, '송사장' AS name, 'owner_inu_aprok@campus.local'    AS email, '010-2200-2001' AS phone, '121-82-20001' AS business_no
    UNION ALL SELECT 'owner_inu_jitsugen', '강사장', 'owner_inu_jitsugen@campus.local', '010-2200-2002', '121-82-20002'
    UNION ALL SELECT 'owner_inu_obong',    '윤사장', 'owner_inu_obong@campus.local',    '010-2200-2003', '121-82-20003'
    UNION ALL SELECT 'owner_inu_mokhyang', '조사장', 'owner_inu_mokhyang@campus.local', '010-2200-2004', '121-82-20004'
) u ON s.campus_code = 'INU'
WHERE NOT EXISTS (SELECT 1 FROM member existing WHERE existing.account_key = CONCAT('staff:', u.login_id));

-- 2-6. 매니저 (2명: 인하대 manager1, 인천대 manager_inu1)
INSERT INTO member (login_id, account_key, password, name, email, phone, role, student_status, school_id, business_no, owner_id, shop_id, created_at, withdrawn, credentials_version)
SELECT 'manager1', 'staff:manager1', '$2a$10$JZQ53PGfmWMD5VIOGc.mUenjVaHm3oC0tHaem8O5NIoNC1ro82iES',
       '매니저1', NULL, NULL, 'MANAGER', NULL, NULL, NULL, o.id, NULL, CURRENT_TIMESTAMP(6), FALSE, 0
FROM (SELECT id FROM member WHERE account_key = 'staff:owner_italy') o
WHERE NOT EXISTS (SELECT 1 FROM member existing WHERE existing.account_key = 'staff:manager1');

INSERT INTO member (login_id, account_key, password, name, email, phone, role, student_status, school_id, business_no, owner_id, shop_id, created_at, withdrawn, credentials_version)
SELECT 'manager_inu1', 'staff:manager_inu1', '$2a$10$JZQ53PGfmWMD5VIOGc.mUenjVaHm3oC0tHaem8O5NIoNC1ro82iES',
       '인천매니저', NULL, NULL, 'MANAGER', NULL, NULL, NULL, o.id, NULL, CURRENT_TIMESTAMP(6), FALSE, 0
FROM (SELECT id FROM member WHERE account_key = 'staff:owner_inu_aprok') o
WHERE NOT EXISTS (SELECT 1 FROM member existing WHERE existing.account_key = 'staff:manager_inu1');

-- -----------------------------------------------------------------------------
-- 3. 학생 매너온도 프로필 연결 (6명, 초기 36.5°C = 365)
--    인하대: unisno = 학번 / 타 대학(인천대): unisno = 'member:<member_id>'
-- -----------------------------------------------------------------------------

INSERT INTO student (unisno, member_id, temp)
SELECT CASE WHEN s.campus_code = 'INHA' THEN m.login_id ELSE CONCAT('member:', m.id) END,
       m.id, 365
FROM member m
JOIN school s ON s.id = m.school_id
WHERE m.role = 'STUDENT'
  AND NOT EXISTS (SELECT 1 FROM student st WHERE st.member_id = m.id);

-- -----------------------------------------------------------------------------
-- 4. 학생 5×9 공강 시간표 시드 (6명 · 총 36개 슬롯)
-- -----------------------------------------------------------------------------

INSERT INTO student_free_slots (member_id, day_of_week, hour_slot)
SELECT m.id, f.day_of_week, f.hour_slot
FROM member m
JOIN (
    -- 20261234 김인하 (월 11~13, 화 13~15, 수 15~17, 목 10~12, 금 14~16)
    SELECT '20261234' AS login_id, 1 AS day_of_week, 11 AS hour_slot
    UNION ALL SELECT '20261234', 1, 12
    UNION ALL SELECT '20261234', 2, 13
    UNION ALL SELECT '20261234', 2, 14
    UNION ALL SELECT '20261234', 3, 15
    UNION ALL SELECT '20261234', 3, 16
    UNION ALL SELECT '20261234', 4, 10
    UNION ALL SELECT '20261234', 4, 11
    UNION ALL SELECT '20261234', 5, 14
    UNION ALL SELECT '20261234', 5, 15
    -- 20261231 이민수 (화 13~15, 목 11~13, 금 13~15 -> 김인하와 화/목/금 겹침)
    UNION ALL SELECT '20261231', 2, 13
    UNION ALL SELECT '20261231', 2, 14
    UNION ALL SELECT '20261231', 4, 11
    UNION ALL SELECT '20261231', 4, 12
    UNION ALL SELECT '20261231', 5, 13
    UNION ALL SELECT '20261231', 5, 14
    -- 20261232 박서연 (월 12~14, 수 14~16 -> 김인하와 월/수 겹침)
    UNION ALL SELECT '20261232', 1, 12
    UNION ALL SELECT '20261232', 1, 13
    UNION ALL SELECT '20261232', 3, 14
    UNION ALL SELECT '20261232', 3, 15
    -- 20262001 정송도 (화 13~15, 목 11~13)
    UNION ALL SELECT '20262001', 2, 13
    UNION ALL SELECT '20262001', 2, 14
    UNION ALL SELECT '20262001', 4, 11
    UNION ALL SELECT '20262001', 4, 12
    -- 20262002 최연수 (화 13~15, 수 14~16, 금 10~12 -> 정송도와 화 13~15 겹침)
    UNION ALL SELECT '20262002', 2, 13
    UNION ALL SELECT '20262002', 2, 14
    UNION ALL SELECT '20262002', 3, 14
    UNION ALL SELECT '20262002', 3, 15
    UNION ALL SELECT '20262002', 5, 10
    UNION ALL SELECT '20262002', 5, 11
    -- 20262003 한지우 (월 11~13, 목 11~13, 금 13~15 -> 정송도와 목 11~13 겹침)
    UNION ALL SELECT '20262003', 1, 11
    UNION ALL SELECT '20262003', 1, 12
    UNION ALL SELECT '20262003', 4, 11
    UNION ALL SELECT '20262003', 4, 12
    UNION ALL SELECT '20262003', 5, 13
    UNION ALL SELECT '20262003', 5, 14
) f ON m.role = 'STUDENT' AND m.login_id = f.login_id
WHERE NOT EXISTS (
    SELECT 1 FROM student_free_slots existing
    WHERE existing.member_id = m.id
      AND existing.day_of_week = f.day_of_week
      AND existing.hour_slot = f.hour_slot
);

-- -----------------------------------------------------------------------------
-- 5. 캠퍼스 주변 가게 (총 8곳: 인하대 4곳 · 인천대 4곳 / 각 승인 3 + 심사대기 1)
-- -----------------------------------------------------------------------------

INSERT INTO shops (school_id, version, owner_member_id, shopname, shopphone, address, latitude, longitude, busino, ceoname, busi_kind, bmenu, busitime, offday, specialevent, status, availablespace, checked)
SELECT s.id, 0, o.id, d.shopname, d.shopphone, d.address, d.lat, d.lng, o.business_no, o.name,
       d.busi_kind, d.bmenu, d.busitime, d.offday, d.specialevent, d.status, d.availablespace, d.checked
FROM (
    SELECT 'INHA' AS campus_code, 'staff:owner_italy' AS owner_key, '이태리부대찌개 인하대역점' AS shopname,
           '032-866-5525' AS shopphone, '인천 미추홀구 소성로 16 인하아리스타 1층 121호' AS address,
           37.4474897 AS lat, 126.6515439 AS lng, '음식점' AS busi_kind,
           '부대찌개 · 부대전골 · 우삼겹부대찌개' AS bmenu, '매일 11:00~21:00 (라스트오더 20:30)' AS busitime,
           '연중무휴' AS offday, '학생증 제시 시 라면사리 1개 무료' AS specialevent, '영업중' AS status, '여유 (12석)' AS availablespace, TRUE AS checked
    UNION ALL SELECT 'INHA', 'staff:owner_gosu', '고수찜닭 본점',
           '032-867-9982', '인천 미추홀구 경인남길30번길 34 1층',
           37.4518537, 126.6562930, '음식점',
           '순살찜닭 · 치즈찜닭 · 납작당면 추가', '매일 11:00~21:50',
           '연중무휴', '학생 테이블 음료 1캔 서비스', '영업중', '보통 (6석)', TRUE
    UNION ALL SELECT 'INHA', 'staff:owner_mala', '양궈푸마라탕 인하대점',
           '0507-1493-9026', '인천 미추홀구 경인남길30번길 70 1층',
           37.4513726, 126.6581712, '음식점',
           '마라탕 · 마라샹궈 · 꿔바로우', '일~금 12:00~22:00',
           '매주 토요일', '2인 이상 방문 시 꿔바로우 소 1,000원 할인', '영업중', '여유 (10석)', TRUE
    UNION ALL SELECT 'INHA', 'staff:owner_menji', '멘지',
           '032-865-7719', '인천 미추홀구 인하로77번길 6-19 1층 102호',
           37.4511000, 126.6568000, '음식점',
           '토리파이탄 라멘 · 차슈동', '매일 11:30~21:00',
           '매주 일요일', '오픈 기념 토핑 1종 추가', '영업중', '여유 (8석)', FALSE
    UNION ALL SELECT 'INU', 'staff:owner_inu_aprok', '압록순대국 송도본점',
           '032-831-2226', '인천 연수구 테크노파크로111번길 12 102호, 103호',
           37.3854600, 126.6435983, '음식점',
           '순대 · 순댓국 · 수육 · 보쌈', '월~토 10:00~23:00 (브레이크 15:00~17:00)',
           '연중무휴', '학생증 제시 시 공깃밥 추가 무료', '영업중', '여유 (14석)', TRUE
    UNION ALL SELECT 'INU', 'staff:owner_inu_jitsugen', '지츠겐',
           '070-8633-0761', '인천 연수구 하모니로 144 지웰푸르지오시티 A동 128호',
           37.3840647, 126.6432114, '음식점',
           '돈까스 · 우동 · 가츠동', '평일 11:30~21:00 (브레이크 14:30~17:30)',
           '토·일', '인천대 학생 우동 사리 무료 추가', '영업중', '보통 (6석)', TRUE
    UNION ALL SELECT 'INU', 'staff:owner_inu_obong', '오봉집 송도인천대입구역점',
           '032-832-5056', '인천 연수구 하모니로 158 송도타임스페이스 C동 1층 120,121호',
           37.3832947, 126.6422560, '음식점',
           '직화낙지 · 보쌈 · 쟁반막국수', '매일 11:00~22:00 (브레이크 15:00~17:00)',
           '연중무휴', '2인 이상 학생 테이블 음료 1캔 서비스', '영업중', '여유 (10석)', TRUE
    UNION ALL SELECT 'INU', 'staff:owner_inu_mokhyang', '목향 중식당',
           '0507-1447-8012', '인천 연수구 하모니로178번길 6 중앙타워 2층 201~206호',
           37.3823401, 126.6413688, '중식',
           '딤섬 · 짜장 · 짬뽕 · 탕수육', '매일 11:00~21:30 (브레이크 15:00~17:00)',
           '연중무휴', '오픈 기념 군만두 서비스', '영업중', '여유 (16석)', FALSE
) d
JOIN school s ON s.campus_code = d.campus_code
JOIN member o ON o.account_key = d.owner_key
WHERE NOT EXISTS (SELECT 1 FROM shops existing WHERE existing.owner_member_id = o.id);

-- 사장님 member.shop_id 역참조 동기화
UPDATE member
SET shop_id = (SELECT sh.shopId FROM shops sh WHERE sh.owner_member_id = member.id)
WHERE role = 'OWNER'
  AND shop_id IS NULL
  AND EXISTS (SELECT 1 FROM shops sh WHERE sh.owner_member_id = member.id);

-- -----------------------------------------------------------------------------
-- 6. 주변 가게 학생 리뷰 시드 (총 16건: 인하대 8건 · 인천대 8건)
-- -----------------------------------------------------------------------------

INSERT INTO shop_reviews (shop_id, member_id, author_name, school_name, rating, tags, content)
SELECT sh.shopId, m.id, m.name, sc.name, r.rating, r.tags, r.content
FROM (
    SELECT '이태리부대찌개 인하대역점' AS shopname, '20261231' AS login_id, 5 AS rating, '가성비,양많음,재방문의사' AS tags,
           '부대찌개 양이 정말 푸짐하고 밥·라면사리 리필이 돼서 학생 가성비 최고예요!' AS content
    UNION ALL SELECT '이태리부대찌개 인하대역점', '20261232', 4, '양많음,웨이팅있음',
           '부대전골 국물이 얼큰하고 맛있어요. 점심 12시쯤 가면 웨이팅이 있어서 조금 일찍 가는 걸 추천합니다.'
    UNION ALL SELECT '이태리부대찌개 인하대역점', '20261234', 5, '가성비,친절함,학생할인',
           '직원분들이 친절하고 회전율이 빨라서 공강 시간에 부대찌개 먹기 딱 좋아요.'
    UNION ALL SELECT '고수찜닭 본점', '20261231', 5, '양많음,재방문의사',
           '순살찜닭에 납작당면 추가하면 둘이서 정말 배부르게 먹어요. 단짠 양념이 중독적입니다.'
    UNION ALL SELECT '고수찜닭 본점', '20261232', 4, '청결함,친절함',
           '매장이 깔끔하고 치즈찜닭이 맛있어요. 저녁 피크 시간에는 조금 대기할 수 있어요.'
    UNION ALL SELECT '고수찜닭 본점', '20261234', 5, '학생할인,친절함',
           '학생 음료 서비스도 챙겨주시고 음식도 금방 나와서 자주 방문합니다.'
    UNION ALL SELECT '양궈푸마라탕 인하대점', '20261231', 5, '혼밥추천,청결함',
           '재료가 신선하고 매장도 깨끗해서 혼밥하기 좋아요. 마라탕 1단계가 담백하고 딱 좋습니다.'
    UNION ALL SELECT '양궈푸마라탕 인하대점', '20261232', 4, '가성비,웨이팅있음',
           '마라샹궈랑 꿔바로우 조합이 맛있어요. 점심시간에는 줄 서서 기다릴 때가 있습니다.'
    UNION ALL SELECT '압록순대국 송도본점', '20262002', 5, '가성비,양많음,재방문의사',
           '순댓국 국물이 진하고 건더기가 푸짐해요. 인천대입구역 근처라 공강 시간에 들르기 딱 좋습니다.'
    UNION ALL SELECT '압록순대국 송도본점', '20262003', 4, '양많음,웨이팅있음',
           '수육이랑 순대 정식이 든든해서 자주 가요. 점심 12시에는 웨이팅이 조금 있습니다.'
    UNION ALL SELECT '압록순대국 송도본점', '20262001', 5, '학생할인,친절함,혼밥추천',
           '학생증 보여드리면 공깃밥도 챙겨주시고 회전율이 빨라 혼밥하기 좋아요.'
    UNION ALL SELECT '지츠겐', '20262002', 5, '청결함,재방문의사,혼밥추천',
           '돈까스 튀김옷이 바삭하고 우동 면발도 쫄깃해요. 매장 분위기가 깔끔합니다.'
    UNION ALL SELECT '지츠겐', '20262003', 4, '친절함,웨이팅있음',
           '가츠동 소스가 자극적이지 않고 맛있어요. 평일 점심 피크에는 조금 기다릴 수 있어요.'
    UNION ALL SELECT '지츠겐', '20262001', 5, '학생할인,가성비',
           '우동 사리 추가 서비스 덕분에 배부르게 먹었습니다. 송도 캠퍼스 최애 식당이에요.'
    UNION ALL SELECT '오봉집 송도인천대입구역점', '20262002', 5, '양많음,친절함',
           '직화낙지 불향이 제대로고 보쌈이랑 같이 먹으면 조합이 최고예요! 조모임 뒤풀이로 추천합니다.'
    UNION ALL SELECT '오봉집 송도인천대입구역점', '20262003', 4, '가성비,재방문의사',
           '송도타임스페이스 안에 있어서 접근성이 좋고 음식도 빨리 나와서 만족스러웠어요.'
) r
JOIN shops sh ON sh.shopname = r.shopname
JOIN member m ON m.role = 'STUDENT' AND m.login_id = r.login_id
JOIN school sc ON sc.id = m.school_id
WHERE NOT EXISTS (
    SELECT 1 FROM shop_reviews existing
    WHERE existing.shop_id = sh.shopId AND existing.member_id = m.id
);

-- -----------------------------------------------------------------------------
-- 7. 중고거래 판매글 시드 (총 9건: 인하대 4건 · 인천대 5건 / 각 1건 20% 24h 타임할인)
-- -----------------------------------------------------------------------------

-- 7-1. 일반 판매글 (7건)
INSERT INTO sales (school_id, seller, seller_member_id, category, name, oprice, buyprice, wishprice, detail, discount, starttime, endtime, status, photo1, location, icon, freetime_booking_enabled)
SELECT sc.id, st.unisno, m.id, d.category, d.name, d.oprice, d.buyprice, d.wishprice, d.detail,
       0, NULL, NULL, '판매중', d.photo1, d.location, d.icon, TRUE
FROM (
    SELECT 'INHA' AS campus_code, '20261232' AS login_id, '조리·실습복' AS category,
           '조리 실습복 세트 · M 사이즈' AS name, 25000 AS oprice, 58000 AS buyprice, 22000 AS wishprice,
           '한 학기만 착용하고 세탁 보관했습니다. 모자·앞치마까지 풀세트예요.' AS detail,
           '/preview/images/products/02-chef-uniform-m.jpg' AS photo1, '인하대 학생회관' AS location, 'shirt' AS icon
    UNION ALL SELECT 'INHA', '20261231', '제도·자격증',
           '실내건축산업기사 제도도구 세트', 32000, 75000, 28000,
           '자격증 합격해서 정리합니다. 삼각자·템플릿·제도샤프 모두 빠짐없이 들어 있어요.',
           '/preview/images/products/03-drafting-kit.jpg', '인하대 하이테크센터', 'ruler'
    UNION ALL SELECT 'INHA', '20261234', '노트북·디지털',
           'LG 그램 14인치 · 충전기 포함', 650000, 1350000, 620000,
           '강의 필기 및 과제용으로 가볍게 사용했습니다. 배터리 상태 양호하고 정품 충전기 포함입니다.',
           '/preview/images/products/04-lg-gram-laptop.jpg', '인하대 후문 카페거리', 'laptop'
    UNION ALL SELECT 'INU', '20262001', '전공서적',
           '컴퓨터네트워크 전공 원서 (8판)', 22000, 45000, 20000,
           '인천대 송도캠퍼스 정보기술대학 앞 직거래 가능합니다.',
           '/preview/images/products/01-algorithm-books.jpg', '인천대 정보기술대학', 'book'
    UNION ALL SELECT 'INU', '20262003', '조리·실습복',
           '실험·조리 실습복 세트 · M 사이즈', 24000, 55000, 21000,
           '한 학기 실습 후 깨끗하게 세탁 보관했습니다. 학생회관 앞에서 직거래해요.',
           '/preview/images/products/02-chef-uniform-m.jpg', '인천대 학생회관', 'shirt'
    UNION ALL SELECT 'INU', '20262002', '제도·자격증',
           '건축·도시설계 제도도구 세트', 30000, 72000, 26000,
           '설계 수업 끝나서 정리합니다. 삼각스케일·템플릿·제도샤프 구성품 모두 있어요.',
           '/preview/images/products/03-drafting-kit.jpg', '인천대 도시과학대학', 'ruler'
    UNION ALL SELECT 'INU', '20262003', '노트북·디지털',
           'LG 그램 14인치 · 파우치 포함', 620000, 1320000, 590000,
           '송도 통학용으로 가볍게 사용했습니다. 배터리 컨디션 좋고 충전기·파우치 함께 드려요.',
           '/preview/images/products/04-lg-gram-laptop.jpg', '인천대입구역 1번 출구', 'laptop'
) d
JOIN school sc ON sc.campus_code = d.campus_code
JOIN member m ON m.school_id = sc.id AND m.role = 'STUDENT' AND m.login_id = d.login_id
JOIN student st ON st.member_id = m.id
WHERE NOT EXISTS (SELECT 1 FROM sales existing WHERE existing.school_id = sc.id AND existing.name = d.name);

-- 7-2. 24시간 20% 타임할인 판매글 (2건: 단일 ts 기준으로 ck_sale_discount_time 정확 충족)
INSERT INTO sales (school_id, seller, seller_member_id, category, name, oprice, buyprice, wishprice, detail, discount, starttime, endtime, status, photo1, location, icon, freetime_booking_enabled)
SELECT sc.id, st.unisno, m.id, d.category, d.name, d.oprice, d.buyprice, d.wishprice, d.detail,
       20, t.ts, TIMESTAMPADD(HOUR, 24, t.ts), '판매중', d.photo1, d.location, d.icon, TRUE
FROM (SELECT CURRENT_TIMESTAMP(6) AS ts) t
JOIN (
    SELECT 'INHA' AS campus_code, '20261231' AS login_id, '전공서적' AS category,
           '자료구조 & 알고리즘 전공서적' AS name, 18000 AS oprice, 32000 AS buyprice, 15000 AS wishprice,
           '필기 거의 없는 깨끗한 상태입니다. 인하대 정문이나 정석학술정보관 앞에서 직거래 가능해요.' AS detail,
           '/preview/images/products/01-algorithm-books.jpg' AS photo1, '인하대 정석학술정보관' AS location, 'book' AS icon
    UNION ALL SELECT 'INU', '20262002', '전공서적',
           '운영체제 & 리눅스 시스템 전공교재', 20000, 36000, 16000,
           '밑줄 거의 없는 깔끔한 상태예요. 송도캠퍼스 학산도서관 1층 앞에서 공강 직거래 가능합니다.',
           '/preview/images/products/01-algorithm-books.jpg', '인천대 학산도서관', 'book'
) d ON 1 = 1
JOIN school sc ON sc.campus_code = d.campus_code
JOIN member m ON m.school_id = sc.id AND m.role = 'STUDENT' AND m.login_id = d.login_id
JOIN student st ON st.member_id = m.id
WHERE NOT EXISTS (SELECT 1 FROM sales existing WHERE existing.school_id = sc.id AND existing.name = d.name);

-- -----------------------------------------------------------------------------
-- 8. 캠퍼스 커뮤니티 게시글 (6건) & 댓글 (6건)
-- -----------------------------------------------------------------------------

INSERT INTO board_posts (school_id, category_id, writer, author_member_id, author_name, school_name, title, content)
SELECT sc.id, p.category_id, COALESCE(st.unisno, m.login_id), m.id, m.name, sc.name, p.title, p.content
FROM (
    SELECT 'INHA' AS campus_code, 'admin1' AS login_id, 9 AS category_id,
           '캠퍼스 리마켓 이용 안내' AS title,
           '같은 학교 학생끼리 안전하게 전공서적·실습용품을 직거래하고, 학교 주변 제휴 가게의 실시간 영업 상태와 AI 리뷰 요약을 확인해 보세요!' AS content
    UNION ALL SELECT 'INHA', '20261231', 6,
           '인하대 후문 공강 점심 맛집 추천',
           '이태리부대찌개는 가성비 좋고 양이 많아서 2~3명이 가기 좋고, 혼밥할 때는 양궈푸마라탕 추천해요! 주변 가게 탭에서 AI 리뷰 요약도 바로 볼 수 있네요.'
    UNION ALL SELECT 'INHA', '20261232', 10,
           '기말고사 끝나고 전공책 거래하실 분!',
           '이번 학기 끝나면 자료구조·운영체제 교재 올릴 예정입니다. 중고거래 탭에서 타임할인도 자주 확인해 보세요.'
    UNION ALL SELECT 'INU', 'admin1', 9,
           '인천대 송도캠퍼스 리마켓 이용 안내',
           '인천대학교 재학생끼리 공강 시간을 맞춰 전공서적·실습용품을 안전하게 직거래하고, 인천대입구역·송도타임스페이스 제휴 가게의 AI 리뷰 요약을 확인해 보세요!'
    UNION ALL SELECT 'INU', '20262002', 6,
           '인천대입구역·송도타임스페이스 공강 점심 추천',
           '든든하게 먹고 싶을 땐 압록순대국, 깔끔한 일식 땡길 땐 지츠겐, 팀플 뒤풀이엔 오봉집 추천해요! 주변 가게 탭에서 AI 리뷰 요약도 바로 확인할 수 있네요.'
    UNION ALL SELECT 'INU', '20262003', 10,
           '기말고사 끝나고 송도캠퍼스 전공책 직거래하실 분!',
           '종강 후 전공 교재랑 실습도구 정리할 예정입니다. 마이페이지에 공강 시간표 등록해 두면 겹치는 시간에 원클릭 예약도 가능하네요.'
) p
JOIN school sc ON sc.campus_code = p.campus_code
JOIN member m ON m.login_id = p.login_id
LEFT JOIN student st ON st.member_id = m.id
WHERE NOT EXISTS (SELECT 1 FROM board_posts existing WHERE existing.school_id = sc.id AND existing.title = p.title);

INSERT INTO board_comments (post_id, member_id, author_name, school_name, content)
SELECT bp.post_id, m.id, m.name, sc.name, c.content
FROM (
    SELECT '인하대 후문 공강 점심 맛집 추천' AS post_title, '20261232' AS login_id,
           '저도 이태리부대찌개 자주 가요! 12시 전에 가면 웨이팅 없이 바로 먹을 수 있어요.' AS content
    UNION ALL SELECT '인하대 후문 공강 점심 맛집 추천', '20261234',
           '꿀팁 감사합니다! 오늘 점심에 바로 가봐야겠네요.'
    UNION ALL SELECT '캠퍼스 리마켓 이용 안내', '20261231',
           '학교별로 글이랑 가게가 깔끔하게 분리돼서 보기 편하네요!'
    UNION ALL SELECT '인천대입구역·송도타임스페이스 공강 점심 추천', '20262003',
           '지츠겐 돈까스 저도 최애예요! 11시 반에 맞춰 가면 웨이팅 없이 바로 먹어요.'
    UNION ALL SELECT '인천대입구역·송도타임스페이스 공강 점심 추천', '20262001',
           '좋은 추천 감사해요! 화요일 공강에 압록순대국 바로 가봐야겠네요.'
    UNION ALL SELECT '인천대 송도캠퍼스 리마켓 이용 안내', '20262002',
           '인천대 전용으로 게시글이랑 주변 가게가 분리돼서 보기 훨씬 편하네요!'
) c
JOIN board_posts bp ON bp.title = c.post_title
JOIN member m ON m.role = 'STUDENT' AND m.login_id = c.login_id
JOIN school sc ON sc.id = m.school_id
WHERE NOT EXISTS (
    SELECT 1 FROM board_comments existing
    WHERE existing.post_id = bp.post_id AND existing.member_id = m.id AND existing.content = c.content
);

-- -----------------------------------------------------------------------------
-- 9. 학교 학사·행사·축제 일정 달력 (6건: 실행일 기준 이번 달 노출)
-- -----------------------------------------------------------------------------

INSERT INTO student_campus_events (school_id, author_member_id, title, event_date, category, location, audience)
SELECT sc.id, m.id, e.title, CAST(TIMESTAMPADD(DAY, e.day_offset, CURRENT_DATE) AS DATE),
       e.category, e.location, e.audience
FROM (
    SELECT 'INHA' AS campus_code, '20261234' AS login_id, '전공서적 중고 나눔 장터' AS title, 2 AS day_offset,
           '행사' AS category, '학생회관 앞 광장' AS location, '인하대 재학생 전체' AS audience
    UNION ALL SELECT 'INHA', '20261231', '선배와 함께하는 취업 멘토링', 5,
           '행사', '본관 대강당', '취업 준비 재학생·졸업생'
    UNION ALL SELECT 'INHA', '20261232', '기말고사 응원 간식 나눔 축제', 9,
           '축제', '정석학술정보관 1층 로비', '시험기간 열람실 이용 학생'
    UNION ALL SELECT 'INU', '20262001', '송도캠퍼스 전공서적 나눔 장터', 2,
           '행사', '인천대 학생회관 앞 광장', '인천대 재학생 전체'
    UNION ALL SELECT 'INU', '20262002', '인천대 선배 직무·취업 토크콘서트', 6,
           '행사', '송도캠퍼스 대강당', '취업 준비 재학생·졸업생'
    UNION ALL SELECT 'INU', '20262003', '학산도서관 기말고사 응원 간식 축제', 10,
           '축제', '학산도서관 1층 로비', '시험기간 열람실 이용 학생'
) e
JOIN school sc ON sc.campus_code = e.campus_code
JOIN member m ON m.school_id = sc.id AND m.role = 'STUDENT' AND m.login_id = e.login_id
WHERE NOT EXISTS (
    SELECT 1 FROM student_campus_events existing
    WHERE existing.school_id = sc.id AND existing.title = e.title
);

-- -----------------------------------------------------------------------------
-- 10. 멱등 시드 마커 등록 (Spring Boot 재기동 시 중복 투입 방지)
-- -----------------------------------------------------------------------------

INSERT INTO catalog_meta (name)
SELECT m.name
FROM (
    SELECT 'schools-initial' AS name
    UNION ALL SELECT 'hosted-initial-categories'
    UNION ALL SELECT 'categories-v1'
    UNION ALL SELECT 'presentation-seed-v1'
    UNION ALL SELECT 'presentation-seed-inu-v1'
    UNION ALL SELECT 'student-free-slots-seed-v1'
    UNION ALL SELECT 'student-free-slots-seed-inu-v1'
) m
WHERE NOT EXISTS (SELECT 1 FROM catalog_meta existing WHERE existing.name = m.name);
