# 전시 REST API 명세서

> **최신화일**: 2026-11-16
> **Base URL**: `/api/v1`
> **기준**: 현재 Controller, DTO 및 Service 구현

## 1. 공통 규격

- 전시 데이터 조회는 GET 엔드포인트만 제공하며 JWT 없이 접근할 수 있다.
- 로그인은 `POST /api/v1/auth/login`에서 JWT accessToken을 발급한다.
- 방명록은 익명 작성 POST를 제공한다. 그 외 전시 데이터 생성·수정·삭제 REST 엔드포인트는 없다.
- 경로 ID는 UUID, 날짜 응답은 Instant다.
- `designers.name`, `projects.title`, `hashtags.name`, `committees.name`, `professors.name`, `committee_teams.name`은 Flyway로 컬럼에 `COLLATE "C"`를 지정한다. 일반 ASC·DESC 조회가 이 규칙을 사용하며 완성형 한글은 가나다순, 영문 대소문자·숫자는 바이트 순서로 구분한다. 교수·팀 목록의 기존 우선순위·날짜 정렬은 유지한다. 그 외 컬럼과 DB 기본 locale은 변경하지 않는다.

### Swagger / OpenAPI

- `/admin/login`에서 ADMIN 계정으로 로그인한 뒤 `/api/my-docs`로 접속한다. DESIGNER는 문서에 접근할 수 없다.
- OpenAPI JSON: `/api/api-spec`, YAML: `/api/api-spec.yaml`.
- UI와 명세·설정·정적 리소스 모두 백오피스 세션으로 보호하며 JWT 헤더만으로는 접근할 수 없다. 계정 만료와 로그아웃 시 접근 권한도 해제된다.
- 백오피스 세션은 Redis에 저장하며 쿠키 이름은 `JSESSIONID`, 미사용 만료 시간은 30분이다.
- 백오피스 조회는 인증된 principal의 디자이너 ID를 데이터 조회 조건에 포함하며, 인가를 위한 계정·소유자 선행 조회는 하지 않는다. 권한 범위 밖의 디자이너·작품 상세는 404로 처리한다.
- 백오피스 생성·수정·삭제는 조회한 엔티티의 소유권을 검증한 뒤 상태를 변경한다. 소유권 불일치는 403이며, 프로젝트 쓰기의 lock 순서는 Designer → Project다.
- 문서에는 `/api/v1/**`만 포함한다. 백오피스 HTML 화면과 Actuator는 제외한다.
- 문서 로그인 세션은 API 호출의 JWT 인증을 대체하지 않는다. Swagger의 Authorize에서 JWT를 선택적으로 지정할 수 있으며 공개 API는 토큰 없이 호출할 수 있다.
- Try it out은 실제 서버로 요청한다. 운영 서버에서 방명록 작성 시 운영 데이터가 생성된다.
- `API_DOCS_ENABLED=false`로 UI와 명세를 모두 비활성화할 수 있다. 기본값은 true다.

### 응답

성공 응답은 message와 data이며 success 필드는 없다. 모든 공개 조회 Controller는 실제 데이터를 반환한다.

페이지 응답 계약:

```json
{
  "message": "요청 성공",
  "data": {
    "content": [], "totalPages": 0, "size": 20,
    "totalElements": 0, "page": 0, "hasNext": false
  }
}
```

- Page 변환 시 전체 개수 제공
- 디자이너·프로젝트·교수·방명록·공용 이미지 목록: page=0, size=20 기본값
- Designer 공개 목록: page >= 0, size 1~100 검증, 기본 `name ASC → id ASC`. 백오피스는 기존 `createdAt ASC → id ASC` 정렬을 기본으로 유지하고 이름·조회수 정렬도 선택 가능
- 해시태그: keyword 및 page=0, size=20 지원
- includeDeleted·includeMembers 파라미터 없음

### 조회 오류

| 조건 | HTTP | errorCode |
|---|---|---|
| Designer의 잘못된 UUID·majorType·페이지 범위 | 400 | COMMON_0002 |
| Designer 또는 부모 Designer가 없거나 삭제됨 | 404 | COMMON_0004 |
| 그 외 처리되지 않은 예외 | 500 | COMMON_0001 |

```json
{ "errorCode": "COMMON_0004", "message": "요청한 리소스를 찾을 수 없습니다.", "errors": {} }
```

공개 조회는 삭제된 데이터를 제외한다. 작품 조회는 연결된 Designer도 활성 상태인 데이터만 반환한다.

