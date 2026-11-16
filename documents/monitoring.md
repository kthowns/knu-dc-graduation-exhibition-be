# Prometheus · Grafana

- 운영·로컬 Docker API의 기존 `8080` 포트에서 메트릭 수집. 별도 관리 포트 없음
- Spring Security는 GET `/actuator/health`, `/actuator/prometheus`를 인증 없이 허용하고 나머지 Actuator 경로는 기존 인증 유지
- 운영 Nginx는 `/api`만 Spring Boot로 전달하는 기존 구성을 사용해 `/actuator` 외부 접근 차단
- Prometheus는 15초 간격 수집, 최대 7일 또는 2GB 기준으로 보관. 실제 디스크 사용량에는 WAL 등 추가 공간 필요
- Grafana 데이터소스와 `Exhibition Overview` 대시보드 자동 등록
- 대시보드: API 상태, 요청량, HTTP p95, 5xx, 프로세스 CPU, JVM heap, Hikari 활성·대기 커넥션
- HTTP p95는 공통 설정의 histogram 기반. 요청이 없으면 일부 패널에 데이터가 표시되지 않을 수 있음
- 엔드포인트별 평균·p95·p99 응답시간 패널 제공. 최근 5분 기준, HTTP method와 URI 템플릿별 구분, Actuator 요청 제외
- 평균은 응답시간 합계/요청 수로 계산하고 p95·p99는 histogram으로 추정. 요청이 없는 구간은 응답시간을 표시하지 않음
- 메트릭·Grafana 데이터는 각각 Docker named volume에 보관

## DB TPS

- Postgres Exporter `v0.20.1`이 PostgreSQL 통계를 수집하고 Prometheus가 `postgres-exporter:9187/metrics`에 15초마다 접근
- 로컬·운영 모두 기존 `.env`의 `POSTGRES_USER`, `POSTGRES_PASSWORD`, `POSTGRES_DB` 재사용. 추가 환경변수나 DB 초기화 불필요
- Exporter의 호스트 포트는 공개하지 않음. DB 접속 정보는 컨테이너 환경변수로 전달
- Grafana의 Database 선택으로 대상 DB를 지정. 전체 선택 시에도 DB별 시계열로 표시해 다른 DB의 트랜잭션과 구분
- commit TPS: `pg_stat_database_xact_commit`의 초당 증가율
- rollback TPS: `pg_stat_database_xact_rollback`의 초당 증가율
- 전체 TPS: commit TPS + rollback TPS. 최근 1분 기준으로 계산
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
- 운영 Grafana는 `/admin/monitor-grafana/` 하위 경로 사용. 외부 URL은 `.env`의 `GRAFANA_ROOT_URL`로 변경 가능하며 기본값은 `https://kjdc2026.com/admin/monitor-grafana/`
- 운영 Nginx를 같은 `dc-exhibition-be-net` 네트워크에 연결하고 해당 경로를 `http://dc-exhibition-grafana:3000`으로 프록시. `proxy_pass` 끝에 `/`를 붙이지 않아 원래 경로를 유지하고 Host·X-Forwarded-Proto 헤더 전달
- 환경변수 변경 후 `docker compose --env-file .env -f compose.prod.yml up -d --force-recreate grafana`로 반영. GitHub `ENV_FILE` secret에도 URL 변경 반영
- Prometheus 수집은 `dc-exhibition-api:8080/actuator/prometheus`, Grafana 데이터소스는 `prometheus:9090`으로 연결

## 로컬 실행

- 로컬 Compose의 API·DB·Redis·Prometheus·Grafana는 Compose 기본 네트워크 사용
- Grafana 기본 로그인은 `admin` / `local-monitoring`. `.env`의 `GRAFANA_ADMIN_PASSWORD`로 변경 가능

```sh
docker compose --env-file .env -f compose.local.yml up -d --build
```

- Grafana: `http://localhost:3001` → Exhibition → Exhibition Overview
- Prometheus: `http://localhost:9090/targets` → exhibition 상태 `UP` 확인
- 로컬 UI 포트는 `127.0.0.1`에만 바인딩. 로컬 bootRun 인스턴스는 자동 수집하지 않음
- 로그 수집과 호스트·컨테이너별 리소스 수집은 포함하지 않음. CPU는 API 프로세스 지표

## 참고

- [Prometheus 수집 설정](https://prometheus.io/docs/prometheus/latest/configuration/configuration/)
- [Grafana provisioning](https://grafana.com/docs/grafana/latest/administration/provisioning/)
- [Postgres Exporter](https://github.com/prometheus-community/postgres_exporter/tree/v0.20.1)
