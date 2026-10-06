# 관리자 백오피스 기능 정의서

> **프로젝트**: KNU DC 졸업전시 웹 — 관리자 백오피스
> **최신화**: 2026-10-06
> **대상**: 전시 운영 관리자
> **기준**: 현재 작업 트리의 Controller, DTO, 엔티티, Flyway 및 인증 구현

## 1. 개요와 구현 상태

백오피스는 디자이너, 프로젝트, 해시태그, 교수, 방명록, 운영위원회 팀·팀원을 관리하기 위한 API를 정의한다. 기술 기반은 Kotlin, Spring Boot, Spring Security, JPA, PostgreSQL, Flyway다.

현재 로그인과 Designer 패키지는 구현되어 있다. Designer는 목록·단건 조회·생성·수정·soft delete, 연락처·아이콘 관리 및 디자이너 삭제에 따른 프로젝트 하위 데이터 연쇄 soft delete를 수행한다. 나머지 관리 Controller는 경로·요청·응답 계약만 정의되어 있으며 data가 null인 성공 응답 또는 본문 없는 204를 반환한다.

세부 경로와 DTO는 [API 명세서](admin-backoffice-api.md)를 참고한다.

## 2. 로그인과 관리자 접근

- 사용자 계정과 비밀번호로 로그인하고 JWT accessToken을 발급받는다.
- 계정은 users에서 username 및 deleted_at IS NULL 조건으로 조회한다. BCrypt로 비밀번호를 검증한다.
- 관리 API는 Bearer JWT와 ADMIN 역할을 요구한다. 역할은 현재 ADMIN만 정의되어 있다.
- JWT에는 사용자 UUID와 역할, 발급·만료 시각이 포함된다.
- Admin Key 인증은 현재 구현과 다르므로 사용하지 않는다.
- 계정 등록·수정·삭제, 토큰 갱신·로그아웃 API 및 사용자 expiredAt 확인은 구현되어 있지 않다.

## 3. 관리 기능

| 영역 | Controller에 정의된 기능 | 요청 및 응답의 주요 내용 |
|---|---|---|
| 디자이너 | 목록, 단건, 생성, 수정, 삭제 | 이름, 소개, 전공. 목록은 page·size 및 선택 majorType을 받는다. 단건은 활성 연락처·아이콘을 포함하고 없거나 삭제된 디자이너는 404다. |
| 디자이너 연락처 | 목록, 추가, 수정, 삭제 | type: EMAIL / PHONE / INSTAGRAM, content |
| 디자이너 아이콘 | 목록, 추가, 수정, 삭제 | url, type: BLACK / HOVERED |
| 프로젝트 | 목록, 단건, 생성, 수정, 삭제 | 생성은 designerId, type, files, content, hashtags. 수정은 designerId 제외. 목록은 page·size, 선택 designerId·type을 받는다. |
| 프로젝트 파일 | 목록 | 생성·수정 요청에 파일 목록을 포함한다. 파일 항목은 fileType: IMAGE / VIDEO, priority, url이다. |
| 프로젝트 해시태그 | 프로젝트 생성·수정 요청 및 상세 응답에 포함 | 요청은 문자열 목록, 상세 응답은 연결 id·hashtagId·hashtagName이다. 별도 연결 관리 API는 없다. |
| 해시태그 | 목록, 생성, 수정, 삭제 | name. 목록은 선택 keyword를 받으며 페이지 응답 타입이지만 page·size 파라미터는 없다. |
| 교수 | 목록, 생성, 수정, 삭제 | name, campus, labAddress. 목록은 page·size 및 선택 campus를 받는다. 응답 DTO는 contacts를 포함한다. |
| 교수 연락처 | 추가, 수정, 삭제 | contactType: PHONE / EMAIL / INSTAGRAM, contactValue |
| 방명록 | 목록, 생성, 수정, 삭제 | authorName, content. 목록은 page·size 및 sort(기본 createdAt,desc)를 받는다. |
| 운영위원회 팀 | 목록, 생성, 수정, 삭제 | name. 팀 목록은 배열이며 페이지·필터 파라미터가 없다. 응답 members는 nullable이다. |
| 운영위원회 팀원 | 목록, 추가, 수정, 삭제 | name, type: LEADER / MEMBER |

디자이너 전공은 VISUAL / INDUSTRIAL, 프로젝트 유형은 VISUAL / INDUSTRIAL / DS다. 요청에 files가 필요하지만 빈 배열 금지 선언은 없으며 hashtags는 생략 시 빈 목록이다. 파일 교체·순서 재계산·해시태그 신규 생성 및 연결 정책은 아직 구현되어 있지 않다.

현재 해시태그·교수·방명록·팀 단건 조회, 교수 연락처 목록, 조회수 초기화, 파일 개별 변경·우선순위 일괄 변경 API는 없다. includeDeleted와 includeMembers도 정의되어 있지 않다.

## 4. 데이터 모델

소스: [초기 Flyway 스키마](../src/main/resources/db/migration/core/V20261003_01__CREATE_PUBLIC_SCHEMA_INIT.sql), [BaseEntity.kt](../src/main/kotlin/com/dc2026/exhibition/common/entity/BaseEntity.kt)

