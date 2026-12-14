-- =====================================================================
-- [최종 시연용] 사전 데이터 - 기능 구현 여부 표 1~19번 순서 시연
--
-- 실행 순서: schema.sql 실행 직후 같은 DB에 이 파일을 실행
--   mysql -u <계정> -p --default-character-set=utf8mb4 <DB이름> < sql/schema.sql
--   mysql -u <계정> -p --default-character-set=utf8mb4 <DB이름> < sql/presentation-seed.sql
--   (--default-character-set=utf8mb4 를 빼면 한글이 깨짐)
--
-- 날짜는 모두 NOW() 기준 상대값 → 언제 실행해도 진행 중/마감 상태가 같게 만들어짐
-- 비밀번호 해시 = SHA-256(salt + 비밀번호) 소문자 hex (PasswordHasher와 같은 방식)
-- salt는 아이디로 만든 고정값 MD5('yp-seed-' + 아이디) (32자 hex)
-- =====================================================================

-- ---------------------------------------------------------------------
-- 계정 (아이디 / 비밀번호)
--   admin1 / adminpw                       관리자
--   maker1, maker2 / makerpw               메이커 (시연은 maker1)
--   supporter1 ~ supporter6 / supporterpw  서포터 (시연은 supporter1, 나머지는 후원·좋아요 데이터용)
--   user01 ~ user20 / userpw               동시 신청(제공 수량 동시성 제어)용 서포터
-- ---------------------------------------------------------------------
INSERT INTO users (user_id, login_id, password, salt, name, address, usertype, regdate)
SELECT id, login_id, SHA2(CONCAT(MD5(CONCAT('yp-seed-', login_id)), pw), 256), MD5(CONCAT('yp-seed-', login_id)),
       name, address, usertype, NOW() - INTERVAL 60 DAY
