# 전시 API·백오피스 기능 현황

> **최신화일**: 2026-11-10
> **기준**: 현재 Controller, Service, DTO 및 DB 스키마

## 1. 구성

- REST API: `/api/v1`의 공개 조회·방명록 익명 작성·JWT 로그인
- Designer: 조회·생성·수정·삭제 및 하위 데이터 관리 Service 구현
- 방명록은 익명 작성 REST API 제공. 그 외 전시 데이터 생성·수정·삭제 REST 엔드포인트 없음
- 백오피스: Thymeleaf 로그인·대시보드·관리 영역 화면, ADMIN·DESIGNER 세션 인증
- Designer 백오피스: 목록·등록·수정·삭제, 연락처 관리, 기본·호버 이미지 업로드·미리보기·저장
- 방명록 백오피스: 삭제된 글을 포함한 목록 조회와 soft delete
- 운영위원회 백오피스: 활성 팀·팀원 조회 및 ADMIN CRUD
- 교수 백오피스: 목록·등록·수정·삭제, 주전공·부전공 자유 입력, 캠퍼스 필터·↑↓ 표시 순서·프로필 이미지 및 연락처 CRUD
- 교수 등록·수정 시 주전공 필수·부전공 선택, 각각 최대 64자. 빈 부전공은 null로 저장한다. 기존 전공 미지정 데이터는 주전공 null을 유지하며 관리 화면에서 입력하여 저장
- 작품 백오피스: 목록·등록·수정·삭제, 이미지 업로드·YouTube 영상·파일 순서·태그 연결 관리
- 작품 바로가기: 선택 http(s) URL을 기본 정보에서 입력·수정·제거한다. 최대 255자, 빈 값은 null이며 상세 응답에만 포함한다.
- 해시태그는 작품 편집에서 관리하며 별도 관리자 메뉴·페이지 없음
- 문의·버그 제보: ADMIN·DESIGNER 공통 상단 로그아웃 옆 버튼으로 모달 작성·제출. 텍스트 필수·최대 5,000자, 작성자와 감사 정보는 세션 계정 기준 기록
- 문의사항 대시보드: ADMIN만 작성자·내용·KST 작성 시간·확인 여부 조회. 미확인 우선·같은 상태는 최신순, 20건 페이지 및 확인 상태 필터 지원
- ADMIN 메인 대시보드 진입 시 미확인 리포트가 있으면 개수와 목록 이동 버튼을 모달로 안내. 닫기·Escape로 닫을 수 있으며 확인 완료 버튼을 누르면 checked와 수정 감사 정보 갱신. 목록 열람이나 알림 닫기만으로는 확인 처리하지 않으며 제출자용 목록·수정·삭제 기능 없음

명세: [REST API](api.md)

## 2. 인증

- 조회 GET 엔드포인트: JWT 불필요, `/api/v1/**` permitAll 적용
- 로그인: `POST /api/v1/auth/login`, users 조회·BCrypt 검증·JWT 발급
- REST 인증: JWT 필터와 stateless 보안 설정
- 백오피스 인증: 활성 users 계정·BCrypt 비밀번호·ADMIN/DESIGNER 역할·만료 시각 확인 후 세션 생성
- 계정 만료: 모든 역할에서 expired_at <= 현재 시각이면 로그인 차단. 기존 세션도 요청마다 DB 상태를 확인해 만료·삭제·역할 또는 디자이너 연결 변경 시 종료
- ADMIN은 전체 백오피스 접근, DESIGNER는 대시보드·본인 Designer·본인 작품 관리에 접근. 로그인 화면과 정적 자산은 인증 없이 제공
- Query는 principal의 디자이너 ID를 실제 조회 조건에 포함하며 별도 인가용 계정·소유자 조회를 하지 않는다. 본인 범위 밖의 상세 조회는 404로 처리한다. Command는 조회한 엔티티의 소유권을 검증하고 불일치 시 403으로 차단한다.
- 백오피스 POST 폼: CSRF 보호, 로그아웃 시 세션 종료

### 이미지 저장

