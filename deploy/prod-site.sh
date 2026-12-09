#!/usr/bin/env bash
# 운영 사이트 Caddy 설정 조각을 표준 출력으로 낸다. deploy.sh prod가 env/caddy/prod-site.caddy로 쓴다.
#   ./prod-site.sh <PROD_HOST>
# 서버·AWS를 건드리지 않아서 로컬에서 그대로 돌려 볼 수 있다 (deploy/test/caddy-check.sh).
set -euo pipefail
host="${1:?사용법: ./prod-site.sh <PROD_HOST>}"
cat <<CADDY
${host} {
	# 요청 본문 상한. dev와 같은 조각(deploy/caddy/Caddyfile의 body_limits)을 쓴다: 사진 2,000,000바이트, 그 밖 64KiB, 넘으면 413.
	import body_limits
	handle /api/* {
		reverse_proxy backend-prod:8080
	}
	handle /ws/* {
		reverse_proxy backend-prod:8080
	}
	handle {
		reverse_proxy web-prod:80
	}
}
CADDY
