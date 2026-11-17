# KNU DC Graduation Exhibition Backend

- 모니터링 설정·실행: [Prometheus · Grafana](documents/monitoring.md)
- 부하테스트 정의: [부하테스트](documents/load-test/README.md)

- 국립공주대학교 디자인컨버전스학과 졸업전시 웹사이트 백엔드 [바로가기](https://kjdc2026.com)
- 기술 스택: Kotlin 2.3.21 · Spring Boot 4.1.1 · Spring Data JPA · QueryDSL · Thymeleaf
- 실행 환경: Java 21 · PostgreSQL 17 · Redis 7.4 · Gradle Wrapper
- 배포 환경: 자체 서버 · Docker Compose · GHCR · GitHub Actions

## 개발 방식

- Trunk-Based Development(TBD) 지향: 작은 작업 단위의 브랜치와 PR을 활용해 `main`에 자주 통합
- 통합 기준 브랜치: `main`
- 작업 흐름: 작업 브랜치에서 구현·검증 → PR → `main` 병합
- 브랜치 이름: `<type>/<short-kebab-case-description>` · 예: `fix/designer-name-collation`
- 변경 단위: 기능 추가와 리팩터링을 별도 PR로 분리 · 예: 디자이너 상세 프로젝트 목록(#32) · 중첩 DTO 조회 개선(#33)
- 초기 운영 예외: `feat/back-office`를 PR #6~#9에서 재사용 · 작업별 브랜치 생성·폐기 규칙은 일관되게 적용하지 않음
- 브랜치 수명: PR 생성·병합 시각만으로 전체 수명 확인 불가 · 모든 브랜치를 1~2일 이내 유지했다고 단정하지 않음
- PR 검증: GitHub Actions에서 PostgreSQL 통합 테스트를 포함한 Gradle 테스트 실행
- 배포: `main`에 병합하면 자체 서버 배포 워크플로 실행

## 코드 구조

```text
src/main/kotlin/com/dc2026/exhibition/
  auth/                      # 인증 · 권한 · 세션
  backoffice/                # Thymeleaf 관리자 화면 · 계정 · 이미지 저장
  committee/                 # 운영위원회
  common/                    # 공통 응답 · 예외 · 설정
  commonimage/               # 공용 이미지 · 제작과정 · 전경
  designer/                  # 디자이너 · 연락처 · 아이콘
  guestbook/                 # 방명록
  professor/                 # 교수
  project/                   # 작품 · 미디어 · 해시태그
src/main/resources/
  db/migration/core/         # Flyway 스키마 마이그레이션
  templates/                 # 백오피스 템플릿
  static/                    # 백오피스 정적 파일
src/test/                    # 단위 · 통합 테스트
scripts/                     # 로컬 실행 · 운영 배포
documents/                   # API · 백오피스 · 배포 문서
```

- 도메인별 구성: presentation의 Controller·DTO, application의 Service·Repository 인터페이스, infrastructure의 Repository 구현체, domain의 Entity·Model
- 공개 조회: QueryDSL DTO projection 사용
- 스키마 관리: Flyway 마이그레이션 · JPA `ddl-auto=validate`
- 상세 명세: [API 문서](documents/api.md) · [백오피스 기능](documents/admin-backoffice-features.md)

## 주요 경로

| 경로 | 용도 |
| --- | --- |
| `/api/v1/designers` | 디자이너 목록 |
| `/api/v1/designers/{designerId}` | 디자이너 상세 |
| `/api/v1/common-images/making-process` | 제작과정 이미지 목록 · 페이지 조회 |
| `/api/v1/common-images/exhibition-view` | 전경 이미지 목록 · 페이지 조회 |
| `/admin/login` | 백오피스 로그인 |
| `/admin/common-images` | 공용 이미지 등록·수정·삭제·순서 관리 · ADMIN 전용 |
| `/api/my-docs` | Swagger UI · ADMIN 세션 필요 |
| `/api/api-spec` | OpenAPI 명세 · ADMIN 세션 필요 |
| `/api/images/…` | 업로드 이미지 |

공용 이미지 목록은 인증 없이 조회하며 `page=0`, `size=20`이 기본값이다. `page >= 0`, `size`는 1~100이며 타입별 `priority ASC`로 정렬한다. 타입은 경로로 구분하므로 `type` 파라미터는 없다.

백오피스에서는 타입을 선택하면 목록을 바로 조회한다. 새 이미지는 해당 타입의 활성 `MAX(priority) + 1`로 추가하고, 위·아래 이동으로 순서를 교환한다. 쓰기 작업은 타입별 PostgreSQL transaction advisory lock을 사용하며 대기 제한은 1초다. 다른 타입의 작업은 독립적으로 진행한다.

## 로컬 Docker 실행

- 명령 실행 위치: 프로젝트 루트
- 사전 준비: Docker 실행 · Linux 컨테이너 모드 · 실행 스크립트 사용 시 Bash
- 환경 설정: `.env.example`을 `.env`로 복사하고 DB·Redis·JWT 값 입력
- 기존 `.env` 보유 시 필요한 항목만 수정

```powershell
Copy-Item .env.example .env
```

```sh
bash scripts/run-local.sh
```

- 실행 순서: 환경 파일 확인 → Compose 설정 검증 → 이미지 빌드 → 컨테이너 실행
- API 주소: http://localhost:8080 · PostgreSQL: `localhost:5432` · Redis: `127.0.0.1:6379`
- 백오피스: http://localhost:8080/admin/login · ADMIN 또는 DESIGNER 계정 사용
- 코드 변경 반영: 이미지 재빌드 필요

| 작업 | 명령 |
| --- | --- |
| 소스 변경 후 빌드·실행 | `bash scripts/run-local.sh` |
| 로그 확인 | `docker compose -f compose.local.yml logs -f` |
| 종료·컨테이너 삭제 | `docker compose -f compose.local.yml down` |

## 환경변수

| 변수 | 기본값 | 용도 |
| --- | --- | --- |
| `POSTGRES_USER` | 설정 필요 | DB 계정 |
| `POSTGRES_PASSWORD` | 설정 필요 | DB 비밀번호 |
| `POSTGRES_DB` | 설정 필요 | DB 이름 |
| `REDIS_PASSWORD` | 설정 필요 | Compose Redis 인증 비밀번호 |
| `JWT_SECRET` | 설정 필요 | JWT 서명 키 |
| `JWT_ACCESS_EXP` | 설정 필요 | 액세스 토큰 유효기간 · 밀리초 |
| `API_DOCS_ENABLED` | `true` | Swagger UI · OpenAPI 명세 활성화 |
| `HASHTAG_CLEANUP_CRON` | `-` | 미사용 해시태그 정리 cron · Asia/Seoul 기준 · `-`면 비활성화 |
| `GUESTBOOK_WRITING_STARTS_AT` | `2026-11-12T00:00:00+09:00` | 방명록 작성 시작 시각 · 포함 |
| `GUESTBOOK_WRITING_ENDS_AT` | `2026-11-25T00:00:00+09:00` | 방명록 작성 종료 시각 · 미포함 |

- Compose 실행 기준 · 필수값이 비어 있으면 실행 중단
- 운영 설정 원본: GitHub Repository secret `ENV_FILE`
- 서버 `.env` 직접 수정 시: 다음 배포의 덮어쓰기 방지를 위해 `ENV_FILE`도 함께 수정
- JVM 직접 실행 시 `REDIS_HOST`(기본 localhost), `REDIS_PORT`(기본 6379), `REDIS_PASSWORD`로 연결 설정. Compose는 Redis 서비스 주소를 자동 지정
- `bootRun`은 `.env`를 자동으로 읽지 않으므로 DB·Redis·JWT 설정을 실행 환경에 별도로 전달해야 한다. JVM을 호스트에서 실행하면 Redis 주소는 Compose 서비스명 대신 `localhost`를 사용한다.
- Redis 세션 키 namespace는 `SESSION_REDIS_NAMESPACE`(기본 `dc-exhibition:session`)로 지정. 같은 Redis를 공유하는 별도 환경은 서로 다른 namespace 사용
- 백오피스·Swagger 로그인 세션은 Redis에 저장. 쿠키는 `JSESSIONID`, 미사용 만료는 30분이며 요청 시 갱신. 공개 REST API는 기존 JWT 정책 유지
- 태그 정리 주기 예: `HASHTAG_CLEANUP_CRON='0 0 3 * * SUN'`(매주 일요일 03:00), `'0 0 3 * * *'`(매일 03:00). 값 변경 후 앱 컨테이너 재생성 필요
- 실행 시 활성 프로젝트·디자이너에 활성 연결이 없는 태그를 소프트 삭제. 정리 전까지는 미사용 태그도 `/hashtags`에 노출되며, 정리된 이름을 다시 사용하면 새 태그 ID 생성

## 운영 배포

- 실행 조건: `main` push 또는 `main`에서 수동 실행
- 실행 순서: Docker 빌드 → GHCR 게시 → `.env`·Compose 업로드 → SSH 로그인 → 이미지 pull → 컨테이너 교체
- 이미지 주소: `ghcr.io/<owner>/<repository>/<IMAGE_NAME>:latest`
- Docker 실행: `sudo -n` 사용 · SSH 계정의 비밀번호 없는 sudo 실행 권한 필요
- 서버 사전 준비: Linux amd64 · Docker Engine · Docker Compose · 배포 디렉터리 · SSH 접근
- 외부 네트워크 사전 생성

```sh
docker network create dc-exhibition-be-net
```

| 구분 | 로컬 | 운영 |
| --- | --- | --- |
| Compose 파일 | `compose.local.yml` | `compose.prod.yml` |
| 이미지 | 로컬 소스 직접 빌드 | GHCR 이미지 pull |
| 호스트 포트 | API `8080` · DB `5432` · Redis `127.0.0.1:6379` | 미공개 · 같은 네트워크에서 접근 |
| 네트워크 | Compose 기본 네트워크 | 외부 `dc-exhibition-be-net` |
| 환경 파일 | `.env` | `.env` |

- Nginx 컨테이너 접근: 같은 네트워크의 `dc-exhibition-api:8080`
- 업로드 이미지: `uploads/` → `/app/uploads` · ERROR 로그: `logs/` → `/app/logs`
- DB 데이터: Docker named volume에 보관
- Redis: AOF와 `redis-data` named volume에 세션 보관. 앱 교체 시 세션 유지 가능. 최초 메모리 세션 전환 배포 시 기존 사용자는 재로그인 필요
- API 상태 확인: 컨테이너 실행 상태 기준 · Compose API healthcheck·자동 롤백 미지원
- 상세 구성·Repository secrets: [배포 문서](documents/deployment.md)

## 검증

- 사전 준비: Java 21 · Docker 실행 · PostgreSQL·Redis Testcontainers 사용

```sh
./gradlew test
```

- Windows PowerShell: `./gradlew.bat test`
- CI 실행 조건: `main` 대상 PR 생성·업데이트·재개·리뷰 준비 완료
- CI 검증 명령: `./gradlew --no-daemon test`
- CI·배포 워크플로: 독립 실행 · 테스트 통과를 강제하는 브랜치 보호 설정 여부는 미확인
- 워크플로: [테스트](.github/workflows/test.yml) · [배포](.github/workflows/deploy.yml)

## 프로젝트 규칙

- PR 작성 기준: [PR 템플릿](.github/pull_request_template.md)
- DB 변경: `src/main/resources/db/migration/core/`에 Flyway 마이그레이션 추가
- 환경 파일·업로드 이미지·로그: Git 추적 제외