- `POST /admin/uploads/images`: ADMIN 또는 DESIGNER 세션과 CSRF 토큰이 필요한 multipart 업로드. 파일 필드는 `file`
- 성공: 파일 저장과 DB 감사 기록 커밋 후 HTTP 201, `{"url":"/api/images/<UUID>.png"}`. 반환 URL을 DesignerIcon·ProjectFile·Professor 프로필 이미지 URL에 저장
- JPEG·PNG·GIF 지원, 파일당 최대 8MB·2,500만 픽셀. 파일명·요청 Content-Type 대신 실제 이미지 형식 검증
- `GET /api/images/**`, `HEAD /api/images/**`: 인증 없이 이미지 제공. Spring ResourceHandler 사용
- 기본 저장 위치: `./uploads`. `storage.local.directory`로 변경 가능
- 기본 URL 접두사: `/api/images`. `storage.local.public-base-url`에 공개 도메인을 설정하면 절대 URL 반환
- 저장소 계약: `ImageStorage.store(ImageFile): StoredImage`, `delete(StoredImage)`. 로컬 경로·MultipartFile을 계약에 노출하지 않으며 저장소 구현이 공개 URL 반환. delete는 업로드 실패 보상 처리용이며 REST 삭제 API 없음
- 저장소 패키지: `backoffice/application/storage`, `backoffice/infrastructure/storage`
- S3·R2 저장소 구현 및 브라우저 직접 업로드는 미구현
- 업로드 성공 감사: uploaded_files에 URL·실제 바이트 크기·검증된 MIME 형식·BaseEntity 감사 필드 기록. created_by·updated_by는 로그인한 User ID
- 감사 기록은 별도 REQUIRES_NEW 트랜잭션으로 커밋을 완료한 후 반환. DB 저장·커밋 실패 시 저장 파일 삭제를 시도하고 HTTP 500·일반적인 재시도 메시지 반환
- DB 기록 실패·파일 삭제 실패는 서버 ERROR 로그에 원인 기록. 저장 중 쓰기 실패도 부분 파일 삭제를 시도
- 파일 시스템과 DB의 완전한 원자성은 보장하지 않음. 프로세스 종료·보상 삭제 실패 시 파일이 남을 수 있음
- 업로드는 DesignerIcon을 생성하지 않음. 연결 상태·미연결 파일 정리 스케줄러·추가 업로드 제한·감사 조회 API 없음

### 관리 화면

| 경로 | 화면 | 제공 기능 |
|---|---|---|
| GET /admin/login | 로그인 | 계정·비밀번호 입력, 실패·로그아웃 안내 |
| POST /admin/login | 로그인 처리 | ADMIN·DESIGNER 계정 인증, 세션 생성 |
| GET /admin | 대시보드 | 관리 메뉴·영역별 바로가기 및 디자이너·작품·교수·방명록·디자이너 계정 수, 운영위원회 팀·팀원 수. 삭제 항목 제외, DESIGNER는 본인 디자이너·작품 수만 표시 |
| GET /admin/designers | 디자이너 | 전공 필터·등록일 오름차순(기본)·이름/조회수 오름차순·내림차순·20건 단위 페이지 목록·ADMIN 조회수 표시 |
| GET /admin/designers/new | 디자이너 등록 | 이름·영문 이름·소개·전공 입력 |
| GET /admin/designers/{id} | 디자이너 수정 | 기본 정보·연락처·이미지 관리 |
| GET /admin/projects | 작품 | 디자이너·유형 필터·작품명/조회수 오름차순·내림차순·20건 단위 목록·ADMIN 조회수 표시 |
| GET /admin/projects/new | 작품 등록 | 디자이너·작품명·유형·본문·파일·태그 입력 |
| GET /admin/projects/{id} | 작품 수정 | 작품 정보·파일·태그 수정, 디자이너는 읽기 전용 |
| GET /admin/professors | 교수 | 캠퍼스 필터·20건 단위 목록·↑↓ 순서 변경 |
| GET /admin/professors/new | 교수 등록 | 이름·캠퍼스·연구실 주소·주전공·부전공 입력, 선택 프로필 이미지 업로드 |
| GET /admin/professors/{id} | 교수 수정 | 기본 정보·연락처 CRUD·교수 삭제 |
| GET /admin/guestbooks | 방명록 | 삭제 포함 목록·20건 페이지·KST 작성일·삭제 상태 |
| POST /admin/guestbooks/{id}/delete | 방명록 삭제 | ADMIN 세션·CSRF 검증 후 soft delete |
| GET /admin/committee-teams | 운영위원회 | 팀 목록·팀 등록 |
| GET /admin/committee-teams/{id} | 운영위원회 팀 | 팀 이름 수정·팀원 CRUD·팀 삭제 |
| GET /admin/users | 계정 | 활성 DESIGNER 계정 목록·생성·비밀번호 재설정·soft delete·KST 만료 시각 관리 |
| POST /admin/reports | 문의·버그 제보 | ADMIN·DESIGNER 제출, CSRF 필수, 성공 201 JSON |
| GET /admin/reports | 문의사항 | ADMIN 전용 작성자·내용·작성 시간·확인 상태 목록 |
| POST /admin/reports/{id}/check | 문의 확인 | ADMIN 전용 확인 완료 처리, CSRF 필수 |
| POST /admin/users | 계정 생성 | 로그인 ID·Designer·KST 만료 시각 입력, UUIDv4 비밀번호 1회 표시 |
| POST /admin/users/{id}/reset-password | 비밀번호 재설정 | UUIDv4 재생성, BCrypt 저장, 1회 표시 |
| POST /admin/users/{id}/delete | 계정 삭제 | soft delete |
| POST /admin/users/{id}/expiration | 만료 수정 | DESIGNER 한 계정 만료 시각 변경 |
| POST /admin/users/expiration | 일괄 만료 수정 | 활성 DESIGNER 전체 만료 시각 변경, ADMIN 제외 |
| POST /admin/logout | 로그아웃 | 세션 종료, 로그인 화면 이동 |

