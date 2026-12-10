-- V9: 작품 하나에 관계도 하나 (postgresql/V9와 같은 SQL. 왜 나누는지는 그 파일에 있다).
ALTER TABLE work ADD COLUMN split_map bigint;
ALTER TABLE work ALTER COLUMN id RESTART WITH (SELECT COALESCE(MAX(id), 0) + 1 FROM work);
INSERT INTO work (title, genre, created_at, owner_id, split_map)
SELECT w.title, w.genre, w.created_at, m.owner_id, m.id
FROM map m
JOIN work w ON w.id = m.work_id
WHERE m.id > (SELECT MIN(m2.id) FROM map m2 WHERE m2.work_id = m.work_id);

UPDATE map SET work_id = (SELECT n.id FROM work n WHERE n.split_map = map.id)
WHERE EXISTS (SELECT 1 FROM work n WHERE n.split_map = map.id);

ALTER TABLE work DROP COLUMN split_map;
