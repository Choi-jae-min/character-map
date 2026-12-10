-- dev 관계도 지우기 미리보기: 지울 줄 수를 표마다 센다 (아무것도 바꾸지 않음).
-- dev-remove-maps.sh가 psql로 돌린다. :ids 관계도 번호, :work_ids 작품 번호 (쉼표 목록, 비면 -1).
-- 남기는 표: account, account_token, admin_log, admin_removal, flyway_schema_history.
SELECT 'map' AS tbl, COUNT(*) AS n FROM map WHERE id IN (:ids)
UNION ALL SELECT 'snapshot', COUNT(*) FROM snapshot WHERE map_id IN (:ids)
UNION ALL SELECT 'character_card', COUNT(*) FROM character_card WHERE snapshot_id IN (SELECT id FROM snapshot WHERE map_id IN (:ids))
UNION ALL SELECT 'character_card(photo)', COUNT(*) FROM character_card WHERE photo_type IS NOT NULL
    AND snapshot_id IN (SELECT id FROM snapshot WHERE map_id IN (:ids))
UNION ALL SELECT 'card_affiliation', COUNT(*) FROM card_affiliation WHERE card_id IN (SELECT c.id FROM character_card c
    JOIN snapshot s ON s.id = c.snapshot_id WHERE s.map_id IN (:ids))
UNION ALL SELECT 'relation_line', COUNT(*) FROM relation_line WHERE snapshot_id IN (SELECT id FROM snapshot WHERE map_id IN (:ids))
UNION ALL SELECT 'affiliation', COUNT(*) FROM affiliation WHERE map_id IN (:ids)
UNION ALL SELECT 'map_member', COUNT(*) FROM map_member WHERE map_id IN (:ids)
UNION ALL SELECT 'invite', COUNT(*) FROM invite WHERE map_id IN (:ids)
UNION ALL SELECT 'map_op', COUNT(*) FROM map_op WHERE map_id IN (:ids)
UNION ALL SELECT 'work', COUNT(*) FROM work WHERE id IN (:work_ids)
UNION ALL SELECT 'keep:account', COUNT(*) FROM account
UNION ALL SELECT 'keep:admin_log', COUNT(*) FROM admin_log
UNION ALL SELECT 'keep:admin_removal', COUNT(*) FROM admin_removal;