- 로그인 계정은 users의 ADMIN 또는 활성 Designer에 연결된 DESIGNER를 사용한다. 기본 계정 자동 생성 없음
- 관리자 계정은 DB에서 직접 관리하며 백오피스 메뉴·관리 페이지를 제공하지 않는다.
- 세션은 Redis에 저장되며 비활성 30분 후 만료된다.
- 세션 쿠키는 HttpOnly·SameSite=Lax를 사용한다.
- `/admin/**`는 세션 인증 체인, REST는 JWT 체인을 사용하며 인증을 공유하지 않는다.

### Designer 관리

- `POST /admin/designers`: 등록. 성공 후 수정 화면으로 이동
- `POST /admin/designers/{id}`: 기본 정보 수정
- `POST /admin/designers/{id}/delete`: Designer 및 연락처·아이콘·연결 작품·작품 하위 데이터·연결 DESIGNER 계정 soft delete
- 연락처 유형: EMAIL·PHONE·INSTAGRAM·ETC. URL은 선택 입력·최대 255자이며 빈 값은 NULL로 저장. http·https·mailto·tel 허용.
- `POST /admin/designers/{id}/contacts`: 연락처 추가
- `POST /admin/designers/{id}/contacts/{contactId}`: 연락처 수정
- `POST /admin/designers/{id}/contacts/{contactId}/delete`: 연락처 soft delete
- `POST /admin/designers/{id}/icons`: 이미지 정보 추가
- `POST /admin/designers/{id}/icons/{iconId}`: 이미지 정보 수정
- `POST /admin/designers/{id}/icons/{iconId}/delete`: 이미지 정보 soft delete
- BLACK: 기본 프로필 이미지. HOVERED: 호버 프로필 이미지
- 이미지 선택 시 업로드 API 호출 → 반환 URL로 미리보기 → 저장 버튼으로 DesignerIcon 반영
- 기본 정보 입력 오류·중복 등록은 입력값을 유지하고 오류 표시. 연락처·이미지 오류는 수정 화면에 안내
- 파일 교체·아이콘 삭제·Designer 삭제 시 실제 이미지 파일은 보관. 업로드 후 저장하지 않은 파일도 자동 정리하지 않음
- 비즈니스 로직과 삭제 감사 정보는 기존 DesignerService 및 세션의 AuthUser 사용

## 3. 현재 조회 기능

| 영역 | 경로 (/api/v1 기준) | 상태 |
|---|---|---|
| 디자이너 | /designers, /designers/{designerId} | 실제 조회 구현 |
| 연락처 | /designers/{designerId}/contacts | 실제 조회 구현 |
| 아이콘 | /designers/{designerId}/icons | 실제 조회 구현 |
| 프로젝트 | /projects, /projects/{projectId}, /projects/{projectId}/files | 활성 작품·파일·디자이너·태그 조회 |
| 해시태그 | /hashtags | 활성 태그·keyword·페이지 조회 |
| 교수 | /professors, /professors/{professorId}, /professors/{professorId}/contacts | 활성 교수·연락처 공개 조회 |
| 방명록 | /guestbooks | 삭제 제외 공개 조회·기간 제한 익명 작성 |
| 운영위원회 | /committee-teams, /committee-teams/{teamId}/members | 활성 팀·팀원 공개 조회 |

모든 공개 조회는 실제 데이터를 반환한다. Designer 목록은 createdAt·id 오름차순, 교수는 priority 오름차순, 작품·방명록은 생성일 최신순이며 삭제된 데이터는 제외한다.

### 작품 관리

