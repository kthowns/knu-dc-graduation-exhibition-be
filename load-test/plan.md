# 부하테스트 세부 실행 계획

- [공통 가이드](README.md)

## 첫 테스트에서 확인할 것

**작품 목록에서 관측된 지연이 재현되는지 먼저 확인한다.** 운영 스냅샷에서 5분 15초 구간별 p99의 최고값은 작품 목록 1,417 ms, 디자이너 목록 1,322 ms, 작품 상세 518 ms였다. 이 값은 각 API의 가장 느린 관측 구간을 보여준다. 패널에는 구간별 요청 건수가 함께 표시되지 않아, 느린 응답이 얼마나 자주 발생했는지나 원인은 이 수치만으로 판단하기 어렵다. [Grafana 스냅샷](https://snapshots.raintank.io/dashboard/snapshot/K8Cw4NQwun0qVCmTOi3aCXFHwvalbteY)

1. 별도 환경(로컬 운영 데이터 덤프 복원 환경 포함)에서 작품 목록만 3 RPS로 10분 호출한다. 워밍업(2분 상승) 이후 측정 구간의 요청 건수, p95·p99, 500 ms 초과 건수를 남긴다. 목표대로 실행하면 측정 구간에서 약 1,800건을 얻는다.
2. 같은 총 RPS로 사용자 시나리오 혼합 테스트를 반복하고 작품 목록 지연을 비교한다. 느린 구간이 반복되면 해당 시각의 서버 지연, HikariCP 연결 획득 시간과 pending, GC 정지를 대조한다.
3. 두 실행에서 지연이 재현되면 느린 구간의 조건을 기록한다. 재현이 없으면 이번 데이터와 부하에서 얻은 비교 기준으로 남긴다. 응답 구조나 저장 방식을 변경한 뒤 비교할 때는 작품 목록 단독 측정을 같은 조건으로 반복한다.

## 운영 관측

### 전시회 기간 (2026-11-16 ~ 11-19)

관측 기간은 2026-11-16 17:47부터 11-19 11:29까지(KST), 약 65시간 42분이다. Spring HTTP 지표에서 `/actuator` 경로를 제외했다. 전체 수치에는 관리자 요청도 포함된다. [Grafana 스냅샷](https://snapshots.raintank.io/dashboard/snapshot/K8Cw4NQwun0qVCmTOi3aCXFHwvalbteY)

| 항목 | 관측값 |
| --- | --- |
| 전체 HTTP 요청 | 약 3,381건 · Prometheus `increase` 추정치 |
| 구간 평균 RPS | 약 0.014 · 전체 요청을 관측 시간으로 나눈 값 |
| 관측 최고 RPS | 2분 15초 창 1.29 · 5분 15초 창 0.52 · 15분 15초 창 0.45 |
| 전체 서버 응답 지연 | p95 108 ms · p99 382 ms |
| HTTP 5xx · HikariCP 연결 획득 타임아웃 | 각각 관측값 0건 |

최고 RPS는 각 패널이 짧거나 긴 시간에 걸쳐 평균한 요청률의 최대값이다. 패널별 표본 간격도 다르므로 초 단위 순간 최대치로 해석하지 않는다. 엔드포인트별 트래픽 비중은 관측 기간 전체의 요청 건수가 필요하므로 첫 테스트에는 아래 사용자 시나리오 가중치를 사용한다.

### 평시 7일 (2026-12-12 ~ 12-19)

관측 기간은 2026-12-12 19:37부터 12-19 16:00까지(KST), 약 164시간 23분이다.

| 항목 | 관측값 |
| --- | --- |
| 전체 HTTP 요청 | 약 953건 · Prometheus `increase` 추정치 |
| 구간 평균 RPS | 약 0.0017 · 전시회 기간(`0.014`) 대비 약 1/8 수준 |
| 관측 최고 RPS | 30분 창 0.208 · 12/17 20:56 1분 창 단발 스파이크 **3.44** (약 1분 20초, 상세 조회 집중) |
| 전체 서버 응답 지연 | p95 132.2 ms · p99 736.9 ms *(관리자 이미지 업로드 p99 2,083 ms 포함)* |
| 주요 공개 GET 평균 지연 | `GET /api/v1/designers/{designerId}` 62.1 ms · `GET /api/v1/projects/{projectId}` 50.5 ms · `GET /api/v1/projects` 14.9 ms |
| HTTP 5xx · HikariCP 연결 획득 타임아웃 | 5xx 8건*(12/14 PR #60 배포 전 `GET /**` 스캔 요청)* · 타임아웃 0건 |

평시 평균은 전시회 기간보다 크게 낮으며, 12/17 1분 단발 스파이크(3.44 RPS)는 기존 스파이크(10 RPS)·스트레스(50 RPS) 프로파일로 충분히 포괄되므로 아래 테스트 프로파일 수치는 그대로 유지한다.

## 대상 공개 GET API 및 제외 범위

- **대상 API (공개 GET 위주)**
  - **작품**: `GET /api/v1/projects`, `GET /api/v1/projects/{projectId}`, `GET /api/v1/projects/{projectId}/files`, `GET /api/v1/hashtags`
  - **디자이너**: `GET /api/v1/designers`, `GET /api/v1/designers/{designerId}`, `GET /api/v1/designers/{designerId}/contacts`, `GET /api/v1/designers/{designerId}/icons`
  - **전시 소개·교수·위원회**: `GET /api/v1/common-images/exhibition-view`, `GET /api/v1/common-images/making-process`, `GET /api/v1/committee-teams`, `GET /api/v1/committee-teams/{teamId}/members`, `GET /api/v1/professors`, `GET /api/v1/professors/{professorId}`, `GET /api/v1/professors/{professorId}/contacts`
  - **방명록**: `GET /api/v1/guestbooks`
- **제외 범위**
  - 이미지 바이너리 및 R2 CDN 요청
  - 관리자 페이지 및 관리자 API (`/admin/**`)
  - 쓰기 요청 (`POST /api/v1/guestbooks` 등; 동시성 정합성은 JUnit 통합 테스트 범위)

## 사용자 시나리오 구성

단일 엔드포인트 단순 호출에 그치지 않고, 전시 웹사이트 방문자의 실제 탐색 흐름에 맞춰 4가지 여정(가중치 합 100%)으로 구성한다.

| 시나리오 | 가중치 | 대표 사용자 흐름 (공개 GET) |
| --- | --- | --- |
| 작품 탐색 여정 | 45% | `GET /api/v1/projects?size=20` (페이징 50% · 해시태그 필터 + `GET /api/v1/hashtags?size=20` 병렬 20% · `keyword` 검색 20% · `type` 필터 10%) → 유효 `projectId` 선택 후 `GET /api/v1/projects/{projectId}` + `GET /api/v1/projects/{projectId}/files` 병렬 호출 |
| 디자이너 탐색 여정 | 25% | `GET /api/v1/designers?size=20` (페이징 60% · `keyword` 검색 20% · `majorType` 필터 20%) → 유효 `designerId` 선택 후 `GET /api/v1/designers/{designerId}`, `/contacts`, `/icons`, `GET /api/v1/projects?designerId={designerId}&size=20` 병렬 호출 → 작품이 존재하면 작품 상세 1건(`GET /api/v1/projects/{projectId}` + `/files`) 이어서 조회 |
| 전시 소개 · 교수 · 위원회 탐색 여정 | 15% | 전시 전경·제작 과정(`GET /api/v1/common-images/exhibition-view?size=20`, `making-process?size=20`) → 교수 탭(`GET /api/v1/professors?size=20` 전체 50% · `campus` 필터 50% → 유효 `professorId`의 상세 + `/contacts`) → 운영위원회 탭(`GET /api/v1/committee-teams` → 유효 `teamId`의 `/members`) |
| 방명록 조회 여정 | 15% | `GET /api/v1/guestbooks?page=0&size=20` → 2페이지 이상 존재 시 `page=1` 추가 조회 |

## k6 실행 및 요청률 환산 규칙

- **작품 목록 단독 측정** (`첫 테스트에서 확인할 것` 1단계): `iteration`당 HTTP 요청 1건으로 구성하고, `arrival-rate`를 목표 RPS(3 RPS)로 설정한다.
- **사용자 시나리오 혼합 테스트**: 각 여정은 실제 화면 전환처럼 짧은 `think time`(예: `0.5~1.5초`)과 페이지 내 병렬 API 호출(`http.batch`)을 포함한다. 시나리오 가중 평균 요청 수(1 iteration당 HTTP 요청 수)로 목표 총 RPS를 나눠 `arrival-rate`(`iteration/s`)를 산출하고, 실제 측정된 총 HTTP RPS와 `dropped_iterations`를 함께 기록한다.
- **집계 태그**: k6 요청마다 URI 템플릿 기반 `name` 태그(예: `GET /api/v1/projects/{projectId}`)와 `group()`을 지정해 시나리오별·엔드포인트별 p95·p99를 집계한다.
- **ID·페이지 순환**: `setup()` 단계에서 각 목록 API를 조회해 유효한 ID(`projectId`, `designerId`, `professorId`, `teamId`)와 페이지 범위를 확보하고 순환해 단일 페이지·ID 캐시 편향을 줄인다. 사용한 페이지 범위와 ID 순환 방식도 결과에 함께 기록한다.

## 단계별 테스트 프로파일과 목표 수치

각 단계(사전 확인·일반 부하·스파이크·스트레스)는 한 번에 연속 실행하지 않고 개별 실행해 이전 단계의 잔여 부하·캐시·GC 영향을 배제한다. (스크립트 구성 시 공통 요청 로직을 두고 단계별 파일이나 실행 옵션으로 분리한다.)

| 단계 | 초기 목표 | 측정 구간 |
| --- | --- | --- |
| 사전 확인 | 1 RPS | 1분 · 연결, 정상 응답과 모니터링 확인 |
| 일반 부하 | 1 → 3 RPS | 2분 상승(워밍업) 후 3 RPS로 10분 유지(측정 구간) · 작품 목록 단독과 사용자 시나리오 혼합 각각 측정 |
| 스파이크 | 3 → 10 → 3 RPS | 기준 2분(워밍업 포함), 10 RPS로 1분, 3 RPS 복귀 후 5분 |
| 스트레스 | 5 → 15 → 30 → 50 RPS | 단계별 3분 · 50 RPS 또는 중단 조건에서 종료 |

3 RPS는 관측된 2분 15초 창 최고치 1.29 RPS에 안전 계수 2배를 적용한 값(`1.29 × 2 = 2.58 RPS`)을 올림한 첫 비교 기준이다. 스파이크(10 RPS)는 일반 부하의 약 3배 급증을 가정했고, 스트레스(5~50 RPS)는 별도 환경에서 병목과 한계를 탐색하기 위한 단계다. 운영에서 일반 부하를 실행할 경우 실제 사용자 트래픽이 없는 시간대에 실행하고 테스트 트래픽을 3 RPS로 제한한다. 스파이크·스트레스는 운영과 유사한 별도 환경(로컬 운영 데이터 덤프 복원 환경 포함)에서 실행한다.

## 판정 기준과 중단 조건

| 항목 | 일반 부하 합격 기준 |
| --- | --- |
| k6 HTTP 지연 | 전체 p95 ≤ 200 ms, p99 ≤ 500 ms |
| HTTP 상태 | 5xx 0건 · 4xx 0건 |
| 실행 부하 | `dropped_iterations` 0건 |
| DB 커넥션 풀 | 연결 획득 타임아웃 0건 |

지연 목표는 운영 서버의 p95·p99 관측값에 첫 테스트용 여유를 둔 수치다. k6 지연에는 네트워크 등 서버 HTTP 지표 밖의 시간이 들어가므로 서버 측 지표와 둘 다 기록한다. 엔드포인트별 지연·오류, CPU·JVM·GC, HikariCP active·idle·pending과 획득 시간, PostgreSQL 연결 수와 TPS도 함께 남긴다. 로컬(운영 데이터 덤프 복원) 환경에서 실행할 때는 로컬과 운영의 하드웨어·네트워크 차이를 고려해 절대 지연 기준 통과 여부뿐 아니라 엔드포인트별 상대 지연과 병목 패턴을 함께 기록한다.

- 운영에서는 5xx나 HikariCP 연결 획득 타임아웃이 한 건이라도 발생하면 중단한다.
- 별도 환경에서는 최근 1분 5xx 비율이 1%를 초과하거나 연결 획득 타임아웃이 발생하면 증가를 중단하고 직전 단계 지표를 남긴다. `dropped_iterations`가 발생하면 k6 실행 환경과 VU 할당을 확인한 뒤 해당 단계를 다시 측정한다.
- 스파이크는 3 RPS로 돌아온 뒤 5분 구간의 지연·오류와 HikariCP pending을 스파이크 전과 비교해 회복 여부를 기록한다.
