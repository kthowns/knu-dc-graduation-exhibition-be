# 전시 조회 API·백오피스 기능 현황

> **최신화일**: 2026-10-07
> **기준**: 현재 Controller, Service, DTO 및 DB 스키마

## 1. 구성

- REST API: `/api/v1`의 공개 조회 GET 엔드포인트와 JWT 로그인
- Designer: 조회·생성·수정·삭제 및 하위 데이터 관리 Service 구현
- 전시 데이터의 생성·수정·삭제 REST 엔드포인트 없음
- 백오피스 화면·세션 인증: 미구현

명세: [조회 REST API](admin-backoffice-api.md)

## 2. 인증

- 조회 GET 엔드포인트: JWT 불필요, `/api/v1/**` permitAll 적용
- 로그인: `POST /api/v1/auth/login`, users 조회·BCrypt 검증·JWT 발급
- 인증 방식: JWT 필터와 stateless 보안 설정

## 3. 현재 조회 기능

| 영역 | 경로 (/api/v1 기준) | 상태 |
|---|---|---|
| 디자이너 | /designers, /designers/{designerId} | 실제 조회 구현 |
| 연락처 | /designers/{designerId}/contacts | 실제 조회 구현 |
| 아이콘 | /designers/{designerId}/icons | 실제 조회 구현 |
| 프로젝트 | /projects, /projects/{projectId}, /projects/{projectId}/files | Controller 스텁 |
| 해시태그 | /hashtags | Controller 스텁 |
| 교수 | /professors | Controller 스텁 |
| 방명록 | /guestbooks | Controller 스텁 |
| 운영위원회 | /committee-teams, /committee-teams/{teamId}/members | Controller 스텁 |

Designer는 삭제 데이터를 제외하고 연락처·아이콘을 응답에 포함한다. 목록은 page·size·majorType을 받고 createdAt·id 오름차순으로 정렬한다. 나머지 조회는 응답 타입이 정의된 스텁이며 data=null을 반환한다.

## 4. 데이터 모델

소스: [초기 Flyway 스키마](../src/main/resources/db/migration/core/V20261003_01__CREATE_PUBLIC_SCHEMA_INIT.sql), [BaseEntity.kt](../src/main/kotlin/com/dc2026/exhibition/common/entity/BaseEntity.kt)

아래는 DB 스키마 필드다. API 필드와 별개이며 스키마 제약과 API 오류 처리는 각 계층의 구현을 따른다. 공통 감사 필드를 제외한 필드는 모두 NOT NULL이다.

| 테이블 | 주요 컬럼 및 SQL 타입 | 관계·제약 |
|---|---|---|
| users | username varchar(255), password varchar(255), role varchar(32), expired_at timestamptz | username 고유 |
| designers | name varchar(255), description text, major_type varchar(255), views bigint DEFAULT 0 | name + major_type 고유 |
| designer_contacts | designer_id uuid, type varchar(255), content varchar(255) | designer_id → designers |
| designer_icons | designer_id uuid, url varchar(255), type varchar(255) | designer_id → designers |
| projects | designer_id uuid, title varchar(255), type varchar(255), content text, views bigint | designer_id → designers, title 고유, DB views 기본값 없음 |
| project_files | project_id uuid, file_type varchar(255), priority integer DEFAULT 0, url varchar(255) | project_id → projects, 프로젝트별 priority·url 각각 고유 |
| hashtags | name varchar(255), usage_count bigint DEFAULT 0 | name 고유 |
| project_hashtags | project_id uuid, hashtag_id uuid | projects·hashtags 참조, hashtag_id + project_id 고유 |
| professors | name varchar(255), campus varchar(255), lab_address varchar(255) | 교수 기본 정보 |
| professor_contacts | professor_id uuid, type varchar(255), value varchar(255) | professor_id → professors |
| guestbooks | author_name varchar(255), content text | 방명록 |
| committee_teams | name varchar(255) | name 고유 |
| committees | committee_team_id uuid, name varchar(255), type varchar(255) | committee_team_id → committee_teams, 팀 + name 고유 |

모든 테이블은 id UUID PK 및 created_at·updated_at·deleted_at, created_by·updated_by·deleted_by를 가진다. SQL created_at·updated_at은 NOT NULL DEFAULT now()이고 삭제 시각과 감사 사용자 UUID는 nullable이다.

### 현재 계층 간 차이

- Project 엔티티와 DB는 title을 요구하지만 프로젝트 요청·응답 DTO에는 title이 없다.
- 프로젝트 views는 엔티티·응답 DTO에서 Long, DB에서 bigint로 일치한다.
- Committee 요청·응답 DTO와 DB에는 type이 있지만 Committee 엔티티에는 type 속성이 없다.
- 교수 연락처 API는 contactType·contactValue, 엔티티·DB는 type·value를 사용한다.
- Hashtag 엔티티의 name은 updatable=false다.
- 디자이너 views와 해시태그 usage_count는 DB·엔티티에 있지만 응답 DTO에는 없다.
- API 응답에는 deletedAt이 없으며, Designer는 DTO 변환과 Service·Repository가 연결되어 있다. 나머지 조회 API의 데이터 처리 로직은 미구현이다.

## 5. Service 기능과 데이터 정책

- DesignerService: 디자이너 생성·수정·삭제, 연락처·아이콘 추가·수정·삭제
- 디자이너 삭제: 연락처·아이콘·프로젝트·파일·해시태그 연결을 같은 트랜잭션에서 soft delete
- 공유 해시태그 원본은 삭제하지 않으며, 이미 삭제된 행의 삭제 정보는 덮어쓰지 않음
- 생성·수정·삭제 Service 메서드는 REST API로 노출하지 않음
- BaseEntity.restore(): 삭제 필드 초기화. 복구 REST 엔드포인트 없음
- 디자이너 수정·삭제 및 하위 데이터 쓰기: 부모 행 잠금과 트랜잭션 적용
- 식별자·감사 정보: UUID v7, JPA 감사 필드, UTC 날짜 사용


## 6. 테스트

- Designer Controller 테스트: 조회 경로·조회 파라미터·응답·오류 처리 검증
- Designer Service 통합 테스트: CRUD·soft delete·DB 제약 검증
- 통합 테스트 환경: PostgreSQL 17 Testcontainers·실제 Flyway·Hibernate validate
