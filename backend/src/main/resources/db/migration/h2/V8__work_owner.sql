-- V8: 작품마다 주인 (postgresql/V8과 같은 SQL. 왜 나누는지는 그 파일에 있다).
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
ALTER TABLE work ALTER COLUMN id RESTART WITH (SELECT COALESCE(MAX(id), 0) + 1 FROM work);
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