아래는 DB 스키마 필드다. API 필드와 별개이며 스키마 제약이 현재 관리 API에서 오류 응답으로 처리된다는 의미는 아니다. 공통 감사 필드를 제외한 필드는 모두 NOT NULL이다.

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
- Hashtag 엔티티의 name은 updatable=false지만 수정 Controller 및 DTO는 정의되어 있다.
- 디자이너 views와 해시태그 usage_count는 DB·엔티티에 있지만 응답 DTO에는 없다.
- API 응답에는 deletedAt이 없으며, Designer는 DTO 변환과 Service·Repository가 연결되어 있다. 나머지 관리 API의 변환·서비스 로직은 아직 없다.

## 5. 공통 정책과 적용 범위

### ID와 감사 정보

BaseEntity는 UUID v7 생성을 선언한다. createdAt·updatedAt과 createdBy·updatedBy는 JPA 감사 기능을 사용한다. 날짜는 Instant 기반이며 DB 연결과 Hibernate의 시간대는 UTC로 설정되어 있다. BaseEntity의 created_by 매핑은 nullable=false지만 초기 SQL은 nullable이므로 스키마와 매핑에 차이가 있다.

### Soft Delete

BaseEntity.delete(userId)는 deletedAt과 deletedBy를 설정한다. BaseEntity.restore()는 향후 사용을 위해 유지하며 두 삭제 필드를 null로 초기화한다. 현재 백오피스에서는 복구 API를 제공하거나 이 메서드를 호출하지 않는다. 삭제된 데이터는 DB에만 보존하고 백오피스 목록·조회·수정 대상에서 제외한다. includeDeleted 같은 삭제 데이터 관리 기능도 제공하지 않는다.

상위 데이터 soft delete 시 하위 소유 데이터도 함께 soft delete한다. 디자이너의 연락처·아이콘, 프로젝트의 파일·해시태그 연결, 위원회 팀의 팀원, 교수의 연락처가 해당한다. 공유 해시태그 원본은 프로젝트 삭제 시 삭제하지 않는다. 현재 Designer–Project의 외래키와 JPA 관계를 유지하고 디자이너 삭제 시 소속 프로젝트도 함께 soft delete한다. 프로젝트 삭제 처리는 Project 측 인터페이스로 분리하여 Designer가 Project 엔티티를 직접 변경하지 않는다.

Designer는 활성 데이터만 조회·수정하며 하위 데이터 조회에서도 활성 부모를 검증한다. 상위 삭제는 연락처·아이콘·프로젝트·파일·해시태그 연결을 같은 트랜잭션에서 삭제하고 실패 시 롤백한다. 기존 삭제 데이터의 삭제 시각·삭제자는 유지한다. 다른 관리 Controller에는 이 정책이 아직 연결되지 않았다. 로그인 계정 조회는 deleted_at IS NULL을 적용한다.

### 응답과 검증

성공 응답은 message와 data, 오류 응답은 errorCode·message·errors 구조다. success 필드는 없다. page·size 목록 계약에는 content·totalPages·totalElements·page·size·hasNext가 포함된다.

DTO에는 NotBlank·NotNull 등의 검증 선언이 있고 Controller는 요청 본문에 Valid를 선언한다. 프로젝트 파일 목록의 중첩 Valid, URL 형식 검증, priority 범위 검증은 없다. 검증 예외는 COMMON_0002로 처리한다. Designer는 리소스 없음·삭제 데이터·다른 디자이너 소유 하위 ID를 404로, 같은 이름·전공 조합을 409로 처리한다. 고유 제약이 삭제된 행에도 적용되므로 동일 조합 재등록은 허용하지 않는다. Designer의 잘못된 JSON·Enum·UUID는 400이다. Security 단계 오류의 공통 본문은 보장되지 않는다.


### Designer 조회와 동시 변경

Designer 목록은 page >= 0, size 1~100을 검증하고 createdAt·id 오름차순으로 정렬한다. 페이지의 연락처·아이콘은 각 한 번의 일괄 조회로 조합한다. 하위 데이터 쓰기와 상위 삭제는 같은 디자이너 행에 쓰기 잠금을 사용하여 직렬화한다. 향후 Project 생성·변경도 디자이너 잠금을 먼저 얻은 뒤 활성 상태를 확인해야 삭제와 동시에 새 프로젝트가 연결되는 일을 방지할 수 있다.

## 6. 테스트 실행

Docker를 실행한 상태에서 `./gradlew test`로 전체 테스트를 실행한다. 통합 테스트는 Testcontainers의 PostgreSQL 17을 사용하며 로컬 개발 DB나 환경변수의 DB 계정에 연결하지 않는다. Spring Boot의 ServiceConnection이 컨테이너의 연결 정보를 제공한다.

integration 프로필은 실제 core Flyway 마이그레이션을 적용하고 Hibernate ddl-auto=validate로 엔티티 매핑을 검증한다. H2 및 Hibernate 자동 스키마 생성은 사용하지 않는다. Designer 통합 테스트는 CRUD·감사 필드·삭제 데이터 제외·하위 소유 관계·연쇄 soft delete·트랜잭션 롤백과 DB 외래키·고유 제약을 확인한다. Controller 테스트는 별도로 HTTP 응답과 요청 검증을 확인한다.
