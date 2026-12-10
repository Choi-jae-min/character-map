-- V8: 작품마다 주인 (2026-12-10 결정: 같은 이름이어도 만들 때마다 따로인 작품, 정보는 주인·공동작업자만 고침).
--
-- 왜 나누나: V8 전에는 작품 한 줄을 여러 회원의 관계도가 같이 가리킬 수 있었다 (작품 페이지에서 "이 작품으로 새 관계도").
-- 그대로 주인을 하나 정하면 그 주인과 공동작업자가 다른 회원 관계도의 작품 이름까지 바꿀 수 있다 (권한이 새어 나감).
-- 그래서 관계도 주인마다 작품을 나눠서, 한 작품을 가리키는 관계도는 모두 작품 주인의 것이 되게 한다.
--   1) 주인 = 그 작품을 가리키는 가장 먼저 만든 관계도(가장 작은 map.id)의 작성자.
--   2) 다른 작성자의 관계도마다(작성자별로 하나) 같은 이름·장르·만든 때로 작품을 새로 만들고 그 관계도들을 옮긴다.
--      관계도·시점·카드·멤버·공개 범위·숨김(hidden_at)은 그대로다. 작품 번호만 바뀐다.
--   3) 관계도가 하나도 없던 작품은 주인을 알 수 없어 비워 둔다 (아무도 고치지 못함, 운영자 강제 삭제만 가능).
-- 앞으로는 MapService가 남의 작품으로 관계도를 만들면 내 작품을 따로 만들어서 이 규칙이 유지된다.
-- 되돌리기: 이 파일 전에 deploy.sh가 남긴 pg_dump로 되살린다 (deploy/README.md "DB 표 바꾸기").
ALTER TABLE work ADD COLUMN owner_id bigint;
ALTER TABLE work ADD CONSTRAINT fk_work_owner FOREIGN KEY (owner_id) REFERENCES account (id);
CREATE INDEX ix_work_owner ON work (owner_id);

-- 1) 가장 먼저 만든 관계도의 작성자
UPDATE work SET owner_id = (
    SELECT m.owner_id FROM map m
    WHERE m.id = (SELECT MIN(m2.id) FROM map m2 WHERE m2.work_id = work.id)
);

-- 2) 다른 작성자의 관계도는 작성자마다 작품을 따로
ALTER TABLE work ADD COLUMN split_from bigint;
-- 새 작품 번호가 예전 번호와 겹치지 않게 (예전에 번호를 직접 넣은 줄이 있을 수 있다)
SELECT setval(pg_get_serial_sequence('work', 'id'), (SELECT COALESCE(MAX(id), 0) + 1 FROM work), false);
INSERT INTO work (title, genre, created_at, owner_id, split_from)
SELECT w.title, w.genre, w.created_at, p.owner_id, w.id
FROM (SELECT DISTINCT work_id, owner_id FROM map) p
JOIN work w ON w.id = p.work_id
WHERE p.owner_id <> w.owner_id;

UPDATE map SET work_id = (
    SELECT n.id FROM work n WHERE n.split_from = map.work_id AND n.owner_id = map.owner_id
)
WHERE EXISTS (SELECT 1 FROM work n WHERE n.split_from = map.work_id AND n.owner_id = map.owner_id);

ALTER TABLE work DROP COLUMN split_from;