FROM (
    SELECT 1 AS id, 'admin1' AS login_id, 'adminpw' AS pw, '관리자' AS name, '서울특별시 중구 세종대로 110' AS address, 'ADMIN' AS usertype
    UNION ALL SELECT 2, 'maker1',     'makerpw',     '김메이커', '대구광역시 중구 동성로 1',         'MAKER'
    UNION ALL SELECT 3, 'maker2',     'makerpw',     '최메이커', '경상북도 포항시 남구 지곡로 80',   'MAKER'
    UNION ALL SELECT 4, 'supporter1', 'supporterpw', '박서포터', '경상북도 구미시 산호대로 30',      'SUPPORTER'
    UNION ALL SELECT 5, 'supporter2', 'supporterpw', '이서포터', '경상북도 구미시 대학로 61',        'SUPPORTER'
    UNION ALL SELECT 6, 'supporter3', 'supporterpw', '정서포터', '부산광역시 해운대구 해운대로 40',  'SUPPORTER'
    UNION ALL SELECT 7, 'supporter4', 'supporterpw', '한서포터', '대전광역시 유성구 대학로 99',      'SUPPORTER'
    UNION ALL SELECT 8, 'supporter5', 'supporterpw', '오서포터', '서울특별시 마포구 월드컵로 240',   'SUPPORTER'
    UNION ALL SELECT 9, 'supporter6', 'supporterpw', '강서포터', '광주광역시 북구 용봉로 77',        'SUPPORTER'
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
-- 프로젝트
--   1 진행 중   maker1 테크·가전 스마트 미니 가습기       → [4] 펀딩 현황 (서포터 5명, 리워드별 신청/남은 수량)
--   2 마감 성공 maker1 푸드      핸드드립 원두 정기배송   → [5] 리뷰 최신순, [18] supporter1 리뷰 작성
--   3 진행 중   maker2 반려동물  반려견 산책 GPS 목걸이   → [19] 동시성 (얼리버드 남은 수량 5개)
--   4 진행 중   maker2 스포츠    캠핑 감성 LED 랜턴       → [13] 마감임박, [15] supporter1 후원 취소
--   5 마감 성공 maker2 홈·리빙   대나무 칫솔 구독         → [9] 달성률 1위
--   6 마감 실패 maker1 디자인    스마트 무드등            → [17] 마감·실패 표시
--   7 진행 중   maker2 테크·가전 무선 충전 패드           → [12] 카테고리 필터 결과 2건 이상
--   8 승인 대기 maker2 스포츠    캠핑용 접이식 의자       → [7] 관리자 거절
--   9 반려      maker1 굿즈      한정판 일러스트 굿즈 세트 → [3] 반려 사유 확인·수정·재신청 (대표 이미지 유지)
--   [1][2]에서 maker1이 새로 등록하는 프로젝트가 [6] 승인, [14] 상세·이미지·후원, [16] 좋아요 대상
-- ---------------------------------------------------------------------
INSERT INTO projects (project_id, user_id, title, description, goal, duration, start_date, approval_status, category_name) VALUES
(1, 2, '스마트 미니 가습기',        '책상 위에 두는 저소음 미니 가습기입니다. 무드등 겸용.',             1000000, 35, NOW() - INTERVAL 10 DAY, 'APPROVED', 'TECH_HOME_APPLIANCES'),
(2, 2, '핸드드립 원두 정기배송',    '매달 로스팅한 스페셜티 원두를 보내드리는 정기배송입니다.',          300000,  14, NOW() - INTERVAL 25 DAY, 'APPROVED', 'FOOD'),
(3, 3, '반려견 산책 GPS 목걸이',    '앱으로 산책 경로와 위치를 확인하는 GPS 목걸이입니다.',              2000000, 30, NOW() - INTERVAL 2 DAY,  'APPROVED', 'PET'),
(4, 3, '캠핑 감성 무선 LED 랜턴',        '3단계 밝기 조절과 충전식 배터리를 갖춘 캠핑 랜턴입니다.',           500000,  10, NOW() - INTERVAL 6 DAY,  'APPROVED', 'SPORTS'),
(5, 3, '대나무 칫솔 구독',          '석 달마다 대나무 칫솔을 보내드리는 구독 서비스입니다.',             200000,  10, NOW() - INTERVAL 20 DAY, 'APPROVED', 'HOME_LIVING'),
(6, 2, '스마트 무드등',             '음악에 맞춰 색이 바뀌는 무드등입니다.',                             1000000, 7,  NOW() - INTERVAL 15 DAY, 'APPROVED', 'DESIGN'),
(7, 3, '무선 충전 패드',            '스마트폰과 이어폰을 함께 올려 두는 15W 무선 충전 패드입니다.',     400000,  21, NOW() - INTERVAL 1 DAY,  'APPROVED', 'TECH_HOME_APPLIANCES'),
(8, 3, '캠핑용 접이식 의자',        '무게 900g의 접이식 캠핑 의자입니다.',                               500000,  20, NULL,                    'PENDING',  'SPORTS'),
(9, 2, '한정판 일러스트 굿즈 세트', '작가 일러스트 엽서와 스티커 세트입니다.',                           300000,  14, NULL,                    'REJECTED', 'GOODS');

-- 반려 사유 (9번)
INSERT INTO reject (project_id, reason, created_at) VALUES
(9, '리워드 구성(엽서 매수, 스티커 크기)이 설명에 구체적으로 적혀 있지 않습니다. 보완 후 재신청해 주세요.', NOW() - INTERVAL 1 DAY);

-- ---------------------------------------------------------------------
-- 리워드 (stock 0 = 무제한)
-- ---------------------------------------------------------------------
INSERT INTO rewards (reward_id, project_id, name, price, description, stock) VALUES
(1,  1, '얼리버드 가습기',        39000,  '가습기 1대 (얼리버드 한정)',        10),
(2,  1, '기본 가습기',            45000,  '가습기 1대',                        0),
(3,  1, '가습기 + 필터 세트',     59000,  '가습기 1대 + 교체 필터 3개',        20),
(4,  2, '1개월 구독',             18000,  '원두 200g x 1회',                   0),
(5,  2, '3개월 구독',             50000,  '원두 200g x 3회',                   0),
(6,  3, '얼리버드 목걸이',        79000,  'GPS 목걸이 1개 (얼리버드 한정)',    5),
(7,  3, '기본 목걸이',            89000,  'GPS 목걸이 1개',                    0),
(8,  4, '랜턴 단품',              35000,  '랜턴 1개',                          0),
(9,  4, '랜턴 2개 세트',          65000,  '랜턴 2개 + 파우치',                 30),
(10, 5, '3개월 구독',             30000,  '칫솔 4개',                          0),
(11, 5, '6개월 구독',             55000,  '칫솔 8개 + 칫솔꽂이',               0),
(12, 6, '무드등 단품',            59000,  '무드등 1개',                        0),
(13, 6, '무드등 2개 세트',        110000, '무드등 2개',                        0),
(14, 7, '충전 패드',              25000,  '충전 패드 1개',                     0),
(15, 7, '충전 패드 2개 세트',     45000,  '충전 패드 2개',                     50),
(16, 8, '의자 1개',               45000,  '접이식 의자 1개',                   0),
(17, 8, '의자 2개 세트',          85000,  '접이식 의자 2개 + 수납 가방',       0),
(18, 9, '엽서 세트',              12000,  '엽서 세트',                         0),
(19, 9, '엽서 + 스티커 세트',     20000,  '엽서와 스티커',                     100);

-- 리워드 대표 이미지 (작은 PNG 2장)
--   1번 얼리버드 가습기: 서포터 다운로드 확인용 / 18번 엽서 세트: [3] 재신청 때 "Enter: 유지"로 이미지 유지 시연
INSERT INTO image (reward_id, name, type, image_data) VALUES
(1,  'humidifier.png', 'image/png', 0x89504E470D0A1A0A0000000D49484452000000A0000000A0080200000004ADF07A0000019E4944415478DAEDDC210EC2401445D15FC28A3018341A8DC5B21C2C168D46D7D4B012140A896D8241904C5F39D7A198CCE1B7495BDA3D9EAFD27C5BD802C0022CC0022CC0022CC080055880055880055880010BB0000BB0000BB0BE6B39E5C5ED0FC7947DBC9C4F2658800558800518B0000BB0000BB0000B306001565A5DC44B58C6F70D57EB4DDBC5DC87BE267F973075829BEB4E640D0ED1020C58800558800558800518B0000BB0000BB0000B306001166001166001166001062CC0022CC0022CC0025CDE171DD36EDBEC1FBAD75B6F8205588005588001DB02C0022CC0022CC0022CC080055880055880055880CB437739C53DF966820558800518B0000BB0000BB0000B306001166001166001166001062CC0022CC0022CC0020C5880055880055880055880010BB000FFA6FBD05BC30C812FE79355FDCB21BAED00658D6F12F0785C5AEDF2F87B23C6B7AABAC7F315F47BDC1F8EE38FABF5A6C9E0A6E8E6017F1A3BF5CEED1CDC767FB3742327B8D528C7D1C603CB952C01062CC0022CC0022CC0020C58800558800558800518B0000BB0000BB0000BB0AAAAEA0DBA1646E9D25FBD360000000049454E44AE426082),
(18, 'postcard.png',   'image/png', 0x89504E470D0A1A0A0000000D49484452000000A0000000A0080200000004ADF07A000001C24944415478DAEDDB318E41411CC7F131710EB55AA3DD6A0FE02C8EE12C0EA0D26AD4AF5639804AA590488442BC65F37EF3F996AC48DE27FF59BC99D1F9742CCAADBA0480055880055880055880010BB0000BB0000BB000031660011660011660011660C0022CC0022CC0022CC080055880055880055880010BB0000BB0000BB0000B306001166001D6E71AFFD71B2F173FAD5DEBD57A6B8205588358A26FCDA693EC4BBCEF0E265880055880010BB0000BB0000BB000031660011660015649BBE1FF9D36BBEEF1C1DFF91470A0EBE3B3C1D2E336699FFE712473A5DBF3558087A19B6A5CE9661B57BAD9C6956EB6B11F3A8A5FB29A1BDFA42136C1265880F3D6E79855DA049B60011660011660B508FCB91BF5015B004CB00916E0C8553A638B960936C14D0E71CC0ECBA809FE2B95A4FDB3694B747F9BB0DDD181FF83FB08E5ED7DCFFC90F59E53E4C986D8A32B57AD17EFD83B9B34F85176BAB03422ED7BB0000BB0000BB0000B306001166001166001166001062CC0022CC0022CC0020C5880055880559A39BAB2EF0E184CB000EB59A3F3E9E82A9860011660011660011660C0022CC0022CC0022CC0800558800558800558800518B0000BB0000BB000EBAE0B4D984F2AC2B82A980000000049454E44AE426082);

-- ---------------------------------------------------------------------
-- 후원 (한 서포터는 한 프로젝트에 한 번, 리워드 하나, 수량 1~10)
--   총 펀딩 금액 / 달성률 / 서포터 수 (관리자 정렬 [9]에서 순서가 서로 다르게 나오도록 구성)
--   1 가습기   338,000 /  33.8% / 5명      2 원두   304,000 / 101.3% / 4명
--   3 목걸이    89,000 /   4.5% / 1명      4 랜턴   400,000 /  80.0% / 3명 (supporter1 취소 후 270,000 / 54.0% / 2명)
--   5 칫솔     225,000 / 112.5% / 2명      6 무드등  59,000 /   5.9% / 1명
--   7 충전패드  95,000 /  23.8% / 2명
-- ---------------------------------------------------------------------
INSERT INTO funds (fund_id, user_id, project_id, reward_id, quantity, date) VALUES
-- 1번 진행 중: 얼리버드 10개 중 6개 판매 → 남은 수량 4개, 필터 세트 20개 중 1개
(1,  5, 1, 1, 2, NOW() - INTERVAL 9 DAY),
(2,  6, 1, 1, 2, NOW() - INTERVAL 8 DAY),
(3,  7, 1, 3, 1, NOW() - INTERVAL 6 DAY),
(4,  8, 1, 1, 2, NOW() - INTERVAL 5 DAY),
(5,  9, 1, 2, 1, NOW() - INTERVAL 3 DAY),
-- 2번 마감 성공: supporter1(6번 후원)은 리뷰 미작성 → [18]에서 작성
(6,  4, 2, 5, 2, NOW() - INTERVAL 23 DAY),
(7,  5, 2, 5, 2, NOW() - INTERVAL 22 DAY),
(8,  6, 2, 4, 3, NOW() - INTERVAL 21 DAY),
(9,  7, 2, 5, 1, NOW() - INTERVAL 20 DAY),
-- 3번 진행 중: 얼리버드는 판매 없음 (동시성 시연 대상)
(10, 5, 3, 7, 1, NOW() - INTERVAL 1 DAY),
-- 4번 진행 중: supporter1(11번 후원) → [15] 후원 취소
(11, 4, 4, 9, 2, NOW() - INTERVAL 5 DAY),
(12, 6, 4, 8, 4, NOW() - INTERVAL 4 DAY),
(13, 8, 4, 9, 2, NOW() - INTERVAL 3 DAY),
-- 5번 마감 성공
(14, 5, 5, 11, 3, NOW() - INTERVAL 17 DAY),
(15, 7, 5, 10, 2, NOW() - INTERVAL 16 DAY),
-- 6번 마감 실패: supporter1 후원 → 후원 내역에 마감·실패 표시
(16, 4, 6, 12, 1, NOW() - INTERVAL 14 DAY),
-- 7번 진행 중
(17, 7, 7, 14, 2, NOW() - INTERVAL 20 HOUR),
(18, 9, 7, 15, 1, NOW() - INTERVAL 10 HOUR);

-- 리뷰: 2번(원두) 3개를 날짜를 달리해 넣어 [5] 최신순 정렬이 보이게 함, 5번(칫솔) 1개
INSERT INTO reviews (fund_id, star, content, date) VALUES
(7,  5, '산미가 적당해서 매일 아침 잘 마시고 있어요.',       NOW() - INTERVAL 9 DAY),
(8,  4, '향은 좋은데 분쇄도가 조금 굵었어요.',               NOW() - INTERVAL 8 DAY),
(9,  5, '포장이 꼼꼼하고 배송도 빨랐습니다.',                NOW() - INTERVAL 7 DAY),
(14, 5, '칫솔 품질이 좋고 칫솔꽂이도 예뻐요.',               NOW() - INTERVAL 5 DAY);

-- 좋아요 (진행 중 프로젝트만): 가습기 4 > 목걸이 3 > 랜턴 2 > 충전 패드 1
INSERT INTO likes (user_id, project_id) VALUES
(5, 1), (6, 1), (7, 1), (8, 1),
(5, 3), (6, 3), (9, 3),
(6, 4), (8, 4),
(9, 7);