## 2. 로그인

소스: [AdminLoginController.kt](../src/main/kotlin/com/dc2026/exhibition/auth/presentation/controller/AdminLoginController.kt), [AuthService.kt](../src/main/kotlin/com/dc2026/exhibition/auth/application/service/AuthService.kt)

`POST /api/v1/auth/login`

요청 `LoginRequest`: `username: String`, `password: String`. 두 필드에 `@NotBlank`가 선언되어 있다.

```json
{ "username": "admin", "password": "password" }
```

성공 200 OK:

```json
{
  "message": "관리자 인증에 성공했습니다.",
  "data": { "accessToken": "<JWT>" }
}
```

`users`에서 username이 일치하고 `deleted_at IS NULL`인 계정을 조회한다. 비밀번호는 BCrypt로 검증한다. ADMIN 역할과 expiredAt > 현재 시각을 확인한다. DESIGNER는 이 REST 로그인 대신 /admin/login에서 세션 인증한다. 회원가입, 토큰 갱신, 로그아웃 REST API는 없다.

## 3. 조회 API 경로

아래 경로는 `/api/v1` 뒤에 붙인다. 조회 성공 상태는 모두 200이며 응답 열은 ApiResponse.data 타입이다. 모든 조회는 실제 데이터를 반환하며, 빈 목록은 빈 배열 또는 content가 빈 배열인 페이지로 반환한다. 물음표 타입의 Query는 선택 항목이다.

### 디자이너

소스: [DesignerController.kt](../src/main/kotlin/com/dc2026/exhibition/designer/presentation/controller/DesignerController.kt)

| Method | 경로 | Query | 응답 data 타입 |
|---|---|---|---|
| GET | `/designers` | `page=0`, `size=20`, `majorType: DesignerMajorType?`, `keyword: String?`, `sort=name,asc` | `PageResponse<DesignerSummaryResponse>` |
| GET | `/designers/{designerId}` | 없음 | `DesignerDetailResponse` |
| GET | `/designers/{designerId}/contacts` | 없음 | `List<DesignerContactResponse>` |
| GET | `/designers/{designerId}/icons` | 없음 | `List<DesignerIconResponse>` |

- `keyword`: 한글명(name) 또는 영문명(englishName) 부분 검색. 앞뒤 공백 제거, 영문 대소문자 무시, 빈 값은 검색하지 않음. `%`, `_`도 와일드카드가 아닌 문자로 검색
- `sort`: `name,asc`(기본값) 또는 `name,desc`만 허용. 동일 이름은 두 방향 모두 `id ASC`로 추가 정렬. 잘못된 정렬은 400 COMMON_0002
- 검색·전공 필터·정렬·페이지네이션을 동시에 적용하며 `totalElements`, `totalPages`, `hasNext`는 검색·전공 필터 결과 기준. 삭제된 디자이너·아이콘은 제외
- 무한 스크롤: `page=0`부터 동일한 keyword·majorType·sort·size로 page를 증가시키고 `hasNext=false`이면 중단. 조건이 바뀌면 page=0으로 초기화
- 예: `GET /api/v1/designers?keyword=홍&majorType=VISUAL&sort=name,desc&page=0&size=20`
- 연락처 유형은 EMAIL·PHONE·INSTAGRAM·ETC. 선택 URL은 `url` 필드로 반환하며 미등록 시 null
- 공개 단건 조회 성공 시 `designers.views`를 SQL로 원자적 +1 처리. 목록·연락처·아이콘·백오피스 조회는 증가하지 않으며 기존 응답 필드는 유지

### 프로젝트

소스: [ProjectController.kt](../src/main/kotlin/com/dc2026/exhibition/project/presentation/controller/ProjectController.kt)

| Method | 경로 | Query | 응답 data 타입 |
|---|---|---|---|
| GET | `/projects` | `page=0`, `size=20`, `designerId: UUID?`, `type: ProjectType?`, `keyword: String?`, `hashtagId: UUID?`, `sort=title,asc` (`title,asc` or `title,desc`) | `PageResponse<ProjectSummaryResponse>` |
| GET | `/projects/{projectId}` | 없음 | `ProjectDetailResponse` |
| GET | `/projects/{projectId}/files` | 없음 | `List<ProjectFileResponse>` |

