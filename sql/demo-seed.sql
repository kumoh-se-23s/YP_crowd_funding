-- =====================================================================
-- [시연용] 사전 데이터 (최종 시연 12/14)
--
-- 실행 순서: schema.sql 실행 직후 같은 DB에 이 파일을 실행
--   mysql -u <계정> -p --default-character-set=utf8mb4 <DB이름> < sql/schema.sql
--   mysql -u <계정> -p --default-character-set=utf8mb4 <DB이름> < sql/demo-seed.sql
--   (--default-character-set=utf8mb4 를 빼면 한글이 깨짐)
--
-- 날짜는 모두 NOW() 기준 상대값 → 언제 실행해도 진행 중/마감 상태가 같게 만들어짐
-- 비밀번호 해시 = SHA-256(salt + 비밀번호) 소문자 hex (PasswordHasher와 같은 방식)
-- salt는 아이디로 만든 고정값 MD5('yp-seed-' + 아이디) (32자 hex)
-- =====================================================================

-- ---------------------------------------------------------------------
-- 계정 (아이디 / 비밀번호)
--   admin1 / adminpw                    관리자
--   maker1, maker2 / makerpw            메이커
--   supporter1 ~ supporter4 / supporterpw  서포터
--   user01 ~ user20 / userpw            동시 신청(제공 수량 동시성 제어)용 서포터 (ConcurrencyCliRunner)
-- ---------------------------------------------------------------------
INSERT INTO users (user_id, login_id, password, salt, name, address, usertype, regdate)
SELECT id, login_id, SHA2(CONCAT(MD5(CONCAT('yp-seed-', login_id)), pw), 256), MD5(CONCAT('yp-seed-', login_id)),
       name, address, usertype, NOW() - INTERVAL 60 DAY
FROM (
    SELECT 1 AS id, 'admin1' AS login_id, 'adminpw' AS pw, '관리자' AS name, '서울특별시 중구 세종대로 110' AS address, 'ADMIN' AS usertype
    UNION ALL SELECT 2, 'maker1',     'makerpw',     '김메이커', '대구광역시 중구 동성로 1',           'MAKER'
    UNION ALL SELECT 3, 'maker2',     'makerpw',     '최메이커', '경상북도 포항시 남구 지곡로 80',     'MAKER'
    UNION ALL SELECT 4, 'supporter1', 'supporterpw', '박서포터', '경상북도 구미시 산호대로 30',        'SUPPORTER'
    UNION ALL SELECT 5, 'supporter2', 'supporterpw', '이서포터', '경상북도 구미시 대학로 61',          'SUPPORTER'
    UNION ALL SELECT 6, 'supporter3', 'supporterpw', '정서포터', '부산광역시 해운대구 해운대로 40',    'SUPPORTER'
    UNION ALL SELECT 7, 'supporter4', 'supporterpw', '한서포터', '대전광역시 유성구 대학로 99',        'SUPPORTER'
) AS seed_users;

-- 동시 신청 계정 user01 ~ user20 (user_id 101 ~ 120)
INSERT INTO users (user_id, login_id, password, salt, name, address, usertype, regdate)
WITH RECURSIVE n AS (SELECT 1 AS i UNION ALL SELECT i + 1 FROM n WHERE i < 20)
SELECT 100 + i,
       CONCAT('user', LPAD(i, 2, '0')),
       SHA2(CONCAT(MD5(CONCAT('yp-seed-user', LPAD(i, 2, '0'))), 'userpw'), 256),
       MD5(CONCAT('yp-seed-user', LPAD(i, 2, '0'))),
       CONCAT('서포터', LPAD(i, 2, '0')),
       '경상북도 구미시 대학로 61',
       'SUPPORTER',
       NOW() - INTERVAL 30 DAY
FROM n;

