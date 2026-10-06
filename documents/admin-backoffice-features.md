# 관리자 백오피스 기능 정의서

> **프로젝트**: KNU DC 졸업전시 웹 — 관리자 백오피스
> **최신화**: 2026-10-06
> **대상**: 전시 운영 관리자
> **기준**: 현재 작업 트리의 Controller, DTO, 엔티티, Flyway 및 인증 구현

## 1. 개요와 구현 상태

백오피스는 디자이너, 프로젝트, 해시태그, 교수, 방명록, 운영위원회 팀·팀원을 관리하기 위한 API를 정의한다. 기술 기반은 Kotlin, Spring Boot, Spring Security, JPA, PostgreSQL, Flyway다.

현재 로그인은 실제 계정 조회와 JWT 발급을 수행한다. 관리 Controller들은 경로·요청·응답 타입이 정의된 상태이며, 비즈니스 로직이나 영속성 처리는 연결되지 않았다. DesignerService도 비어 있다. 관리 조회·생성·수정는 data가 null인 성공 응답, 삭제는 본문 없는 204를 반환한다. 아래 기능은 Controller에 정의된 범위이며 데이터 관리가 실제로 완료되는 상태를 뜻하지 않는다.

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
| 디자이너 | 목록, 생성, 수정, 삭제 | 이름, 소개, 전공. 목록은 page·size 및 선택 majorType을 받는다. 응답 DTO는 연락처·아이콘 목록을 포함한다. |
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

현재 디자이너·해시태그·교수·방명록·팀 단건 조회, 교수 연락처 목록, 조회수 초기화, 파일 개별 변경·우선순위 일괄 변경 API는 없다. includeDeleted와 includeMembers도 정의되어 있지 않다.

## 4. 데이터 모델

소스: [초기 Flyway 스키마](../src/main/resources/db/migration/core/V20261003_01__CREATE_PUBLIC_SCHEMA_INIT.sql), [BaseEntity.kt](../src/main/kotlin/com/dc2026/exhibition/common/entity/BaseEntity.kt)

아래는 DB 스키마 필드다. API 필드와 별개이며 스키마 제약이 현재 관리 API에서 오류 응답으로 처리된다는 의미는 아니다. 공통 감사 필드를 제외한 필드는 모두 NOT NULL이다.

| 테이블 | 주요 컬럼 및 SQL 타입 | 관계·제약 |
|---|---|---|
| users | username varchar(255), password varchar(255), role varchar(32), expired_at timestamptz | username 고유 |
| designers | name varchar(255), description text, major_type varchar(255), views int DEFAULT 0 | name + major_type 고유 |
| designer_contacts | designer_id uuid, type varchar(255), content varchar(255) | designer_id → designers |
| designer_icons | designer_id uuid, url varchar(255), type varchar(255) | designer_id → designers |
| projects | designer_id uuid, title varchar(255), type varchar(255), content text, views bigint | designer_id → designers, title 고유, DB views 기본값 없음 |
| project_files | project_id uuid, file_type varchar(255), priority integer DEFAULT 0, url varchar(255) | project_id → projects, 프로젝트별 priority·url 각각 고유 |
| hashtags | name varchar(255), usage_count int DEFAULT 0 | name 고유 |
| project_hashtags | project_id uuid, hashtag_id uuid | projects·hashtags 참조, hashtag_id + project_id 고유 |
| professors | name varchar(255), campus varchar(255), lab_address varchar(255) | 교수 기본 정보 |
| professor_contacts | professor_id uuid, type varchar(255), value varchar(255) | professor_id → professors |
| guestbooks | author_name varchar(255), content text | 방명록 |
| committee_teams | name varchar(255) | name 고유 |
| committees | committee_team_id uuid, name varchar(255), type varchar(255) | committee_team_id → committee_teams, 팀 + name 고유 |

모든 테이블은 id UUID PK 및 created_at·updated_at·deleted_at, created_by·updated_by·deleted_by를 가진다. SQL created_at·updated_at은 NOT NULL DEFAULT now()이고 삭제 시각과 감사 사용자 UUID는 nullable이다.

### 현재 계층 간 차이

- Project 엔티티와 DB는 title을 요구하지만 프로젝트 요청·응답 DTO에는 title이 없다.
- 프로젝트 views는 엔티티에서 Int, DB에서 bigint, 응답 DTO에서 Long이다.
- Committee 요청·응답 DTO와 DB에는 type이 있지만 Committee 엔티티에는 type 속성이 없다.
- 교수 연락처 API는 contactType·contactValue, 엔티티·DB는 type·value를 사용한다.
- Hashtag 엔티티의 name은 updatable=false지만 수정 Controller 및 DTO는 정의되어 있다.
- 디자이너 views와 해시태그 usage_count는 DB·엔티티에 있지만 응답 DTO에는 없다.
- API 응답에는 deletedAt이 없으며, 위 DB 제약과 API 계약을 연결하는 변환·서비스 로직은 아직 없다.

## 5. 공통 정책과 적용 범위

### ID와 감사 정보

BaseEntity는 UUID v7 생성을 선언한다. createdAt·updatedAt과 createdBy·updatedBy는 JPA 감사 기능을 사용한다. 날짜는 Instant 기반이며 DB 연결과 Hibernate의 시간대는 UTC로 설정되어 있다. BaseEntity의 created_by 매핑은 nullable=false지만 초기 SQL은 nullable이므로 스키마와 매핑에 차이가 있다.

### Soft Delete

BaseEntity.delete(userId)는 deletedAt과 deletedBy를 설정한다. 복구 메서드와 복구 API는 제공하지 않는다. 삭제된 데이터는 DB에만 보존하고 백오피스 목록·조회·수정 대상에서 제외한다. includeDeleted 같은 삭제 데이터 관리 기능도 제공하지 않는다.

상위 데이터 soft delete 시 하위 소유 데이터도 함께 soft delete한다. 디자이너의 연락처·아이콘, 프로젝트의 파일·해시태그 연결, 위원회 팀의 팀원, 교수의 연락처가 해당한다. 공유 해시태그 원본은 프로젝트 삭제 시 삭제하지 않는다. Designer–Project 소유 관계와 디자이너 삭제 시 프로젝트 처리는 관계 설계 논의 후 확정한다.

현재 관리 Controller는 delete 메서드를 호출하지 않으며 삭제 제외·연쇄 soft delete 로직도 아직 연결되어 있지 않다. 위 정책은 서비스 구현 시 적용한다. 로그인 계정 조회는 deleted_at IS NULL을 적용한다.

### 응답과 검증

성공 응답은 message와 data, 오류 응답은 errorCode·message·errors 구조다. success 필드는 없다. page·size 목록 계약에는 content·totalPages·totalElements·page·size·hasNext가 포함된다.

DTO에는 NotBlank·NotNull 등의 검증 선언이 있고 Controller는 요청 본문에 Valid를 선언한다. 프로젝트 파일 목록의 중첩 Valid, URL 형식 검증, priority 범위 검증은 없다. 검증 예외는 COMMON_0002로 처리한다. 현재 리소스 없음·중복 충돌 및 Security 단계 오류의 공통 본문은 관리 API에서 보장되지 않는다.
