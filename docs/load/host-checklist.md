# 배포 뒤 호스트 실측 체크리스트 (읽기만)

[verify.md](verify.md) 1절의 결론은 **조건부**예요: "컨테이너만 보면 가장 나쁜 경우 1234MiB라 t4g.small(2GiB)에 들어오지만, OS 몫·스왑·Graviton CPU·CPU 크레딧은 재지 못했다." 이 체크리스트는 배포 뒤 실제 서버에서 그 빈칸을 채우는 방법이에요.

- 모든 명령은 **읽기만** 해요. 서비스를 다시 켜거나 설정을 바꾸지 않아요.
- 증설(t4g.medium 등 유료 변경)은 **사용자가 결정해요.** 이 문서는 판단 자료를 모으는 데까지예요. 숫자 하나가 기준을 넘었다고 자동으로 증설하지 않아요.

## 언제 재나

| 때 | 왜 |
|---|---|
| 배포 직후 10분 | 가만히 있을 때의 바닥값 |
| 평소 쓰는 시간에 30분 (사람이 실제로 편집·보기 중) | 쓰는 동안의 값 |
| 하루 뒤 같은 시간 | 크레딧 흐름, 메모리가 계속 오르는지 |

## 명령과 기준

서버 접속은 SSM 세션(`aws ssm start-session --target <EC2_INSTANCE_ID>`)으로 해요. 22번 포트는 열지 않아요.

### 1. 메모리: `free -m`

```
free -m
```

| 보는 칸 | 좋음 | 주의 | 나쁨 |
|---|---|---|---|
| Mem `available` | 500MiB 넘음 | 250~500MiB | 250MiB 아래 |
| Mem `used` (가만히) | 1.1GiB 아래 | 1.1~1.4GiB | 1.4GiB 넘음 |
| Swap `used` | 거의 0 | 늘었지만 아래 2번(si/so)은 0 | 계속 늘어남 |

- `used`만 보지 말고 `available`을 같이 봐요. 리눅스는 남는 메모리를 캐시로 써서 `used`가 커 보여도 괜찮을 수 있어요.

### 2. 스왑이 실제로 오가는지: `vmstat`

```
vmstat 5 12      # 5초마다 1분
```

| 보는 칸 | 좋음 | 나쁨 |
|---|---|---|
| `si`, `so` (스왑 읽기·쓰기 KB/s) | 대부분 0 | 쓰는 동안 0이 아닌 값이 계속 나옴 |
| `wa` (I/O 기다림 %) | 한 자리 | 10 넘음이 계속 |
| `r` (실행 대기) | 2 이하 (vCPU 2개) | 4 넘음이 계속 |

- 스왑 used가 있어도 `si/so`가 0이면 예전에 내려간 페이지가 남은 것뿐이라 괜찮아요. **si/so가 계속 0이 아니면** 메모리가 모자란 거예요.

### 3. 컨테이너별: `docker stats`

```
cd /srv/character-map && docker stats --no-stream
```

| 보는 것 | 기준 |
|---|---|
| backend-dev·backend-prod `MEM USAGE / LIMIT` | 640MiB 상한의 85%(약 545MiB)를 넘는 것이 계속되면 주의. 측정에서는 부하 때 약 520MiB |
| postgres | 측정 최대 112MiB. 300MiB 넘으면 원인 확인 |
| `CPU %` | 백엔드 하나가 150% 넘음이 계속되면 2 vCPU를 혼자 거의 쓰는 것 |
| 재시작 | `docker ps`의 STATUS가 방금 켜짐(`Up 2 minutes`)인데 배포가 없었으면 메모리 초과(OOM)를 의심: `docker inspect -f '{{.State.OOMKilled}}' <이름>` |

### 4. CPU와 크레딧: CloudWatch

t4g는 CPU 크레딧을 써요. t4g.small은 기준선이 vCPU당 20%이고, 시간당 24크레딧을 모아 최대 576까지 쌓아요. 모드가 `unlimited`(t4g 기본)면 크레딧이 바닥나도 느려지지 않는 대신 **초과분이 요금으로 나가요.**

내 컴퓨터에서 (읽기 권한만 있으면 돼요):