- 인증 없이 조회, 활성 작품 및 활성 디자이너만 응답
- page >= 0, size 1~100. designerId·type 필터 지원
- `keyword`: 제목·디자이너 한글명·영문명·연결된 활성 해시태그 이름 중 하나라도 부분 일치하면 검색. 삭제된 태그·연결은 제외하며 여러 항목이 일치해도 프로젝트는 한 번만 반환. 영문 대소문자 무시, 앞뒤 공백 제거, 빈 값은 검색하지 않음. 최대 255자이며 `%`, `_`는 일반 문자로 검색
- `hashtagId`: 해당 활성 해시태그와 활성 연결이 있는 작품만 조회. 없거나 삭제된 태그 ID는 빈 페이지 반환
- keyword·designerId·type·hashtagId·정렬·페이지네이션을 동시에 적용하며, 모든 필터는 AND 조건. totalElements·totalPages·hasNext는 필터 적용 결과 기준
- sort는 `title,asc`(기본값) 또는 `title,desc`만 허용하며, 동일 제목은 두 방향 모두 `id ASC`로 추가 정렬. 잘못된 정렬은 400 COMMON_0002
- 목록·상세에 작품명 title 포함. 상세에는 디자이너·활성 파일·활성 해시태그 연결 포함
- 파일 순서: priority ASC → id ASC. 파일 우선순위는 0 이상이며 작품 안에서 중복 불가
- VIDEO의 url은 정규화된 YouTube watch URL, embedUrl은 `https://www.youtube.com/embed/<VIDEO_ID>`
- IMAGE의 embedUrl은 null, url은 저장된 이미지 접근 주소
- YouTube watch·youtu.be·shorts·live·embed 링크 지원. YouTube 이외 호스트 및 잘못된 영상 ID 거부
- 작품 이미지는 최대 10개, YouTube 영상 링크는 최대 1개. 모든 이미지 업로드는 개당 8MB 이하
- thumbnailUrl은 작품 파일 중 선택하는 목록 썸네일, boothImageUrl은 부스용 독립 이미지 URL이며 둘 다 nullable
- boothImageUrl은 작품 이미지 파일 10개 제한과 별개이며 `/api/images/` 경로 또는 http(s) URL을 허용
- url은 작품 바로가기 주소이며 nullable, 최대 255자다. http(s) URL만 허용하며 앞뒤 공백을 제거하고 빈 값은 null로 저장한다. 생성·수정 및 백오피스 폼에서 설정하고 `ProjectDetailResponse`에만 포함한다. `ProjectSummaryResponse`와 디자이너 상세의 작품 요약에는 포함하지 않는다.
- 영상 파일 업로드·다운로드·YouTube API 키 사용 없음. 웹에서 iframe의 src에 embedUrl 사용
- 없는 작품·삭제된 작품·삭제된 디자이너의 작품: 404 COMMON_0004. 잘못된 UUID·type·페이지: 400 COMMON_0002
- 공개 단건 조회 성공 시 `projects.views`를 SQL로 원자적 +1 처리하고 증가한 값을 응답. 목록·파일·디자이너 상세 내 작품 목록·백오피스 조회는 증가하지 않음. 작품 상세 내 디자이너의 조회수도 증가하지 않음
- 공개 CRUD REST API 없음. Thymeleaf 백오피스에서 ADMIN은 전체 작품을, DESIGNER는 본인 작품·파일·태그 연결을 관리
- 디자이너는 등록 시 지정하며 생성 이후 변경 기능 없음

### 해시태그

소스: [HashtagController.kt](../src/main/kotlin/com/dc2026/exhibition/project/presentation/controller/HashtagController.kt)

| Method | 경로 | Query | 응답 data 타입 |
|---|---|---|---|
| GET | `/hashtags` | `keyword: String?`, `page=0`, `size=20` | `PageResponse<HashtagResponse>` |

