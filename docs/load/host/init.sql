-- 로컬 측정용: deploy.sh가 만드는 것과 같은 사용자·데이터베이스 (비밀번호는 측정용 값)
CREATE ROLE cm_dev LOGIN PASSWORD 'cm-dev-local';
CREATE ROLE cm_prod LOGIN PASSWORD 'cm-prod-local';
CREATE DATABASE charactermap_dev OWNER cm_dev;
CREATE DATABASE charactermap_prod OWNER cm_prod;
