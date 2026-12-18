# 부하테스트

- [세부 실행 계획](plan.md)

## 목적

- 예상 트래픽에서 서비스가 안정적으로 동작하는지 확인
- 처리량(RPS), 응답시간, 오류율과 자원 사용량을 측정
- 부하 증가에 따른 병목 지점과 시스템 한계를 파악
- 동시성 정합성 검증은 JUnit 통합 테스트에서 수행하며, k6 부하테스트는 처리량·응답 지연·자원 경합 측정에 집중

## 테스트 유형 및 순서

1. **부하 테스트**: 예상되는 평균·피크 부하를 일정 시간 유지해 안정성을 확인
2. **스파이크 테스트**: 짧은 시간에 부하를 급격히 높여 성능과 회복 여부를 확인
3. **스트레스 테스트**: 부하를 단계적으로 높여 병목과 한계 지점을 확인

## 테스트 프로파일 선정 방법

- **사용자 규모 산정:** 예상 또는 실측 DAU·MAU, 세션 수, 사용자당 요청 수 등 서비스의 수요 지표를 정함
- **평균 처리량 환산:**
  - 일일 요청 수 = DAU × 사용자당 일일 요청 수
  - 평균 RPS = 일일 요청 수 ÷ 86,400초
- **피크 처리량 산정:** 운영 로그나 모니터링 데이터에서 피크 구간의 RPS를 확인하고, 평균 RPS 대비 피크 배수를 산출
  - 목표 피크 RPS = 평균 RPS × 피크 배수
  - 피크 구간 길이와 통계 기준은 서비스의 트래픽 특성과 관측 주기에 맞춰 정함. 보편적인 단일 기준값은 없음
- **요청 구성 산정:** 액세스 로그나 APM 등에서 API별 요청 비율과 읽기·쓰기 비율을 구해 대표 사용자 여정에 반영
- **VU 산정:** 목표 RPS를 시나리오의 iteration당 요청 수로 나눠 목표 iteration/s를 구하고, iteration 시간과 think time(사용자 가상 대기 시간)을 고려해 VU 수를 정함
- 산정에 사용한 관측 기간, 입력값, 가정과 제외 항목을 기록

## 부하 프로파일 구성

- **사전 확인:** 최소 부하로 스크립트와 연결을 확인
- **부하:** 목표 RPS까지 점진적으로 올린 뒤 안정 구간을 관측. 유지 시간은 웜업과 안정 상태 측정이 가능하도록 정함
- **스파이크:** 기준 부하에서 목표 피크 부하까지 빠르게 올렸다가 낮추고, 회복 과정을 관측
- **스트레스:** 목표 부하를 넘겨 단계적으로 증가. 각 단계에서 처리량, 지연, 오류와 자원 변화를 확인하고 사전 정의한 중단 조건에서 종료

## 측정 항목

- HTTP 처리량(RPS): 전체 및 HTTP method·URI별 요청 수
- HTTP 응답 지연 시간: p95·p99
- HTTP 응답 코드: 4xx·5xx 비율 및 건수
- 프로세스 CPU 사용률 및 JVM Heap·Non-Heap 사용량
- GC 횟수 및 GC 정지 시간
- HikariCP Connection Pool: Active·Idle·Pending connection 수, 최대 connection 수, connection acquisition 시간, timeout 횟수
- PostgreSQL: 활성 connection 수, transaction commit·rollback 처리량(TPS)
- k6: iteration rate, 활성 VU 수, `dropped_iterations`

## 도구 및 환경

- 부하 생성 도구: k6
- 실행 방식: 별도의 상시 부하 파이프라인, k6 Remote Write, 테스트 실행 서비스 없이 필요한 시점에 k6를 일시적(단발성·수동)으로 실행. 실행 시점의 k6 결과와 Grafana `Exhibition Load Test` 대시보드를 함께 확인
  - 로컬 스택 실행: `./scripts/run-local.sh` (또는 `docker compose --env-file .env -f compose.local.yml up -d`)
  - k6 일시 실행 (Git Bash/WSL): `./load-test/run.sh <script>.js`
  - k6 직접 실행 (PowerShell 등, 로컬 스택 기동 후): `docker compose -f load-test/compose.load-test.yml run --rm k6 run /scripts/<script>.js`
- 단계별 개별 실행: 사전 확인·부하·스파이크·스트레스 테스트는 한 번에 연속 실행하지 않고 단계별로 개별 실행해 이전 단계의 잔여 상태가 다음 측정에 영향을 주지 않도록 함
- Production 부하 테스트는 실제 사용자 트래픽이 없는 시간대에 제한된 상한과 중단 기준을 두고 실행
- 스파이크·스트레스 테스트는 Production과 유사한 별도 환경에서 실행
- 테스트 데이터는 운영 데이터의 규모와 특성을 고려해 준비하고, 쓰기 요청은 격리된 테스트 데이터로 제한

## 현재 모니터링 환경

- 프론트엔드: Next.js 환경의 GA4(Google Analytics 4)
- 백엔드: Prometheus, Grafana(`Exhibition Operations` · `Exhibition Load Test` 대시보드), Postgres Exporter

## 측정 및 비교 원칙

- 동일 환경에서 결과를 비교할 때는 데이터 규모, API 비중, 페이지 조건, 캐시 상태, 접근 경로를 함께 기록
- 지연 및 오류율 판정은 워밍업(상승) 구간을 제외한 측정 구간을 기준으로 함
- k6 지연에는 네트워크 등 서버 HTTP 지표 밖의 시간이 포함되므로, 클라이언트 측 k6 결과와 서버 측 Prometheus·Grafana 지표를 병행해 기록