- 활성 태그만 반환, keyword는 이름 부분 일치(대소문자 무시). usage_count DESC → name ASC(가나다순) → id ASC 정렬
- page >= 0, size 1~100. keyword 최대 255자
- 작품 저장 시 기존 이름은 공유하고 새 이름은 생성. 태그의 선행 #·양끝 공백 제거 및 중복 이름 통합
- `hashtags.usage_count`는 해당 활성 태그를 사용하는 고유 디자이너 수다. 같은 디자이너의 여러 작품에서 사용해도 1로 집계하며, 첫 활성 연결에 +1·마지막 연결 제거에 -1을 같은 트랜잭션에서 원자적으로 반영한다. 삭제된 작품·디자이너·연결은 제외한다. 기존 값은 Flyway `V20261102_01`로 보정하며 공개 응답 DTO 필드는 유지한다.
- 작품 삭제·태그 수정 시 기존 태그 연결만 소프트 삭제하며 태그 원본은 즉시 삭제하지 않음
- `HASHTAG_CLEANUP_CRON`으로 설정한 일정에 미사용 태그 원본을 소프트 삭제. 기본 `-`(비활성화), 시간대는 Asia/Seoul. 미사용 여부는 활성 프로젝트·디자이너에 대한 활성 연결 존재 여부로 판단
- 정리 전까지 미사용 태그도 목록에 포함. 정리 후 같은 이름을 다시 사용하면 새 태그 ID 생성

### 교수

소스: [ProfessorController.kt](../src/main/kotlin/com/dc2026/exhibition/professor/presentation/controller/ProfessorController.kt)

| Method | 경로 | Query | 응답 data 타입 |
|---|---|---|---|
| GET | `/professors` | `page=0`, `size=20`, `campus: String?` | `PageResponse<ProfessorResponse>` |
| GET | `/professors/{professorId}` | 없음 | `ProfessorResponse` |
| GET | `/professors/{professorId}/contacts` | 없음 | `List<ProfessorContactResponse>` |

- 로그인 불필요, 삭제된 교수·연락처 제외
- page >= 0, size 1~100. campus는 정확한 문자열 일치 필터, 공백이면 전체 조회
- 교수 정렬: priority ASC → createdAt DESC → id DESC. priority는 양수이며 활성 교수 간 중복 불가
- 신규 교수 priority는 활성 목록의 마지막 값 + 1로 자동 지정하며 관리자 목록의 ↑·↓ 버튼으로 변경
- 연락처 정렬: createdAt DESC → id DESC
- 목록·단건에 활성 연락처 포함. 연락처 없는 교수는 빈 배열 반환
- 목록·단건의 전공은 `primaryMajor: String?`, `secondaryMajor: String?`로 반환한다. 기존 `majorType` 필드는 제거되었다.
- 주전공은 등록·수정 시 필수, 부전공은 선택이며 각각 최대 64자다. 부전공의 빈 문자열·공백은 null로 저장한다. 기존 전공 미지정 데이터의 주전공은 null을 유지한다.
- 잘못된 UUID·페이지·캠퍼스 길이: 400 COMMON_0002. 없는 교수·삭제된 교수: 404 COMMON_0004
- 공개 CRUD REST API 없음. ADMIN Thymeleaf에서 기본 정보와 연락처 관리
- 이름·캠퍼스·연구실 주소·연락처 값은 필수·최대 255자
- 연락처 필드명은 contactType·contactValue, 유형은 PHONE·EMAIL·INSTAGRAM
- profileImageUrl은 교수 프로필 이미지 접근 URL이며 이미지가 없으면 null. 등록·수정 화면에서 기존 이미지 업로드 API를 재사용

### 방명록

소스: [GuestbookController.kt](../src/main/kotlin/com/dc2026/exhibition/guestbook/presentation/controller/GuestbookController.kt)

| Method | 경로 | Query | 응답 data 타입 |
|---|---|---|---|
| GET | `/guestbooks` | `page=0`, `size=20`, `sort=createdAt,desc` | `PageResponse<GuestbookResponse>` |

- 공개 조회: 로그인 불필요, 삭제된 글 제외
- page >= 0, size 1~100. sort는 `createdAt,desc` 또는 `createdAt,asc`, 동일 시각은 id로 정렬

`POST /guestbooks`: 로그인 없이 작성. 성공 HTTP 201, data는 `GuestbookResponse`

```json
{ "authorName": "방문자", "content": "졸업 전시를 축하합니다!" }
```

- authorName: 필수·공백 불가·최대 10자
- content: 필수·공백 불가·최대 100자
- 작성 기간: 2026-11-12 00:00 이상, 2026-11-25 00:00 미만, `Asia/Seoul` 기준
- 기간은 도메인 모델 `GuestbookWritingPeriod`에서 관리하며 서버 시각으로 검증
- 기간 외 작성: HTTP 403, `GUESTBOOK_0001`
- 필드 검증 실패: HTTP 400, `COMMON_0002`, errors에 필드별 오류
- 잘못된 JSON·페이지·정렬: HTTP 400, `COMMON_0002`
- IP 수집·기록 없음. 익명 작성의 created_by는 null
- 수정·삭제·복구 REST API 없음. 삭제는 ADMIN 세션의 Thymeleaf 페이지에서만 처리

