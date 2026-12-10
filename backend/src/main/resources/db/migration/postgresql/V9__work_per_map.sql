-- V9: 작품 하나에 관계도 하나 (2026-12-10 결정: 같은 이름이어도 만들 때마다 따로인 작품).
--
-- 왜: V8은 작성자마다만 나눠서, 같은 작성자의 관계도 여럿이 작품 한 줄을 같이 가리킬 수 있었다
-- (작품 페이지의 "이 작품으로 새 관계도"). 그러면 한 관계도에서 작품 이름을 고치면 다른 관계도의 이름도 바뀐다.
-- 그래서 한 작품을 가리키는 관계도가 여럿이면, 가장 먼저 만든 관계도(가장 작은 map.id)만 원래 작품에 두고
-- 나머지 관계도마다 같은 이름·장르·만든 때·주인(관계도 작성자)으로 작품을 새로 만들어 옮긴다.
-- 관계도·시점·카드·멤버·공개 범위·숨김(hidden_at)은 그대로다. 작품 번호만 바뀐다.
-- 앞으로는 MapService가 이미 관계도가 붙은 작품으로 관계도를 만들면 새 작품을 따로 만든다.
-- 되돌리기: 이 파일 전에 deploy.sh가 남긴 pg_dump로 되살린다 (deploy/README.md "DB 표 바꾸기").
ALTER TABLE work ADD COLUMN split_map bigint;
SELECT setval(pg_get_serial_sequence('work', 'id'), (SELECT COALESCE(MAX(id), 0) + 1 FROM work), false);
INSERT INTO work (title, genre, created_at, owner_id, split_map)
SELECT w.title, w.genre, w.created_at, m.owner_id, m.id
FROM map m
JOIN work w ON w.id = m.work_id
WHERE m.id > (SELECT MIN(m2.id) FROM map m2 WHERE m2.work_id = m.work_id);

UPDATE map SET work_id = (SELECT n.id FROM work n WHERE n.split_map = map.id)
WHERE EXISTS (SELECT 1 FROM work n WHERE n.split_map = map.id);

ALTER TABLE work DROP COLUMN split_map;
