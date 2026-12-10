-- V7: 강제 삭제 기록에 실제로 지운 범위 (postgresql/V7과 같다. 설명은 그 파일에 있다).
ALTER TABLE admin_removal ADD COLUMN scope varchar(500);