### 운영위원회

소스: [CommitteeController.kt](../src/main/kotlin/com/dc2026/exhibition/committee/presentation/controller/CommitteeController.kt)

| Method | 경로 | Query | 응답 data 타입 |
|---|---|---|---|
| GET | `/committee-teams` | 없음 | `List<CommitteeTeamResponse>` |
| GET | `/committee-teams/{teamId}/members` | 없음 | `List<CommitteeMemberResponse>` |

- 인증 없이 조회 가능. 활성 팀·활성 팀원만 응답
- 팀 목록: createdAt DESC, 같은 시각은 id DESC
- 팀 목록의 members는 활성 팀원을 포함하며, 팀원이 없으면 빈 배열
- 팀원 순서: LEADER 우선 → name ASC → id ASC
- 없는 팀·삭제된 팀의 팀원 조회: 404 COMMON_0004. 잘못된 UUID: 400 COMMON_0002
- 공개 생성·수정·삭제 REST API 없음. ADMIN 세션의 Thymeleaf 페이지에서 관리
- 팀·팀원 이름은 필수 최대 32자, 역할은 LEADER·MEMBER만 허용
- 활성 팀장 최대 한 명, 팀장 없는 팀 허용
- 이름 중복·팀장 중복은 활성 행에만 적용. 삭제 후 같은 이름으로 재생성 가능

### 공용 이미지

소스: [CommonImageController.kt](../src/main/kotlin/com/dc2026/exhibition/commonimage/presentation/controller/CommonImageController.kt), [CommonImageDto.kt](../src/main/kotlin/com/dc2026/exhibition/commonimage/presentation/dto/CommonImageDto.kt)

| Method | 경로 | Query | 응답 data 타입 |
|---|---|---|---|
| GET | `/common-images/making-process` | `page=0`, `size=20` | `PageResponse<CommonImageResponse>` |
| GET | `/common-images/exhibition-view` | `page=0`, `size=20` | `PageResponse<CommonImageResponse>` |

- 인증 없이 조회 가능하며 삭제된 이미지는 제외한다.
- 제작과정 경로는 `MAKING_PROCESS`, 전경 경로는 `EXHIBITION_VIEW`만 조회한다. 별도 `type`·`types` 파라미터는 받지 않는다.
- page는 0부터 시작하며 `page >= 0`, `size`는 1~100이다. 범위 오류는 HTTP 400, `COMMON_0002`다.
- 정렬은 타입 내 `priority ASC`로 고정한다. 정렬 파라미터는 제공하지 않는다.
- 각 엔드포인트는 자기 타입의 전체 개수·페이지 정보를 반환한다. 결과가 없으면 HTTP 200과 빈 content 페이지를 반환한다.
- 조회는 QueryDSL DTO Projection을 사용한다. 공개 등록·수정·삭제 REST API는 없으며 ADMIN 백오피스에서 관리한다.

요청 예: `GET /api/v1/common-images/making-process?page=0&size=20`

```json
{
  "message": "요청 성공",
  "data": {
    "content": [{
      "id": "019a8000-0000-7000-8000-000000000001",
      "name": "작품 제작과정",
      "url": "/api/images/example.jpg",
      "type": "MAKING_PROCESS",
      "priority": 1,
      "createdAt": "2026-11-16T00:00:00Z"
    }],
    "totalPages": 1,
    "size": 20,
    "totalElements": 1,
    "page": 0,
    "hasNext": false
  }
}
```

## 4. Enum 값

| 타입 | 허용 값 |
|---|---|
| `DesignerMajorType` | `VISUAL`, `INDUSTRIAL` |
| `DesignerContactType` | `EMAIL`, `PHONE`, `INSTAGRAM`, `ETC` |
| `DesignerIconType` | `BLACK`, `HOVERED` |
| `ProjectType` | `VISUAL`, `INDUSTRIAL`, `DS` |
| `ProjectFileType` | `IMAGE`, `VIDEO` |
| `ProfessorContactType` | `PHONE`, `EMAIL`, `INSTAGRAM` |
| `CommonImageType` | `MAKING_PROCESS`(제작과정), `EXHIBITION_VIEW`(전경) |
| `CommitteeMemberType` | `LEADER`, `MEMBER` |
| `UserRole` | `ADMIN`, `DESIGNER` |