-- ---------------------------------------------------------------------
-- 프로젝트 (카테고리 7종 사용 → 카테고리 검색 시연 가능)
--   1 진행 중   maker1 테크·가전   초경량 티타늄 텀블러      → 후원·좋아요·이미지 다운로드·검색("텀블러")
--   2 진행 중   maker1 푸드        수제 원두 드립백 세트     → 후원 취소 시연 (supporter2 후원 내역 있음)
--   3 진행 중   maker2 반려동물    반려동물 자동 급식기      → 동시성 시연 (얼리버드 남은 수량 5개)
--   4 마감 성공 maker2 홈·리빙     친환경 대나무 칫솔 구독   → 리뷰·별점 작성 시연 (supporter1 미작성)
--   5 마감 실패 maker1 디자인      스마트 무드등             → 마감·실패 상태 표시
--   6 승인 대기 maker1 테크·가전   휴대용 미니 빔프로젝터    → 관리자 승인 시연
--   7 승인 대기 maker2 스포츠      캠핑용 초경량 접이식 의자 → 관리자 거절 시연
--   8 반려      maker1 굿즈        한정판 일러스트 굿즈 세트 → 메이커 반려 사유 확인·수정·재신청 시연
-- ---------------------------------------------------------------------
INSERT INTO projects (project_id, user_id, title, description, goal, duration, start_date, approval_status, category_name) VALUES
(1, 2, '초경량 티타늄 텀블러',      '무게 180g의 티타늄 이중 진공 텀블러입니다. 보온 12시간, 보냉 24시간.', 1000000, 30, NOW() - INTERVAL 5 DAY,  'APPROVED', 'TECH_HOME_APPLIANCES'),
(2, 2, '수제 원두 드립백 세트',     '로스터리에서 매주 볶은 원두로 만든 드립백 세트입니다.',                300000,  14, NOW() - INTERVAL 3 DAY,  'APPROVED', 'FOOD'),
(3, 3, '반려동물 자동 급식기',      '앱으로 급식 시간과 양을 조절하는 자동 급식기입니다.',                  2000000, 30, NOW() - INTERVAL 2 DAY,  'APPROVED', 'PET'),
(4, 3, '친환경 대나무 칫솔 구독',   '석 달마다 대나무 칫솔을 보내드리는 구독 서비스입니다.',                200000,  10, NOW() - INTERVAL 20 DAY, 'APPROVED', 'HOME_LIVING'),
(5, 2, '스마트 무드등',             '음악에 맞춰 색이 바뀌는 무드등입니다.',                                1000000, 7,  NOW() - INTERVAL 15 DAY, 'APPROVED', 'DESIGN'),
(6, 2, '휴대용 미니 빔프로젝터',    '손바닥 크기의 휴대용 빔프로젝터입니다.',                               1500000, 30, NULL,                    'PENDING',  'TECH_HOME_APPLIANCES'),
(7, 3, '캠핑용 초경량 접이식 의자', '무게 900g의 접이식 캠핑 의자입니다.',                                  500000,  20, NULL,                    'PENDING',  'SPORTS'),
(8, 2, '한정판 일러스트 굿즈 세트', '작가 일러스트 엽서와 스티커 세트입니다.',                              300000,  14, NULL,                    'REJECTED', 'GOODS');

-- 반려 사유 (8번)
INSERT INTO reject (project_id, reason, created_at) VALUES
(8, '리워드 구성(엽서 매수, 스티커 크기)이 설명에 구체적으로 적혀 있지 않습니다. 보완 후 재신청해 주세요.', NOW() - INTERVAL 1 DAY);

-- ---------------------------------------------------------------------
-- 리워드 (stock 0 = 무제한)
-- ---------------------------------------------------------------------
INSERT INTO rewards (reward_id, project_id, name, price, description, stock) VALUES
(1,  1, '얼리버드 텀블러',        35000, '텀블러 1개 (얼리버드 한정)',         3),
(2,  1, '기본 텀블러',            40000, '텀블러 1개',                         0),
(3,  1, '커플 세트',              75000, '텀블러 2개 + 각인 서비스',           10),
(4,  2, '드립백 10개입',          15000, '드립백 10개',                        0),
(5,  2, '드립백 30개입',          39000, '드립백 30개 + 전용 머그',            50),
(6,  3, '얼리버드 급식기',        89000, '급식기 1대 (얼리버드 한정)',         5),
(7,  3, '기본 급식기',            99000, '급식기 1대',                         0),
(8,  4, '3개월 구독',             30000, '칫솔 4개',                           0),
(9,  4, '6개월 구독',             55000, '칫솔 8개 + 칫솔꽂이',                0),
(10, 5, '무드등 단품',            59000, '무드등 1개',                         0),
(11, 5, '무드등 2개 세트',        110000, '무드등 2개',                        0),
(12, 6, '얼리버드 빔프로젝터',    129000, '빔프로젝터 1대 (얼리버드 한정)',    20),
(13, 6, '기본 빔프로젝터',        149000, '빔프로젝터 1대',                    0),
(14, 7, '의자 1개',               45000, '접이식 의자 1개',                    0),
(15, 7, '의자 2개 세트',          85000, '접이식 의자 2개 + 수납 가방',        0),
(16, 8, '엽서 세트',              12000, '엽서 세트',                          0),
(17, 8, '엽서 + 스티커 세트',     20000, '엽서와 스티커',                      100);