- POST `/admin/projects`: 작품 등록
- POST `/admin/projects/{id}`: 작품명·유형·본문·파일·태그 연결 수정
- POST `/admin/projects/{id}/delete`: 작품·활성 파일·활성 태그 연결 soft delete
- ADMIN 또는 DESIGNER 세션·CSRF 및 Service의 소유자·쓰기 권한 검사 적용
- 디자이너는 등록 시 지정. Entity의 연결은 updatable=false이며 수정 요청·화면에는 변경 기능 없음
- 디자이너 소개 필수·최대 300자, 작품 제목 최대 255자·본문 필수·최대 500자
- 파일 URL 최대 255자, 작품 해시태그 최대 3개·각 10자 이내 (# 접두사와 앞뒤 공백 제외)
- 이미지 선택 시 기존 업로드 API → 미리보기 → 작품 저장. 파일 유형 VIDEO는 YouTube 링크만 지원
- YouTube 링크를 watch URL로 정규화하고 고정 YouTube 호스트의 embed URL로 iframe 제공
- 파일 추가·제거·위아래 이동 후 0부터 순서를 재부여. 파일과 태그가 없어도 저장 가능
- 변경 없는 파일·태그 연결은 ID 유지. 변경·제거된 파일/연결은 soft delete 후 필요한 새 행 생성
- 제목·작품별 파일 URL/순서·태그 연결·태그 이름은 활성 행끼리만 unique
- 공유 태그 생성 경쟁은 INSERT ON CONFLICT DO NOTHING 후 QueryDSL 조회로 기존 태그 재사용
- 변경·삭제는 Designer → Project 비관락 순서 유지. 작품 삭제 시 공유 태그 원본·실제 이미지 파일은 유지
- 복구·hard delete·영상 바이너리 업로드·디자이너 변경 없음

### 교수 관리

- POST `/admin/professors`: 교수 등록
- POST `/admin/professors/{id}`: 기본 정보 수정
- POST `/admin/professors/{id}/delete`: 교수와 활성 연락처 soft delete
- POST `/admin/professors/{id}/contacts`: 연락처 추가
- POST `/admin/professors/{id}/contacts/{contactId}`: 연락처 종류·값 수정
- POST `/admin/professors/{id}/contacts/{contactId}/delete`: 연락처 soft delete
- ADMIN 세션·CSRF 및 Service ADMIN 권한 검사 적용
- 필수 문자열 최대 255자. 연락처 유형은 PHONE·EMAIL·INSTAGRAM
- 캠퍼스는 자유 문자열, 조회 필터는 정확한 일치. 기본 정보 입력 오류 시 입력값 유지
- 교수는 priority 오름차순, 연락처는 생성일 최신순. 교수 priority가 같을 경우 createdAt·id 내림차순을 보조 정렬로 사용
- priority는 양수·활성 교수 간 중복 금지. 신규 등록 시 마지막 priority + 1 자동 부여하며 숫자 직접 입력 기능 없음
- POST `/admin/professors/{id}/move`: direction=up/down으로 인접 교수와 순서 교환. ADMIN·CSRF 보호
- 캠퍼스 필터가 있는 화면은 순서 버튼 비활성. 전체 캠퍼스 목록에서 순서를 변경하며 이동한 교수가 있는 페이지로 리다이렉트
- 기존 데이터는 생성일 최신순을 유지하도록 priority를 부여. 삭제된 행은 보관하며 삭제 후 번호에 빈 구간이 생길 수 있음
- 프로필 이미지는 선택 사항. 기존 업로드 API로 저장한 URL을 profileImageUrl에 반영하며 목록 썸네일·편집 미리보기 제공
- 프로필 URL은 최대 255자. 이미지 교체·제거는 기본 정보 저장 시 적용하며 제거 시 NULL 저장, 실제 파일 보관
- 교수 삭제 시 기존 삭제 연락처의 감사 정보는 유지. 관리자 조회도 삭제 데이터 제외
- 이름·연락처 값의 중복은 허용. priority에는 partial unique index·양수 CHECK 적용. 복구·hard delete 없음

### 운영위원회 관리

- POST `/admin/committee-teams`: 팀 등록
- POST `/admin/committee-teams/{id}`: 팀 이름 수정
- POST `/admin/committee-teams/{id}/delete`: 팀과 활성 팀원 soft delete
- POST `/admin/committee-teams/{id}/members`: 팀원 추가
- POST `/admin/committee-teams/{id}/members/{memberId}`: 팀원 이름·역할 수정
- POST `/admin/committee-teams/{id}/members/{memberId}/delete`: 팀원 soft delete
- 모든 쓰기는 ADMIN 세션·CSRF 및 Service ADMIN 권한 검사 적용
- 팀·팀원 이름은 필수·최대 32자. LEADER·MEMBER만 지원
- 팀장은 최대 한 명이며 팀장 없는 팀도 허용. 팀장 교체는 기존 팀장 MEMBER 변경 후 다른 팀원 LEADER 지정
- 팀은 createdAt·id 내림차순, 팀원은 LEADER 우선·이름 오름차순. 같은 이름은 id 오름차순
- 공개·관리자 조회 모두 삭제된 팀·팀원 제외. 복구·hard delete 기능 없음

## 4. 데이터 모델

소스: [초기 Flyway 스키마](../src/main/resources/db/migration/core/V20261003_01__CREATE_PUBLIC_SCHEMA_INIT.sql), [BaseEntity.kt](../src/main/kotlin/com/dc2026/exhibition/common/entity/BaseEntity.kt)

아래는 모든 core Flyway 마이그레이션을 적용한 DB 스키마 필드다. API 필드와 별개이며 스키마 제약과 API 오류 처리는 각 계층의 구현을 따른다. 공통 감사 필드·교수 프로필 이미지 URL·교수 전공·디자이너 연락처 URL·작품 썸네일 URL·User designer_id를 제외한 필드는 모두 NOT NULL이다.

| 테이블 | 주요 컬럼 및 SQL 타입 | 관계·제약 |
|---|---|---|
| users | username varchar(255), password varchar(255), role varchar(32), expired_at timestamptz, designer_id uuid NULL | 활성 username 고유, 활성 DESIGNER의 designer_id 고유, designer_id → designers |
| uploaded_files | url varchar(255), size_bytes bigint, content_type varchar(64) | size_bytes > 0, created_by NOT NULL, 업로드 성공 감사 기록 |
| designers | name varchar(255), english_name varchar(64), description text, major_type varchar(255), views bigint DEFAULT 0 | 활성 행만 name + major_type 고유(partial unique index) |
| designer_contacts | designer_id uuid, type varchar(255), content varchar(255), url varchar(255) NULL | designer_id → designers |
| designer_icons | designer_id uuid, url varchar(255), type varchar(255) | designer_id → designers |
| projects | designer_id uuid, title varchar(255), type varchar(255), content text, views bigint, thumbnail_url varchar(255) NULL | designer_id → designers, 활성 title 고유, DB views 기본값 없음 |
| project_files | project_id uuid, file_type varchar(255), priority integer DEFAULT 0, url varchar(255) | project_id → projects, 활성 프로젝트별 priority·url 각각 고유 |
| hashtags | name varchar(255), usage_count bigint DEFAULT 0 | 활성 name 고유 |
| project_hashtags | project_id uuid, hashtag_id uuid | projects·hashtags 참조, 활성 hashtag_id + project_id 고유 |
| professors | name varchar(255), campus varchar(255), lab_address varchar(255), priority bigint, profile_image_url varchar(255) NULL, primary_major varchar(64) NULL, secondary_major varchar(64) NULL | priority > 0, 활성 priority 고유, 기존 주전공 미지정 보존을 위해 DB 전공 컬럼은 nullable |
| professor_contacts | professor_id uuid, type varchar(255), value varchar(255) | professor_id → professors |
| guestbooks | author_name varchar(255), content text | 방명록 |
| committee_teams | name varchar(255) | 활성 행만 name 고유 |
| committees | committee_team_id uuid, name varchar(255), type varchar(255) | committee_team_id → committee_teams, 활성 팀 내 name 고유·활성 LEADER 최대 한 명 |

모든 테이블은 id UUID PK 및 created_at·updated_at·deleted_at, created_by·updated_by·deleted_by를 가진다. SQL created_at·updated_at은 NOT NULL DEFAULT now()이고 삭제 시각과 감사 사용자 UUID는 nullable이다. uploaded_files의 created_by는 NOT NULL이다.

### 현재 계층 간 차이

- 프로젝트 views는 엔티티·응답 DTO에서 Long, DB에서 bigint로 일치한다.
- 교수 연락처 API는 contactType·contactValue, 엔티티·DB는 type·value를 사용한다.
- Hashtag 엔티티의 name은 updatable=false다.
- 디자이너 views와 해시태그 usage_count는 DB·엔티티에 있지만 응답 DTO에는 없다.
- 공개 API 응답에는 deletedAt이 없으며, 모든 도메인의 조회는 DTO projection과 Service·Repository가 연결되어 있다.

## 5. Service 기능과 데이터 정책

- Repository 조회: QueryDSL JPAQueryFactory·생성된 Q 타입 사용. JPQL 문자열·메서드 이름 기반 조회 없음
- 읽기 전용 조회: Designer·Professor·연락처·아이콘·Committee·Guestbook·인증 정보는 DTO constructor projection으로 필요한 컬럼 선택
- Project 상세·Designer·Professor·Committee의 하위 목록은 LEFT JOIN과 QueryDSL GroupBy 중첩 constructor projection으로 함께 조회한다. 여러 하위 목록 JOIN으로 생기는 중복은 집합 집계로 제거하고 응답에는 정렬된 List를 반환한다.
- 단건 응답은 하위 목록까지 SELECT 1회로 조회한다. 하위 목록을 포함하는 Designer·Professor 페이지는 부모 ID 페이지·count·해당 부모와 하위 목록 JOIN 조회로 나누어 페이지 크기와 전체 건수를 유지한다.
- 프로젝트 파일·디자이너 연락처와 아이콘·교수 연락처·위원회 구성원의 별도 목록 API도 부모 기준 LEFT JOIN과 GroupBy DTO projection으로 SELECT 1회에 조회한다. 부모가 없거나 삭제되었으면 404, 부모는 있지만 활성 하위 데이터가 없으면 빈 배열을 반환한다.
- 계정 발급 가능 디자이너는 활성 DESIGNER 계정의 연결 여부를 NOT EXISTS로 검사하고 DTO projection으로 SELECT 1회에 조회한다. 만료되었지만 삭제되지 않은 계정도 연결된 계정으로 취급한다.
- 존재·중복 검사는 selectOne, 일반 페이지 조회는 content와 count 쿼리 분리
- 변경에 필요한 Entity 조회·비관락은 유지. 잠금 조회는 QueryDSL setLockMode(PESSIMISTIC_WRITE) 적용
- Project cascade의 잠금 조회는 QueryDSL로 수행하고 기존 bulk UPDATE SQL 유지
- Spring Data Repository는 저장·flush 메서드만 제공
- QueryDSL OpenFeign 7.7, Kotlin kapt로 Q 클래스 생성. 생성 결과는 build/ 내부에서 관리

- DesignerService: 디자이너 생성·수정·삭제, 연락처·아이콘 추가·수정·삭제
- ProfessorService: 교수·연락처 CRUD. 변경 시 부모 교수 findActiveForUpdate 잠금, 삭제는 같은 트랜잭션에서 연락처까지 soft delete
- 교수 순서: `V20261010_01__PROFESSOR_PRIORITY.sql`로 기존 행 초기화·NOT NULL·양수 CHECK·활성 unique index 적용
- 교수 프로필 이미지: `V20261010_02__PROFESSOR_PROFILE_IMAGE.sql`로 nullable URL 컬럼 추가, 기존 데이터 NULL 유지
- 교수 전공: `V20261026_01__PROFESSOR_TEXT_MAJORS.sql`로 주전공·부전공 varchar(64) 컬럼 추가 후 기존 Enum 값을 주전공에 변환하고 major_type·CHECK 제거. [데이터 변환·배포 절차](professor-text-majors.md) 참고
- 디자이너 연락처: `V20261011_01__DESIGNER_CONTACT_URL.sql`로 nullable URL 컬럼 추가, 기존 데이터 NULL 유지
- 교수 등록·순서 변경은 트랜잭션 advisory lock으로 직렬화. 순서 교환은 양수 임시 슬롯을 사용해 즉시 unique 검사 충돌 방지
- ProjectService: 작품 CRUD·파일 순서·태그 연결 관리. 읽기는 QueryDSL DTO projection, 저장 시 파일·태그 차이만 반영
- Project·파일·태그 unique 정책: `V20261009_03__PROJECT_ACTIVE_UNIQUE_INDEXES.sql`의 partial unique index 5개 적용
- Designer 이름·전공 중복 검사는 활성 행에만 적용. 삭제 후 동일 이름·전공으로 재생성 가능하며 삭제 행은 보관
- Designer unique 정책은 초기 스키마 이후 `V20261009_01__DESIGNER_ACTIVE_UNIQUE_INDEX.sql`에서 적용
- CommitteeService: 팀·팀원 CRUD. 팀원 변경은 부모 팀을 findActiveForUpdate로 잠근 뒤 처리
- 운영위원회 unique 정책: `V20261009_02__COMMITTEE_ACTIVE_UNIQUE_INDEXES.sql`의 partial unique index 3개 적용
- 삭제 후 동일 팀 이름·팀원 이름으로 재생성 가능. 기존 활성 팀장이 중복된 DB는 마이그레이션 적용 전 데이터 정리 필요
- 디자이너 삭제: 연락처·아이콘·프로젝트·파일·해시태그 연결을 같은 트랜잭션에서 soft delete
- 공유 해시태그 원본은 삭제하지 않으며, 이미 삭제된 행의 삭제 정보는 덮어쓰지 않음
- Designer 생성·수정·삭제 Service 메서드는 REST API로 노출하지 않음
- 방명록 작성: 필수 이름 최대 10자·필수 본문 최대 100자, IP 기록 없음
- 방명록 작성 기간: 도메인의 GuestbookWritingPeriod에서 2026-11-12 00:00 이상~2026-11-25 00:00 미만(Asia/Seoul) 관리
- 방명록 관리자 조회·삭제: Service의 ADMIN 권한 검사 적용. 삭제된 글도 관리자 목록에 표시
- 방명록 삭제: 부모·하위 데이터 없음, 행을 남기는 soft delete만 수행. 재삭제 시 최초 삭제 시각·사용자 유지
- 방명록 수정·복구·hard delete·삭제 REST API 없음. 실제 삭제 처리는 관리자 페이지 POST 폼만 제공
- BaseEntity.restore(): 삭제 필드 초기화. 복구 REST 엔드포인트 없음
- 디자이너 수정·삭제 및 하위 데이터 쓰기: 부모 행 잠금과 트랜잭션 적용
- 식별자·감사 정보: UUID v7, JPA 감사 필드, UTC 날짜 사용


## 6. 테스트

- Designer Controller 테스트: 조회 경로·조회 파라미터·응답·오류 처리 검증
- Designer Service 통합 테스트: CRUD·soft delete·DB 제약 검증
- 통합 테스트 환경: PostgreSQL 17 Testcontainers·실제 Flyway·Hibernate validate
- 백오피스 통합 테스트: 로그인·로그아웃·CSRF·ADMIN 권한·화면 렌더링·JWT/세션 분리 검증
- Designer 백오피스 통합 테스트: 기본 정보·연락처·이미지 CRUD, 전공 필터, 입력 검증·중복 오류·삭제 후 조회·권한 검증
- 이미지 저장 테스트: 파일 형식·크기 검증, UUID 파일명·공개 URL·업로드 접근 제어·공개 이미지 조회·보상 삭제 경로 검증
- 이미지 감사 테스트: PostgreSQL 감사 필드·실제 크기/형식·독립 커밋·커밋 단계 실패 시 DB 롤백/파일 삭제·HTTP 오류 정보 보호 검증
- 방명록 통합 테스트: 익명 작성·null 작성자 감사 정보·기간 경계·입력 제한·공개 목록·삭제 포함 관리자 화면·HTML 이스케이프·ADMIN/CSRF·soft delete 행 보존 검증
- 운영위원회 통합 테스트: 팀·팀원 CRUD·cascade soft delete·삭제 후 재생성·DB unique·팀장 교체·정렬·이름 제한·교차 팀 접근·ADMIN/CSRF·동시 팀장 생성 검증
- QueryDSL projection 통합 테스트: 읽기 응답·자식 조합·삭제 필터·페이지 count·인증 정보 검증 및 Entity 비로딩 확인
- 교수 통합 테스트: CRUD·campus 필터·페이지·정렬·DTO 비로딩·입력 검증·ADMIN/CSRF·교차 교수 연락처 접근·cascade 삭제·삭제/연락처 생성 동시성 검증
- 작품 통합 테스트: CRUD·YouTube iframe·디자이너 불변·파일 교체/순서·태그 공유·제목 재생성·페이지/필터·DTO 비로딩·ADMIN/CSRF·태그 생성 및 디자이너 삭제 동시성 검증
- YouTube URL 테스트: watch·shorts·live·embed·youtu.be 정규화, 비 YouTube 호스트·잘못된 ID·실행 스킴 거부
- 교수 priority 테스트: 자동 마지막 추가·↑↓ 이동·DB 양수/중복 제한·동시 등록·기존 DB의 정렬 유지 마이그레이션 검증
- 교수 프로필 이미지 테스트: 업로드 API·URL 저장·공개 응답·미리보기 HTML·교체·제거·부적절한 URL 거부 및 priority 유지 검증

### 계정·입력 규칙

- Designer 영문 이름: 필수·최대 64자. 기존 행은 Flyway의 NOT NULL DEFAULT ''로 초기화하며 Entity 기본값 없음
- 작품 썸네일: 저장할 IMAGE URL 중 선택, 선택하지 않으면 NULL. 선택한 이미지를 제거할 때 썸네일도 해제 필요
- 작품 이미지 최대 10개(썸네일 포함), YouTube 링크 최대 1개. 모든 업로드 이미지 개당 8MB 이하
- 계정 탭은 ADMIN 전용. 활성 DESIGNER 계정의 목록과 개별·일괄 만료 시각 수정 지원. KST 입력을 UTC Instant로 저장하며 감사 필드 갱신
- 계정 생성·비밀번호 재설정·soft delete는 ADMIN 전용. 로그인 ID는 직접 입력, 비밀번호는 UUIDv4 자동 생성·BCrypt 해시 저장
- 비밀번호는 생성·재설정 POST 응답에서만 표시하며 캐시 금지. GET·세션·flash에는 제공하지 않음. 복사 버튼은 성공 후 비활성화하고 화면을 떠날 때 값 제거
- users.designer_id는 nullable UUID·Designer FK. 조회 API는 인증 불필요
- 스키마: V20261011_02__PROJECT_DESIGNER_USER_FIELDS.sql

### 공용 이미지

- ADMIN 전용 `/admin/common-images`에서 제작과정·전경 이미지의 등록·수정·삭제·표시 순서 변경 지원
- 타입 선택 시 첫 페이지를 바로 조회하며, 별도 조회 버튼 없음
- 등록은 기존 이미지 업로드 API의 URL을 사용하고, 해당 타입의 활성 `MAX(priority) + 1`로 native INSERT. 활성 이미지가 없으면 1
- 공개 API: `/api/v1/common-images/making-process`, `/api/v1/common-images/exhibition-view`. `page`·`size`를 받으며 QueryDSL DTO Projection으로 priority 오름차순 조회
- 쓰기 작업은 READ COMMITTED 트랜잭션에서 타입별 advisory lock 획득 후 수행. `(100, 1)`은 제작과정, `(100, 2)`는 전경이며 namespace 100은 공용 이미지 기능에 예약
- 등록·수정·순서 교환·삭제 모두 같은 잠금 규칙 적용. 다른 타입 작업은 독립적으로 진행
- 타입 변경은 출발·도착 키를 오름차순으로 획득. 잠금 대기 중 원래 타입이 달라졌으면 409로 처리
- 순서 이동은 인접 이미지와 priority 교환. 중간 유니크 충돌을 피하도록 임시 음수 값을 사용하며 전체 작업은 한 트랜잭션
- 잠금은 커밋·롤백 시 자동 해제. 대기는 1초로 제한하고 시간 초과 시 충돌 화면 표시. 파일 업로드는 잠금 범위 밖에서 처리
- `(type, priority)` partial unique index는 유지. 별도 순번 테이블과 version 컬럼은 후속 `V20261116_01__COMMON_IMAGE_ADVISORY_LOCK.sql`에서 제거하며, 이미 적용된 이전 마이그레이션 파일은 보존

### DESIGNER 접근 권한

- 공동 로그인: /admin/login. DESIGNER는 활성 계정·활성 Designer 연결·미만료 상태여야 로그인 및 세션 접근 가능
- 메뉴·대시보드: 디자이너·작품만 표시. 계정·교수·방명록·운영위원회 URL 직접 접근은 403
- 디자이너 목록은 본인 수정 화면으로 이동. 본인 영문 이름·소개·전공 수정 및 연락처 CRUD 지원
- 한글 이름은 읽기 전용이며 변경 요청도 서버에서 거부. 프로필 아이콘 추가·교체·삭제 및 Designer 삭제는 ADMIN 전용
- 작품 목록은 본인 데이터만 조회. 본인 작품 등록·조회·수정·삭제 및 작품 이미지 업로드 가능. 다른 Designer ID·Project ID를 위조한 요청은 거부
- 공개 조회 API는 인증 없이 전체 활성 데이터를 조회하며 백오피스 접근 제한과 별개
- 활성 DESIGNER 계정은 디자이너당 최대 1개, 계정 없는 Designer 허용. 만료되어도 연결은 유지되며 ADMIN이 만료 시각 수정 가능
- 만료 일괄 수정은 만료된 계정을 포함한 활성 DESIGNER 전체에 적용. ADMIN·soft delete된 계정은 제외
- 계정 soft delete 후 로그인 ID 및 Designer 연결 재사용 가능. Designer 삭제 시 연결된 활성 계정도 함께 soft delete
- 활성 username·Designer 연결은 V20261011_03__DESIGNER_ACCOUNT_UNIQUENESS.sql의 partial unique index로 보장
- 통합 테스트: 공동 로그인·메뉴 제한·ID 위조·한글 이름/프로필 변경 차단·본인 연락처/작품 CRUD·계정 비밀번호 1회 제공·BCrypt 저장·삭제 후 재생성·DB unique·동시 계정 생성·계정 cascade 삭제 검증