```
ID=<EC2_INSTANCE_ID>
aws ec2 describe-instance-credit-specifications --instance-ids $ID --region ap-northeast-2
for m in CPUUtilization CPUCreditBalance CPUSurplusCreditBalance CPUSurplusCreditsCharged; do
  aws cloudwatch get-metric-statistics --region ap-northeast-2 --namespace AWS/EC2 --metric-name $m \
    --dimensions Name=InstanceId,Value=$ID --period 3600 --statistics Average Minimum Maximum \
    --start-time "$(date -u -d '-24 hours' +%FT%TZ)" --end-time "$(date -u +%FT%TZ)" \
    --query 'sort_by(Datapoints,&Timestamp)[].[Timestamp,Average,Minimum,Maximum]' --output text
done
```

| 지표 | 좋음 | 주의 | 나쁨 |
|---|---|---|---|
| `CPUUtilization` 하루 평균 | 20% 아래 (기준선 안) | 20~40% | 40% 넘음 |
| `CPUCreditBalance` | 유지되거나 오름 | 하루 동안 꾸준히 줄어듦 | 0 근처 |
| `CPUSurplusCreditsCharged` (unlimited) | 0 | 가끔 0이 아님 | 매일 쌓임 (= 추가 요금) |

### 5. 응답 지연 p95

서버에서 로그를 바꾸지 않고, 사용자 쪽에서 가벼운 읽기 요청 30번으로 재요. 공개 관계도가 있으면 그것으로, 없으면 `/api/auth/me`로 해요.

```
URL=https://<사이트 주소>/api/maps/<공개 관계도 id>/brief
for i in $(seq 30); do curl -s -o /dev/null -w '%{time_total}\n' "$URL"; sleep 1; done | sort -n | awk '{a[NR]=$1} END {print "p50", a[int(NR*0.5)], "p95", a[int(NR*0.95)]}'
```

- dev 입구가 잠겨 있으면(기본) `-u 사용자:비밀번호`가 필요해요.
- 같은 명령을 가만히 있을 때와 쓰는 동안 한 번씩 돌려 비교해요.

| p95 | 판단 |
|---|---|
| 300ms 아래 | 좋음 |
| 300ms~1s | 주의 (측정에서 둘 다 부하일 때 저장 p95가 약 450ms) |
| 1s 넘음 | 나쁨 |

## 함께 보고 판단하기

숫자 하나로 정하지 않아요. 아래처럼 **원인이 같은 쪽을 가리키는지** 봐요.

| 보이는 것 | 뜻 | 먼저 할 것 (무료) | 그래도 안 되면 (사용자 결정) |
|---|---|---|---|
| available 낮음 + **si/so 계속** + p95 나쁨 | 메모리가 모자라서 느림 | 어느 컨테이너가 큰지 `docker stats`로 확인. dev를 쓰지 않는 시간엔 dev 백엔드를 멈추는 것도 방법 | t4g.medium(서울 월 약 +$15.18), 또는 dev를 다른 곳으로 |
| available 낮음, si/so 0, p95 좋음 | 캐시가 메모리를 채운 것뿐 | 지켜보기 | 없음 |
| CPU 높음 + 크레딧 줄어듦 + p95 나쁨, 메모리 여유 | CPU가 모자람 | 느린 요청 찾기(같은 시간 백엔드 로그) | 더 큰 크기 또는 다른 계열. t4g.medium은 vCPU가 같아 CPU 문제에는 안 맞음 |
| 크레딧 줄어듦, p95 좋음 | 아직 괜찮지만 추세가 나쁨 | 하루 뒤 다시 재기 | 추세가 이어지면 그때 판단 |
| `CPUSurplusCreditsCharged`가 쌓임 | unlimited 초과 요금이 나가는 중 | 금액 확인 (Billing) | 크기 변경 또는 standard 모드 (느려질 수 있음) |
| 한 컨테이너만 OOMKilled | 그 컨테이너 상한 문제 | 로그 확인 | 상한 조정(설정 변경이라 사용자 확인) |

- **좋음/주의/나쁨이 서로 다른 쪽을 가리키면** 하루 뒤 같은 시간에 다시 재요. 한 번 튄 값으로 정하지 않아요.
- 기록은 아래 표를 채워서 verify.md에 붙이거나 PR 댓글로 남겨요.

## 기록 표

| 때 | free available | swap used | si/so | backend-dev MEM | backend-prod MEM | postgres MEM | CPU 평균 | 크레딧 | p95 | 판단 |
|---|---|---|---|---|---|---|---|---|---|---|
| 배포 직후 | | | | | | | | | | |
| 쓰는 동안 | | | | | | | | | | |
| 하루 뒤 | | | | | | | | | | |
