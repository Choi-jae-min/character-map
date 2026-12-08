# GitHub Actions에서 npm run build로 만든 dist/를 담아, 작은 Caddy로 정적 파일만 보여준다.
# 서버의 앞단 Caddy가 /api 는 백엔드로, 나머지는 이 컨테이너로 넘긴다.
FROM caddy:2
COPY Caddyfile /etc/caddy/Caddyfile
COPY dist /srv
