# 배포 설정

## 로컬 실행

- 준비: `.env.example`을 `.env`로 복사하고 DB·Redis·JWT 값 입력
- 실행: `./scripts/run-local.sh`
- API: `http://localhost:8080`, PostgreSQL: `localhost:5432`, Redis: `127.0.0.1:6379`
- 백오피스: `http://localhost:8080/admin/login`, users의 ADMIN 또는 DESIGNER 계정으로 로그인
- Swagger: 백오피스 로그인 후 `http://localhost:8080/api/my-docs`. OpenAPI JSON은 `/api/api-spec`
- 이미지: R2에 저장. 관리자 화면의 이미지 조회에는 `R2_CDN_BASE_URL` 사용
- DB·Redis·JWT 값은 `.env`에서 읽음. 빈 필수값이 있으면 실행 중단
- 이미지 빌드는 스크립트에서 처리, 로컬 네트워크는 Compose 기본 네트워크 사용
- 중지: `docker compose -f compose.local.yml down`

## 워크플로우

- 테스트: main 대상 PR → PostgreSQL·Redis Testcontainers 테스트
- 배포: main push 또는 main 수동 실행 → 이미지 빌드·GHCR push → 파일 업로드 → Compose 실행
- 이미지: `<REGISTRY>/<REPOSITORY>/<IMAGE_NAME>:latest`
- REGISTRY: 워크플로우 변수 `ghcr.io`, REPOSITORY: GitHub가 제공하는 `소유자/저장소` 값
- 빌드 대상: `linux/amd64`

## GitHub Actions Secrets

| 이름 | 값 |
|---|---|
| WORK_DIRECTORY | 서버의 절대 배포 경로 |
| IMAGE_NAME | 이미지 이름만 입력. 예: `dc-exhibition-api` |
| ENV_FILE | `.env.example`에 실제 값을 채운 파일 전체 내용 |
| GHCR_USERNAME | GHCR PAT을 발급한 GitHub 사용자 이름 |
| GHCR_PAT | 이미지 읽기 권한이 있는 PAT classic (`read:packages`) |
| SSH_HOST | 서버 주소 |
| SSH_PORT | SSH 포트. 기본 22 |
| SSH_USER | 배포 사용자 |
| SSH_PRIVATE_KEY | 배포용 개인키 |

## 서버 준비

- Docker·Compose(`up --wait` 지원), bash, tar 설치
- 배포 사용자: 비밀번호 없는 sudo·배포 경로 쓰기 권한, 로그인 shell은 bash
- 외부 네트워크: `dc-exhibition-be-net` 생성
- Nginx: 같은 네트워크 연결, upstream `dc-exhibition-api:8080`
- Nginx: `/api/my-docs`, `/api/swagger-ui/`, `/api/api-spec`, `/api/api-spec/`, `/api/api-spec.yaml`을 경로를 유지하여 API로 전달. 기존 `/admin/` 라우팅도 유지
- API 문서는 ADMIN 백오피스 세션만 허용. `.env`의 `API_DOCS_ENABLED=false`로 UI·명세 비활성화 가능
- Nginx: `/api/images/` 요청도 API로 전달
- 이미지 경로 전환: `/images/`는 FE로 전달하고 `/api/images/`는 경로를 유지하여 API로 전달. 배포 전 Nginx 라우팅을 반영
- Flyway `V20261028_01`이 기존 로컬 이미지 URL을 `/api/images/`로 변경. 실제 업로드 파일 위치는 유지
- 서버 GHCR 로그인: 배포 스크립트에서 자동 실행
- main 브랜치 보호: `Test` 필수 검사 등록

## 배포 실행

- SCP: `compose.prod.yml`, `.env` 업로드. `.env`는 매 배포마다 갱신
- SSH: `scripts/deploy.sh` 실행 → sudo로 GHCR 로그인 → 이미지 pull → Compose 실행

```bash
compose pull dc-exhibition-api
compose up -d --wait --wait-timeout 300
```

- API·DB·Redis: `dc-exhibition-be-net`만 사용, 호스트 포트 미공개
- 이미지: `R2_ENDPOINT`, `R2_BUCKET`, `R2_ACCESS_KEY_ID`, `R2_SECRET_ACCESS_KEY`, `R2_CDN_BASE_URL` 설정
- 업로드 디렉토리: 배포 스크립트에서 생성, 앱 UID·GID `10001`에 쓰기 권한 부여
- ERROR 로그: `WORK_DIRECTORY/logs/`를 `/app/logs`에 연결, 배포 스크립트에서 앱 UID·GID `10001` 소유·0700 권한으로 생성
- DB: named volume 사용, `pg_isready` 확인
- Redis: `redis:7.4-alpine`, 비밀번호 인증, `redis-cli ping` 확인 후 API 시작. AOF와 `redis-data` named volume 사용
- API: 실행 상태만 확인, healthcheck·자동 롤백 없음

## 백오피스 Redis 세션 전환

- 배포 전에 GitHub `ENV_FILE` secret에 `REDIS_PASSWORD`를 추가. Compose에서 필수값으로 검증하며 빈 값이면 실행 중단
- Spring Session Redis에 인증 정보와 CSRF 등 세션 속성 저장. 쿠키 이름 `JSESSIONID`, 미사용 만료 30분 유지
- 세션 키 기본 namespace는 `dc-exhibition:session`. JVM 직접 실행은 `REDIS_HOST`, `REDIS_PORT`, `REDIS_PASSWORD`로 연결
- 앱 인스턴스 간 세션 공유 시 같은 Redis·namespace와 호환되는 인증 객체 사용. 별도 환경은 다른 `SESSION_REDIS_NAMESPACE`를 사용
- 초기 전환 때 기존 서버 메모리 세션은 이전되지 않으므로 재로그인 필요. 이후 앱 재시작·교체 시 Redis의 유효 세션 재사용
- Redis 재시작 시 AOF·volume으로 복원. volume 삭제나 세션 데이터 유실 시 재로그인 필요. Redis 연결 장애 중에는 세션 인증 요청이 실패하며 메모리 저장소로 자동 전환하지 않음
- 세션 속성은 기본 Java 직렬화 사용. `AuthUser`는 명시적 serialVersionUID를 가지며 향후 비호환 클래스 변경 시 재로그인이 필요할 수 있음
- 로그아웃과 계정 만료 시 Redis 세션 무효화. 공개 REST API는 세션을 생성하지 않고 기존 JWT 정책 유지

