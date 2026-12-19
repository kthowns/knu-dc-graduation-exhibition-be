# Prometheus · Grafana

- 운영·로컬 Docker API의 기존 `8080` 포트에서 메트릭 수집. 별도 관리 포트 없음
- Spring Security는 GET `/actuator/health`, `/actuator/prometheus`를 인증 없이 허용하고 나머지 Actuator 경로는 기존 인증 유지
- 운영 Nginx는 `/api`만 Spring Boot로 전달하는 기존 구성을 사용해 `/actuator` 외부 접근 차단
- Prometheus는 15초 간격 수집, 최대 30일 또는 2GB 기준으로 보관. 실제 디스크 사용량에는 WAL 등 추가 공간 필요
- Grafana 데이터소스와 운영용 `Exhibition Operations`, 부하 테스트용 `Exhibition Load Test` 대시보드 자동 등록
- 운영용 Service Health는 API·DB 상태·5xx 비율·p95·p99 카드 5개, Resource Utilization은 CPU·heap·DB 풀 사용률 게이지 3개 표시. 기본 시간 범위는 최근 6시간
- Resource Utilization 아래 `Performance Summary`에 RPS·평균/p95/p99 응답시간·4xx/5xx 오류율·DB commit/rollback TPS 그래프를 2×2 배치. RPS는 전체 파랑·2xx/3xx 초록·4xx 노랑·5xx 빨강, 오류율도 4xx 노랑·5xx 빨강으로 구분
- Service Health에서 RPS 카드는 제외하고 p95·p99는 선택 기간 전체 기준으로 표시. RPS는 Performance Summary에서 응답시간·오류율과 함께 관찰
- 엔드포인트 표·추가 추이·JVM·DB 상세는 접힌 진단 영역에서 확인
- 대시보드: API 상태, 요청량, HTTP p95, 5xx, 프로세스 CPU, JVM heap, Hikari 활성·대기 커넥션
- HTTP p95는 공통 설정의 histogram 기반. 요청이 없으면 일부 패널에 데이터가 표시되지 않을 수 있음
- 엔드포인트별 평균·p95·p99 응답시간 패널 제공. 선택 기간 기준, HTTP method와 URI 템플릿별 구분, Actuator 요청 제외
- 평균은 응답시간 합계/요청 수로 계산하고 p95·p99는 histogram으로 추정. 요청이 없는 구간은 응답시간을 표시하지 않음
- 메트릭·Grafana 데이터는 각각 Docker named volume에 보관

## 운영 대시보드의 상세 영역