-- 리워드 대표 이미지 (작은 PNG 2장 → 서포터 쪽 다운로드 시연용. 큰 이미지는 시연 중 메이커가 직접 등록)
INSERT INTO image (reward_id, name, type, image_data) VALUES
(1, 'tumbler.png', 'image/png', 0x89504E470D0A1A0A0000000D49484452000000A0000000A0080200000004ADF07A0000019E4944415478DAEDDC210EC2401445D15FC28A3018341A8DC5B21C2C168D46D7D4B012140A896D8241904C5F39D7A198CCE1B7495BDA3D9EAFD27C5BD802C0022CC0022CC0022CC080055880055880055880010BB0000BB0000BB0BE6B39E5C5ED0FC7947DBC9C4F2658800558800518B0000BB0000BB0000B306001565A5DC44B58C6F70D57EB4DDBC5DC87BE267F973075829BEB4E640D0ED1020C58800558800558800518B0000BB0000BB0000B306001166001166001166001062CC0022CC0022CC0025CDE171DD36EDBEC1FBAD75B6F8205588005588001DB02C0022CC0022CC0022CC080055880055880055880CB437739C53DF966820558800518B0000BB0000BB0000B306001166001166001166001062CC0022CC0022CC0020C5880055880055880055880010BB000FFA6FBD05BC30C812FE79355FDCB21BAED00658D6F12F0785C5AEDF2F87B23C6B7AABAC7F315F47BDC1F8EE38FABF5A6C9E0A6E8E6017F1A3BF5CEED1CDC767FB3742327B8D528C7D1C603CB952C01062CC0022CC0022CC0020C58800558800558800518B0000BB0000BB0000BB0AAAAEA0DBA1646E9D25FBD360000000049454E44AE426082),
(4, 'dripbag.png', 'image/png', 0x89504E470D0A1A0A0000000D49484452000000A0000000A0080200000004ADF07A000001C24944415478DAEDDB318E41411CC7F131710EB55AA3DD6A0FE02C8EE12C0EA0D26AD4AF5639804AA590488442BC65F37EF3F996AC48DE27FF59BC99D1F9742CCAADBA0480055880055880055880010BB0000BB0000BB000031660011660011660011660C0022CC0022CC0022CC080055880055880055880010BB0000BB0000BB0000B306001166001D6E71AFFD71B2F173FAD5DEBD57A6B8205588358A26FCDA693EC4BBCEF0E265880055880010BB0000BB0000BB000031660011660015649BBE1FF9D36BBEEF1C1DFF91470A0EBE3B3C1D2E336699FFE712473A5DBF3558087A19B6A5CE9661B57BAD9C6956EB6B11F3A8A5FB29A1BDFA42136C1265880F3D6E79855DA049B60011660011660B508FCB91BF5015B004CB00916E0C8553A638B960936C14D0E71CC0ECBA809FE2B95A4FDB3694B747F9BB0DDD181FF83FB08E5ED7DCFFC90F59E53E4C986D8A32B57AD17EFD83B9B34F85176BAB03422ED7BB0000BB0000BB0000B306001166001166001166001062CC0022CC0022CC0020C5880055880559A39BAB2EF0E184CB000EB59A3F3E9E82A9860011660011660011660C0022CC0022CC0022CC0800558800558800558800518B0000BB0000BB000EBAE0B4D984F2AC2B82A980000000049454E44AE426082);

-- ---------------------------------------------------------------------
-- 후원 (한 서포터는 한 프로젝트에 한 번, 리워드 하나, 수량 1~10)
-- ---------------------------------------------------------------------
INSERT INTO funds (fund_id, user_id, project_id, reward_id, quantity, date) VALUES
-- 1번 진행 중: 얼리버드 3개 중 1개 판매 → 남은 수량 2개
(1,  5, 1, 1, 1, NOW() - INTERVAL 4 DAY),
(2,  6, 1, 2, 2, NOW() - INTERVAL 3 DAY),
-- 2번 진행 중: supporter2가 후원 → 후원 취소 시연
(3,  5, 2, 5, 1, NOW() - INTERVAL 2 DAY),
(4,  7, 2, 4, 3, NOW() - INTERVAL 1 DAY),
-- 3번 진행 중: 후원 없음 (동시성 시연 대상, 얼리버드 남은 수량 5개)
-- 4번 마감 성공: 110,000 + 90,000 + 30,000 = 230,000 ≥ 목표 200,000
(5,  4, 4, 9, 2, NOW() - INTERVAL 18 DAY),
(6,  5, 4, 8, 3, NOW() - INTERVAL 17 DAY),
(7,  6, 4, 8, 1, NOW() - INTERVAL 16 DAY),
-- 5번 마감 실패: 59,000 + 110,000 = 169,000 < 목표 1,000,000
(8,  4, 5, 10, 1, NOW() - INTERVAL 14 DAY),
(9,  7, 5, 11, 1, NOW() - INTERVAL 13 DAY);

-- 후원 취소 이력 (1번 프로젝트: supporter4가 후원했다가 취소)
INSERT INTO canceled_funds (user_id, project_id, reward_id, quantity, content, cancel_date) VALUES
(7, 1, 3, 1, '다른 색상으로 다시 구매 예정', NOW() - INTERVAL 2 DAY);

-- 리뷰 (4번 마감 성공) - supporter2, supporter3 작성 / supporter1은 미작성 → 시연에서 작성
INSERT INTO reviews (fund_id, star, content, date) VALUES
(6, 5, '칫솔 품질이 좋고 배송도 빨랐어요.', NOW() - INTERVAL 8 DAY),
(7, 4, '대나무 손잡이가 마음에 듭니다. 칫솔모가 조금 단단해요.', NOW() - INTERVAL 7 DAY);

-- 좋아요
INSERT INTO likes (user_id, project_id) VALUES
(4, 1), (5, 1), (6, 1), (5, 3), (6, 4);