## 미사용 해시태그 정리

- `.env` 및 GitHub `ENV_FILE`에 `HASHTAG_CLEANUP_CRON` 설정. 기본 `-`는 비활성화
- 매주 일요일 새벽 3시: `HASHTAG_CLEANUP_CRON='0 0 3 * * SUN'`
- 매일 새벽 3시: `HASHTAG_CLEANUP_CRON='0 0 3 * * *'`
- Spring의 초·분·시·일·월·요일 6필드 cron, 시간대는 `Asia/Seoul`. 설정 변경 후 앱 컨테이너 재생성 필요
- 실행 시점에 삭제되지 않은 프로젝트와 디자이너에 활성 연결이 없는 태그를 소프트 삭제. 사용 횟수 캐시인 usage_count로 판단하지 않음
- 삭제 이력은 보존하고 자동 작업의 deleted_by·updated_by는 null, deleted_at·updated_at은 작업 시각 기록. 삭제된 연결은 복구하지 않음
- 정리된 이름을 다시 입력하면 새 태그 ID 생성. 정리 전까지 미사용 태그는 공개 태그 목록에 남음
- 정리 트랜잭션 동안 hashtags 테이블에 SHARE ROW EXCLUSIVE 잠금 사용. 태그를 생성·재사용하는 프로젝트 저장과 다른 정리 작업은 대기하며 일반 조회는 허용
- 여러 앱이 같은 시각에 실행해도 DB 잠금으로 순차 처리되며 이미 삭제한 태그는 재처리하지 않음. 완료 로그에 삭제 개수 기록

## 한글 이름·제목 정렬 규칙

- Flyway `V20261101_01`이 `designers.name`, `projects.title`, `hashtags.name`, `committees.name`, `professors.name`, `committee_teams.name`에 `COLLATE "C"` 적용
- 컬럼의 기존 데이터·길이·NULL 제약을 유지하며 DB 기본 locale과 그 외 컬럼은 변경하지 않음. DB 재생성·volume 초기화 불필요
- 일반 ASC·DESC가 컬럼의 정렬 규칙을 사용하므로 애플리케이션 쿼리에는 별도 collation 지정 불필요
- PostgreSQL이 관련 인덱스를 자동 재구성하며 마이그레이션 동안 대상 테이블 잠금 발생. 운영 쓰기 요청이 적은 시간에 배포하고 평소보다 기동 시간이 길어질 수 있음을 고려
- 마이그레이션 후 대상 컬럼 통계를 ANALYZE로 갱신. 이름·제목 정렬만 영향을 받으며 교수 우선순위·팀 생성일 등 기존 정렬 기준 유지

## 해시태그 사용 횟수 보정

- Flyway `V20261101_02`는 초기 활성 연결 수 보정이며, `V20261102_01`에서 `COUNT(DISTINCT designer_id)`로 고유 디자이너 수 기준 재보정. 삭제된 태그·연결·프로젝트·디자이너는 제외하며 태그 ID·이름·감사 이력은 보존
- 같은 디자이너의 첫 활성 연결에 +1, 마지막 연결 제거에 -1. 다른 작품에서 사용 중이거나 유지한 연결은 증감하지 않으며 디자이너 삭제는 해당 태그마다 한 번만 감소
- 기존 디자이너 행 잠금으로 동일 디자이너의 동시 수정을 순차 처리하고, 태그별 고유 디자이너 수는 `usage_count = usage_count + delta`로 원자적 증감. 추가 advisory lock 없이 같은 트랜잭션으로 커밋·롤백하며 여러 카운터는 ID 순으로 갱신
- `V20261102_01`은 집계 전환 중 쓰기 경합을 막도록 관련 테이블에 EXCLUSIVE 잠금 사용. 일반 조회는 허용하지만 쓰기·행 잠금 요청은 일시 대기
- 미사용 태그 정리는 기존 연결 존재 여부를 계속 사용하며 소프트 삭제 시 usage_count도 0으로 정리

## 로그

- 콘솔 로그는 기존 INFO 기준 유지, ERROR는 별도 `error.log`에도 기록
- 직접 실행: 프로젝트 `logs/`, Compose 실행: `/app/logs`에 기록. `logging.file.path`로 경로 지정
- KST 날짜·100MB 기준으로 분할, `error.yyyy-MM-dd.i.log.gz` 압축 보관
- 기간 제한 없음. 현재 파일과 압축 로그의 합계가 1GB를 넘으면 오래된 압축 로그부터 삭제
- Logback 기본 용량 정리는 기간 설정이 필요하므로 용량 전용 정리 코드를 사용. 시작 후 매분 검사
- 압축 중인 파일을 피하기 위해 최근 1분간 쓰인 압축 파일은 정리를 유예. 현재 `error.log`는 삭제하지 않음
- 분할·압축·정리 시점에 따라 일시적으로 1GB를 초과할 수 있음
- test·integration 프로필은 콘솔만 출력. 생성된 로그는 Git·Docker 빌드에서 제외
