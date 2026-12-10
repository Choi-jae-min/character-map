-- dev 관계도 지우기: 미리보기에서 고른 번호만, 한 트랜잭션으로 (dev-remove-maps.sh가 psql -1로 돌린다).
-- :ids 관계도 번호, :work_ids 작품 번호 (쉼표 목록, 비면 -1). 그 사이에 새로 생긴 관계도·작품은 건드리지 않는다.
-- 지우는 것: 관계도와 그 시점·인물 카드(사진 포함)·카드 소속·관계·소속·공동작업자·초대·연산 기록, 그리고 고른 작품.
-- 남기는 것: 계정, 로그인 토큰, 운영자 기록(admin_log, admin_removal). 외래 키가 없는 기록 표라 같이 지워지지 않는다.
-- 고른 작품을 아직 다른(새로 생긴) 관계도가 가리키면 그 작품은 남긴다.
DELETE FROM card_affiliation WHERE card_id IN (SELECT c.id FROM character_card c
    JOIN snapshot s ON s.id = c.snapshot_id WHERE s.map_id IN (:ids));
DELETE FROM character_card WHERE snapshot_id IN (SELECT id FROM snapshot WHERE map_id IN (:ids));
DELETE FROM relation_line WHERE snapshot_id IN (SELECT id FROM snapshot WHERE map_id IN (:ids));
DELETE FROM snapshot WHERE map_id IN (:ids);
DELETE FROM affiliation WHERE map_id IN (:ids);
DELETE FROM map_member WHERE map_id IN (:ids);
DELETE FROM invite WHERE map_id IN (:ids);
DELETE FROM map_op WHERE map_id IN (:ids);
DELETE FROM map WHERE id IN (:ids);
DELETE FROM work WHERE id IN (:work_ids) AND NOT EXISTS (SELECT 1 FROM map m WHERE m.work_id = work.id);