- `JVM details`: Michael Weirauch의 커뮤니티 대시보드 [4701 revision 10](https://grafana.com/grafana/dashboards/4701-jvm-micrometer/) 기반. uptime·메모리·CPU·스레드·GC·클래스·버퍼 풀 확인
- `PostgreSQL details`: Lucas Estienne의 커뮤니티 대시보드 [9628 revision 8](https://grafana.com/grafana/dashboards/9628-postgresql-database/) 기반. DB 설정·세션·트랜잭션·잠금·캐시·데드락·임시 파일 확인
- 상세 영역은 `Exhibition Operations` 화면 하단의 접힌 행으로 제공. 펼치면 상세 지표 확인 가능
- 두 원본의 구형 graph·singlestat 패널을 Grafana 12의 timeseries·stat으로 변환하고 Prometheus 데이터소스 UID를 고정
- JVM의 application 라벨과 PostgreSQL의 Kubernetes namespace·release 필터를 현재 job·instance 필터로 변경
- JVM 부가 라이브러리·미수집 Tomcat 지표와 PostgreSQL 17에서 제공되지 않는 기존 checkpoint 지표 제외
- 원본 PostgreSQL 화면의 Exporter 프로세스 CPU·메모리·FD 패널은 DB 서버 자체 지표가 아니므로 제외
- API instance·DB instance·Database·시간 범위를 한 화면에서 지정. 메트릭이 발생하지 않은 구간은 No data로 표시되며 p95·p99는 histogram 기반 추정값
- 자동 등록 JSON 파일로 관리하므로 UI 수정 대신 저장소의 파일을 수정. 파일은 30초 간격으로 확인하며 provisioning 설정 변경은 Grafana 재시작 필요. 운영은 배포 후 반영

## 지표 조회·표시 기준

- Heap·Non-heap 풀 패널은 area 조건을 명시해 All 선택 시에도 서로 다른 메모리 영역이 섞이지 않도록 조회
- DB별 상세·TPS 패널은 Database 선택 범위에 맞춰 빈 DB 이름·template DB를 제외. PostgreSQL 전체 설정값은 DB별 필터를 적용하지 않음
- Idle sessions에는 `idle in transaction (aborted)` 상태도 포함
- Rows fetched는 PostgreSQL 누적 tuple fetch 개수. SQL 실행 횟수·응답 결과 행 수·바이트를 의미하지 않음
- Buffer pools는 메모리 바이트를 왼쪽 축, 버퍼 개수를 오른쪽 축으로 구분. 임시 파일 쓰기 속도는 B/s, 로그 발생률은 초당 개수로 표시
- Non-heap·JVM Total의 전체 max 선은 일부 풀의 상한 미정으로 제거하고 used·committed만 표시
- JVM 상세 HTTP 지표도 Actuator 요청을 제외하고 모든 응답 상태를 포함. 오류 지표는 5xx로 구분. HTTP max는 Micrometer 통계 윈도우의 최대값

## 부하 테스트 대시보드

- 기존 Spring·PostgreSQL 메트릭을 부하 분석용으로 배치. 테스트 결과를 별도로 전송하지 않고 외부에서 부하를 주는 동안 이 화면을 관찰
- 제공된 예시의 패널 크기·밀도를 참고: 상단 전체 폭 RPS·평균·p95·p99 그래프 → 요청 수·5xx 수·최대 RPS·응답시간 요약 → 요청량·TPS → 엔드포인트별 p95·p99 그래프·오류 비율·엔드포인트 표 → CPU·힙·GC·DB 풀 2×2 배치 → DB 연결 요약·경합 상세
- 그래프는 같은 시간 범위와 공유 커서 사용. 엔드포인트 표는 RPS·평균·p95·p99를 제공하며 p99 내림차순으로 정렬
- `RPS (Requests per Second)` 패널은 전체 파랑·2xx/3xx 초록·4xx 노랑·5xx 빨강으로 고정. 전체 RPS에는 오류 응답도 포함하며 각 선은 비율이 아닌 초당 완료 요청 수
- HTTP 상세는 엔드포인트별 p95·p99 그래프를 좌우로 배치하고 method·URI 템플릿으로 구분. 오류 비율은 다음 행, API별 표는 그 아래에 배치
- 요청·오류·타임아웃 수는 선택 시간 범위의 counter 증가량 추정값. `Peak RPS in selected range`는 15초마다 기록하는 1분 창 RPS Recording Rule(`exhibition:http_requests:rate1m`)의 선택 기간 최댓값을 표시하며, 규칙 적용 이전 구간은 `$__interval` 기반 서브쿼리로 fallback. 수집·집계 간격에 따라 실제 요청 수나 순간 최대 처리량과 차이 가능
- 힙 그래프의 Eden·Old 비율은 각 풀 자체의 최대 용량이 아닌 전체 힙 최대 용량 대비 사용량으로 표시. 최대 용량이 -1인 풀의 잘못된 비율 계산 방지
- 테스트를 수행한 시간 범위와 API instance·DB instance·Database를 선택. 기본 최근 30분, 화면 갱신 5초이며 실제 수집은 기존 15초 간격
- 요약 카드·엔드포인트 표의 rate·histogram·증가량은 `$__range`로 선택 기간 전체를 집계. 최대 RPS 카드는 짧은 구간의 RPS 중 선택 기간 내 최댓값을 표시
- 추이 그래프의 조회 시작·종료는 선택 기간을 따르며, 각 점의 rate·histogram·이동 평균은 `$__rate_interval`로 계산. 화면 해상도와 15초 수집 간격에 맞춰 집계 구간을 정하므로 선택 기간 전체를 매번 평균 내지 않음
- rate 계산에는 최소 두 번의 수집이 필요하며 시작 지점의 짧은 집계 구간에는 선택 시작 직전 데이터가 포함될 수 있음
- 측정값은 서버 측 응답시간과 자원 상태이며 VU·Checks·클라이언트 네트워크 시간은 포함하지 않음. k6 등 부하 도구는 별도로 실행하고 그 결과는 해당 도구에서 확인
- Test ID 필터, k6 전용 메트릭, Remote Write 수신, 테스트 실행 서비스·시나리오는 추가하지 않음

## DB TPS

- Postgres Exporter `v0.20.1`이 PostgreSQL 통계를 수집하고 Prometheus가 `postgres-exporter:9187/metrics`에 15초마다 접근
- 로컬·운영 모두 기존 `.env`의 `POSTGRES_USER`, `POSTGRES_PASSWORD`, `POSTGRES_DB` 재사용. 추가 환경변수나 DB 초기화 불필요
- Exporter의 호스트 포트는 공개하지 않음. DB 접속 정보는 컨테이너 환경변수로 전달
- Grafana의 Database 선택으로 대상 DB를 지정. 전체 선택 시에도 DB별 시계열로 표시해 다른 DB의 트랜잭션과 구분
- commit TPS: `pg_stat_database_xact_commit`의 초당 증가율
- rollback TPS: `pg_stat_database_xact_rollback`의 초당 증가율
- 전체 TPS: commit TPS + rollback TPS. 요약은 선택 기간 전체, 추이 그래프는 `$__rate_interval` 기준으로 계산
- HTTP RPS와 별개이며 읽기 전용 트랜잭션·모니터링 수집 등의 활동도 포함. API 요청당 DB 트랜잭션 개수를 의미하지 않음
- DB 상태(`pg_up`)도 표시. TPS 계산에는 최소 두 번의 수집이 필요

## 운영 실행

1. API 변경을 배포해 Actuator 수집 요청 허용
2. 서버 `.env`에 `GRAFANA_ADMIN_PASSWORD` 추가. 선택적으로 `GRAFANA_ADMIN_USER` 지정(기본 `admin`)
3. 운영 Compose와 같은 디렉터리에서 실행

```sh
docker compose --env-file .env -f compose.prod.yml up -d
```

- 배포 워크플로는 모니터링 설정 파일도 서버로 전달하고 운영 Compose와 함께 시작
- 기존 컨테이너에도 설정 변경이 적용되도록 배포 후 Prometheus에 SIGHUP을 보내고 Grafana 재시작
- 다음 API 배포 시 `.env`가 다시 생성되므로 GitHub `ENV_FILE` secret에도 Grafana 설정 반영 필요
- 초기 관리자 비밀번호는 최초 Grafana 데이터 생성 시 적용. 이후 비밀번호 변경은 Grafana에서 수행
- 운영 API는 호스트에 포트를 publish하지 않고 기존 Docker 네트워크에서만 접근
- 운영 Prometheus·Grafana는 호스트 포트를 공개하지 않음
- 운영 Grafana의 외부 URL은 `.env`의 `GRAFANA_ROOT_URL`로 설정한다. Compose 기본값은 `https://kjdc2026.com/admin/monitor-grafana/`이며, 운영에서 값을 변경하면 Nginx도 동일한 하위 경로를 사용해야 한다.
- 운영 Nginx를 같은 `dc-exhibition-be-net` 네트워크에 연결하고 해당 경로를 `http://dc-exhibition-grafana:3000`으로 프록시. `proxy_pass` 끝에 `/`를 붙이지 않아 원래 경로를 유지하고 Host·X-Forwarded-Proto 헤더 전달
- 환경변수 변경 후 `docker compose --env-file .env -f compose.prod.yml up -d --force-recreate grafana`로 반영. GitHub `ENV_FILE` secret에도 URL 변경 반영
- Prometheus 수집은 `dc-exhibition-api:8080/actuator/prometheus`, Grafana 데이터소스는 `prometheus:9090`으로 연결

## 로컬 실행

- 로컬 Compose의 API·DB·Redis·Prometheus·Grafana는 Compose 기본 네트워크 사용
- Grafana 기본 로그인은 `admin` / `local-monitoring`. `.env`의 `GRAFANA_ADMIN_PASSWORD`로 변경 가능

```sh
docker compose --env-file .env -f compose.local.yml up -d --build
```

- Grafana: `http://localhost:3001` → Exhibition → Exhibition Operations / Exhibition Load Test
- Prometheus: `http://localhost:9090/targets` → exhibition 상태 `UP` 확인
- 로컬 UI 포트는 `127.0.0.1`에만 바인딩. 로컬 bootRun 인스턴스는 자동 수집하지 않음
- 로그 수집과 호스트·컨테이너별 리소스 수집은 포함하지 않음. CPU는 API 프로세스 지표

## 참고

- [Prometheus 수집 설정](https://prometheus.io/docs/prometheus/latest/configuration/configuration/)
- [Grafana provisioning](https://grafana.com/docs/grafana/latest/administration/provisioning/)
- [Postgres Exporter](https://github.com/prometheus-community/postgres_exporter/tree/v0.20.1)
