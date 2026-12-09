-- 부하 시험용 (로컬 빈 DB에만, 운영·dev DB에 넣지 마세요). 회원 102명, 관계도 34개(작성자+2명), 공개 관계도 1개(사진 10장)
\set ON_ERROR_STOP on
INSERT INTO account (username, role, created_at, password_hash, email, email_verified_at, age_confirmed, terms_version, terms_agreed_at, auth_version)
SELECT 'lu' || lpad(i::text, 3, '0'), 'USER', now(), :'hash', 'lu' || i || '@example.com', now(), true, '2026-12-09-draft', now(), 0
FROM generate_series(1, 102) i;
INSERT INTO work (title, genre, created_at) VALUES ('부하 시험 작품', '기타', now());
INSERT INTO map (work_id, owner_id, visibility, created_at, updated_at, version)
SELECT (SELECT max(id) FROM work), (SELECT id FROM account WHERE username = 'lu' || lpad((g*3+1)::text, 3, '0')),
       CASE WHEN g = 0 THEN 'PUBLIC' ELSE 'PRIVATE' END, now(), now(), 0
FROM generate_series(0, 33) g;
CREATE TEMP TABLE lm AS SELECT id, row_number() OVER (ORDER BY id) - 1 AS g FROM map WHERE work_id = (SELECT max(id) FROM work);
INSERT INTO map_member (map_id, account_id, joined_at, seat)
SELECT lm.id, (SELECT id FROM account WHERE username = 'lu' || lpad((lm.g*3+1+s)::text, 3, '0')), now(), s
FROM lm, generate_series(1, 2) s;
INSERT INTO snapshot (name, relations_text, sort_order, updated_at, map_id) SELECT '1부', '', 0, now(), id FROM lm;
-- 인물 10명, 관계 12개
INSERT INTO character_card (name, x, y, snapshot_id, photo, photo_type, photo_version)
SELECT '인물' || c, (c % 5) * 220, (c / 5) * 160, s.id,
       CASE WHEN lm.g = 0 THEN convert_to(repeat('j', 30000), 'UTF8') END, CASE WHEN lm.g = 0 THEN 'image/jpeg' END, CASE WHEN lm.g = 0 THEN 1 END
FROM snapshot s JOIN lm ON lm.id = s.map_id, generate_series(0, 9) c;
INSERT INTO relation_line (color, from_name, kind, label, sort_order, starred, status, to_name, snapshot_id)
SELECT 'blue', '인물' || (r % 10), 'one', '관계' || r, r, false, 'open', '인물' || ((r + 3) % 10), s.id
FROM snapshot s JOIN lm ON lm.id = s.map_id, generate_series(0, 11) r;
SELECT (SELECT count(*) FROM account WHERE username LIKE 'lu%') accounts, (SELECT count(*) FROM lm) maps, (SELECT count(*) FROM map_member) members;
SELECT s.id AS public_snapshot, lm.id AS public_map FROM lm JOIN snapshot s ON s.map_id = lm.id WHERE lm.g = 0;