교수 전공은 자유 입력 문자열이며 디자이너 전공과 작품 유형은 위 Enum을 사용한다. 기존 데이터 변환과 배포 절차는 [교수 주전공·부전공 변경](professor-text-majors.md)을 참고한다.

## 5. 응답 DTO 필드

소스는 각 도메인의 presentation/dto 파일이다. 공개 응답 DTO 필드는 아래 표에서 `?`로 표시된 필드만 nullable이며, 나머지는 non-null이다. 모든 조회 응답은 실제 값을 반환한다.

| DTO | 필드 |
|---|---|
| `DesignerSummaryResponse` | `id: UUID`, `name: String`, `englishName: String`, `majorType: DesignerMajorType`, `icons: List<DesignerIconResponse> = emptyList()` |
| `DesignerResponse` | `id: UUID`, `name: String`, `description: String`, `majorType: DesignerMajorType`, `contacts: List<DesignerContactResponse> = emptyList()`, `icons: List<DesignerIconResponse> = emptyList()`, `createdAt: Instant`, `updatedAt: Instant`, `englishName: String` |
| `DesignerDetailResponse` | `id: UUID`, `name: String`, `description: String`, `majorType: DesignerMajorType`, `contacts: List<DesignerContactResponse>`, `icons: List<DesignerIconResponse>`, `createdAt: Instant`, `updatedAt: Instant`, `englishName: String`, `projects: List<ProjectSummaryResponse>` |
| `DesignerContactResponse` | `id: UUID`, `designerId: UUID`, `type: DesignerContactType`, `content: String`, `createdAt: Instant`, `url: String?` |
| `DesignerIconResponse` | `id: UUID`, `designerId: UUID`, `url: String`, `type: DesignerIconType`, `createdAt: Instant` |
| `ProjectSummaryResponse` | `id: UUID`, `title: String`, `designerId: UUID`, `designerName: String`, `designerEnglishName: String`, `type: ProjectType`, `thumbnailUrl: String?`, `boothImageUrl: String?`, `createdAt: Instant` |
| `ProjectDetailResponse` | `id: UUID`, `title: String`, `designer: DesignerResponse`, `type: ProjectType`, `content: String`, `views: Long`, `hashtags: List<ProjectHashtagResponse> = emptyList()`, `files: List<ProjectFileResponse> = emptyList()`, `createdAt: Instant`, `thumbnailUrl: String?`, `boothImageUrl: String?`, `url: String?` |
| `ProjectFileResponse` | `id: UUID`, `fileType: ProjectFileType`, `priority: Int`, `url: String`, `embedUrl: String?`, `createdAt: Instant` |
| `ProjectHashtagResponse` | `id: UUID`, `hashtagId: UUID`, `hashtagName: String`, `createdAt: Instant` |
| `HashtagResponse` | `id: UUID`, `name: String`, `createdAt: Instant` |
| `ProfessorResponse` | `id: UUID`, `name: String`, `campus: String`, `labAddress: String`, `contacts: List<ProfessorContactResponse> = emptyList()`, `createdAt: Instant`, `priority: Long`, `profileImageUrl: String?`, `primaryMajor: String?`, `secondaryMajor: String?` |
| `ProfessorContactResponse` | `id: UUID`, `professorId: UUID`, `contactType: ProfessorContactType`, `contactValue: String`, `createdAt: Instant` |
| `CommonImageResponse` | `id: UUID`, `name: String`, `url: String`, `type: CommonImageType`, `priority: Int`, `createdAt: Instant` |
| `GuestbookResponse` | `id: UUID`, `authorName: String`, `content: String`, `createdAt: Instant` |
| `CommitteeTeamResponse` | `id: UUID`, `name: String`, `members: List<CommitteeMemberResponse> = emptyList()`, `createdAt: Instant` |
| `CommitteeMemberResponse` | `id: UUID`, `committeeTeamId: UUID`, `name: String`, `type: CommitteeMemberType`, `createdAt: Instant` |

프로젝트 목록은 `ProjectSummaryResponse`를 반환하며 디자이너 ID 필드명은 `designerId`다. 디자이너 상세의 `projects`도 같은 요약 DTO를 사용한다. 프로젝트 상세의 `designer`는 `DesignerResponse` 객체다. 위 응답 DTO에 deletedAt은 없으며 파일 응답에 projectId는 없다.
