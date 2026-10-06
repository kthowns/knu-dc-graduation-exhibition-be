# 관리자 백오피스 API 명세서

> **최신화일**: 2026-10-06
> **관리 API Base URL**: `/api/v1/admin`
> **기준**: 현재 작업 트리의 Controller, DTO, 인증 및 예외 처리 코드

## 1. 구현 상태와 공통 규격

로그인은 계정 조회, BCrypt 비밀번호 확인, JWT 발급을 수행한다. Designer API는 Service·Repository에 연결되어 실제 조회·생성·수정·soft delete를 수행하고 선언된 DTO 데이터를 반환한다. 그 외 관리 Controller는 요청·응답 계약만 정의한 골격이며 조회·수정 시 200, 생성 시 201과 함께 다음 본문을 반환한다.

```json
{ "message": "요청 성공", "data": null }
```

삭제는 204 No Content이며 본문이 없다. Designer 삭제는 실제 soft delete를 수행한다. 그 외 관리 API의 삭제는 아직 영속성 처리에 연결되지 않았다. 성공 응답에 `success` 필드는 없고 `message`는 non-null 문자열이다.

### 인증과 요청

- 로그인: `POST /api/v1/auth/login`, 인증 없이 호출한다.
- 관리 API: `Authorization: Bearer {accessToken}` 및 `ADMIN` 역할이 필요하다.
- JWT subject는 사용자 UUID, `role` claim은 역할이다. 만료 시간은 `jwt.access-token-expiration` 설정을 밀리초로 사용한다.
- 기존 Admin Key 인증과 `admin_keys` 테이블은 현재 코드에 없다.
- JSON 요청의 Content-Type은 `application/json`이다. 경로 ID는 모두 UUID다. PUT 요청은 DTO의 필수 필드를 모두 전달한다.

JWT가 없거나 유효하지 않으면 인증 객체를 설정하지 않고 Security 필터 체인으로 진행한다. Security 단계의 거부 응답을 아래 오류 JSON 또는 특정 401 응답으로 보장하는 별도 핸들러는 없다.

### 페이지 응답

디자이너·프로젝트·교수·방명록 목록의 기본값은 `page=0`, `size=20`이다. Designer는 Service에서 page >= 0, size 1~100을 검증하며 잘못된 값은 400이다. 다른 목록에는 범위 검증이 없다. Designer 목록은 createdAt, id 오름차순으로 정렬한다. `includeDeleted`, `includeMembers`는 요청 파라미터에 없다. 해시태그 목록은 페이지 응답 타입이지만 `page`, `size` 파라미터가 없다.

`PageResponse<T>` 구조 예시(Designer 목록은 실제 페이지 데이터를 반환하며 다른 목록은 아직 data가 null이다):

```json
{
  "message": "요청 성공",
  "data": {
    "content": [], "totalPages": 0, "size": 20,
    "totalElements": 0, "page": 0, "hasNext": false
  }
}
```

`Page` 변환 시 전체 개수를 제공하고 `Slice` 변환 시 `totalPages`, `totalElements`는 null이다. 응답 날짜는 `Instant` 타입이며 ISO 8601 UTC 형식이다.

### 오류 처리

`GlobalExceptionHandler`의 오류 본문:

```json
{
  "errorCode": "COMMON_0002",
  "message": "잘못된 요청입니다.",
  "errors": { "name": "이름을 입력해주세요." }
}
```

| 조건 | HTTP | errorCode | 설명 |
|---|---|---|---|
| 로그인 계정 없음 또는 비밀번호 불일치 | 401 | `AUTH_0001` | 인증에 실패했습니다. |
| `MethodArgumentNotValidException` | 400 | `COMMON_0002` | 필드별 메시지를 errors에 담는다. |
| `BusinessException` | 해당 ErrorCode의 상태 | 해당 ErrorCode | errors 기본값은 빈 객체다. |
| 그 외 Exception | 500 | `COMMON_0001` | 서버 내부 오류가 발생했습니다. |

`COMMON_0003`은 정의되어 있지만 검증 핸들러는 `COMMON_0002`를 사용한다. Designer 요청의 잘못된 JSON·Enum·UUID·누락 파라미터는 전용 핸들러에서 400 COMMON_0002로 처리한다. Designer에서 없거나 삭제된 데이터, 다른 디자이너 소유의 하위 데이터는 404 COMMON_0004다. 같은 이름·전공 조합은 409 DESIGNER_0001이며 기존 DB 고유 제약에 따라 삭제된 행도 중복 검사에 포함한다. 다른 관리 API의 리소스 없음·중복 충돌 처리는 아직 연결되지 않았다.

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

`users`에서 username이 일치하고 `deleted_at IS NULL`인 계정을 조회한다. 비밀번호는 BCrypt로 검증한다. 현재 `expiredAt` 확인, 회원가입, 토큰 갱신, 로그아웃 API는 없다.

## 3. 관리 API 경로

아래 경로는 `/api/v1/admin` 뒤에 붙인다. 응답 열은 `ApiResponse.data` 타입이다. Designer는 실제 데이터를 반환하고 다른 관리 API는 현재 값이 null이다. POST는 201, DELETE는 204(본문 없음), 나머지는 200이다. 물음표 타입의 Query는 선택 항목이다.

### 디자이너

소스: [AdminDesignerController.kt](../src/main/kotlin/com/dc2026/exhibition/designer/presentation/controller/AdminDesignerController.kt)

| Method | 경로 | 요청 DTO / Query | 응답 data 타입 |
|---|---|---|---|
| GET | `/designers` | `page=0`, `size=20`, `majorType: DesignerMajorType?` | `PageResponse<DesignerResponse>` |
| GET | `/designers/{designerId}` | 없음 | `DesignerResponse` |
| POST | `/designers` | `CreateDesignerRequest` | `DesignerResponse` |
| PUT | `/designers/{designerId}` | `UpdateDesignerRequest` | `DesignerResponse` |
| DELETE | `/designers/{designerId}` | 없음 | 본문 없음 |
| GET | `/designers/{designerId}/contacts` | 없음 | `List<DesignerContactResponse>` |
| POST | `/designers/{designerId}/contacts` | `CreateDesignerContactRequest` | `DesignerContactResponse` |
| PUT | `/designers/{designerId}/contacts/{contactId}` | `UpdateDesignerContactRequest` | `DesignerContactResponse` |
| DELETE | `/designers/{designerId}/contacts/{contactId}` | 없음 | 본문 없음 |
| GET | `/designers/{designerId}/icons` | 없음 | `List<DesignerIconResponse>` |
| POST | `/designers/{designerId}/icons` | `CreateDesignerIconRequest` | `DesignerIconResponse` |
| PUT | `/designers/{designerId}/icons/{iconId}` | `UpdateDesignerIconRequest` | `DesignerIconResponse` |
| DELETE | `/designers/{designerId}/icons/{iconId}` | 없음 | 본문 없음 |

### 프로젝트

소스: [AdminProjectController.kt](../src/main/kotlin/com/dc2026/exhibition/project/presentation/controller/AdminProjectController.kt)

| Method | 경로 | 요청 DTO / Query | 응답 data 타입 |
|---|---|---|---|
| GET | `/projects` | `page=0`, `size=20`, `designerId: UUID?`, `type: ProjectType?` | `PageResponse<ProjectResponse>` |
| GET | `/projects/{projectId}` | 없음 | `ProjectDetailResponse` |
| POST | `/projects` | `CreateProjectRequest` | `ProjectResponse` |
| PUT | `/projects/{projectId}` | `UpdateProjectRequest` | `ProjectResponse` |
| DELETE | `/projects/{projectId}` | 없음 | 본문 없음 |
| GET | `/projects/{projectId}/files` | 없음 | `List<ProjectFileResponse>` |

### 해시태그

소스: [AdminHashtagController.kt](../src/main/kotlin/com/dc2026/exhibition/project/presentation/controller/AdminHashtagController.kt)

| Method | 경로 | 요청 DTO / Query | 응답 data 타입 |
|---|---|---|---|
| GET | `/hashtags` | `keyword: String?` | `PageResponse<HashtagResponse>` |
| POST | `/hashtags` | `CreateHashtagRequest` | `HashtagResponse` |
| PUT | `/hashtags/{hashtagId}` | `UpdateHashtagRequest` | `HashtagResponse` |
| DELETE | `/hashtags/{hashtagId}` | 없음 | 본문 없음 |

### 교수

소스: [AdminProfessorController.kt](../src/main/kotlin/com/dc2026/exhibition/professor/presentation/controller/AdminProfessorController.kt)

| Method | 경로 | 요청 DTO / Query | 응답 data 타입 |
|---|---|---|---|
| GET | `/professors` | `page=0`, `size=20`, `campus: String?` | `PageResponse<ProfessorResponse>` |
| POST | `/professors` | `CreateProfessorRequest` | `ProfessorResponse` |
| PUT | `/professors/{professorId}` | `UpdateProfessorRequest` | `ProfessorResponse` |
| DELETE | `/professors/{professorId}` | 없음 | 본문 없음 |
| POST | `/professors/{professorId}/contacts` | `CreateProfessorContactRequest` | `ProfessorContactResponse` |
| PUT | `/professors/{professorId}/contacts/{contactId}` | `UpdateProfessorContactRequest` | `ProfessorContactResponse` |
| DELETE | `/professors/{professorId}/contacts/{contactId}` | 없음 | 본문 없음 |

### 방명록

소스: [AdminGuestbookController.kt](../src/main/kotlin/com/dc2026/exhibition/guestbook/presentation/controller/AdminGuestbookController.kt)

| Method | 경로 | 요청 DTO / Query | 응답 data 타입 |
|---|---|---|---|
| GET | `/guestbooks` | `page=0`, `size=20`, `sort=createdAt,desc` | `PageResponse<GuestbookResponse>` |
| POST | `/guestbooks` | `CreateGuestbookRequest` | `GuestbookResponse` |
| PUT | `/guestbooks/{guestbookId}` | `UpdateGuestbookRequest` | `GuestbookResponse` |
| DELETE | `/guestbooks/{guestbookId}` | 없음 | 본문 없음 |

### 운영위원회

소스: [AdminCommitteeController.kt](../src/main/kotlin/com/dc2026/exhibition/committee/presentation/controller/AdminCommitteeController.kt)

| Method | 경로 | 요청 DTO / Query | 응답 data 타입 |
|---|---|---|---|
| GET | `/committee-teams` | 없음 | `List<CommitteeTeamResponse>` |
| POST | `/committee-teams` | `CreateCommitteeTeamRequest` | `CommitteeTeamResponse` |
| PUT | `/committee-teams/{teamId}` | `UpdateCommitteeTeamRequest` | `CommitteeTeamResponse` |
| DELETE | `/committee-teams/{teamId}` | 없음 | 본문 없음 |
| GET | `/committee-teams/{teamId}/members` | 없음 | `List<CommitteeMemberResponse>` |
| POST | `/committee-teams/{teamId}/members` | `CreateCommitteeMemberRequest` | `CommitteeMemberResponse` |
| PUT | `/committee-teams/{teamId}/members/{memberId}` | `UpdateCommitteeMemberRequest` | `CommitteeMemberResponse` |
| DELETE | `/committee-teams/{teamId}/members/{memberId}` | 없음 | 본문 없음 |

## 4. Enum 값

| 타입 | 허용 값 |
|---|---|
| `DesignerMajorType` | `VISUAL`, `INDUSTRIAL` |
| `DesignerContactType` | `EMAIL`, `PHONE`, `INSTAGRAM` |
| `DesignerIconType` | `BLACK`, `HOVERED` |
| `ProjectType` | `VISUAL`, `INDUSTRIAL`, `DS` |
| `ProjectFileType` | `IMAGE`, `VIDEO` |
| `ProfessorContactType` | `PHONE`, `EMAIL`, `INSTAGRAM` |
| `CommitteeMemberType` | `LEADER`, `MEMBER` |
| `UserRole` | `ADMIN` |

## 5. 요청 DTO

소스: [DesignerDto.kt](../src/main/kotlin/com/dc2026/exhibition/designer/presentation/dto/DesignerDto.kt), [ProjectDto.kt](../src/main/kotlin/com/dc2026/exhibition/project/presentation/dto/ProjectDto.kt), [ProfessorDto.kt](../src/main/kotlin/com/dc2026/exhibition/professor/presentation/dto/ProfessorDto.kt), [GuestbookDto.kt](../src/main/kotlin/com/dc2026/exhibition/guestbook/presentation/dto/GuestbookDto.kt), [CommitteeDto.kt](../src/main/kotlin/com/dc2026/exhibition/committee/presentation/dto/CommitteeDto.kt)

Create/Update 쌍의 필드는 동일하며 프로젝트만 생성 시 designerId가 추가된다. 기본값이 명시된 필드 외에는 기본값 없는 non-null 필드다. 문자열 필드는 `@NotBlank`, Enum·UUID 필드는 `@NotNull`이 선언되어 있다. Designer DTO는 @field:NotBlank 및 @field:NotNull로 필드 검증을 적용한다. 다른 DTO의 검증 적용은 어노테이션 대상 및 중첩 검증 설정에 의존한다.

| DTO | 필드 |
|---|---|
| `CreateDesignerRequest` / `UpdateDesignerRequest` | `name: String`, `description: String`, `majorType: DesignerMajorType` |
| `CreateDesignerContactRequest` / `UpdateDesignerContactRequest` | `type: DesignerContactType`, `content: String` |
| `CreateDesignerIconRequest` / `UpdateDesignerIconRequest` | `url: String`, `type: DesignerIconType` |
| `CreateProjectRequest` | `designerId: UUID`, `type: ProjectType`, `files: List<CreateProjectFileRequest>`, `content: String`, `hashtags: List<String> = emptyList()` |
| `UpdateProjectRequest` | `type: ProjectType`, `files: List<CreateProjectFileRequest>`, `content: String`, `hashtags: List<String> = emptyList()` |
| `CreateProjectFileRequest` / `UpdateProjectFileRequest` | `fileType: ProjectFileType`, `priority: Int`, `url: String` |
| `UpdateProjectFilesPriorityRequest` | `fileIds: List<UUID>` (`@NotEmpty`) |
| `CreateHashtagRequest` / `UpdateHashtagRequest` | `name: String` |
| `CreateProfessorRequest` / `UpdateProfessorRequest` | `name: String`, `campus: String`, `labAddress: String` |
| `CreateProfessorContactRequest` / `UpdateProfessorContactRequest` | `contactType: ProfessorContactType`, `contactValue: String` |
| `CreateGuestbookRequest` / `UpdateGuestbookRequest` | `authorName: String`, `content: String` |
| `CreateCommitteeTeamRequest` / `UpdateCommitteeTeamRequest` | `name: String` |
| `CreateCommitteeMemberRequest` / `UpdateCommitteeMemberRequest` | `name: String`, `type: CommitteeMemberType` |

프로젝트 files·hashtags 및 파일 priority에는 `@NotNull`이 선언되어 있다. files에는 `@NotEmpty`가 없어 빈 배열 금지 선언은 없다. priority 메시지는 “0 이상”이나 범위 검증은 없다. files에 중첩 `@Valid`가 없고 URL 형식 검증도 없다. `UpdateProjectFileRequest`, `UpdateProjectFilesPriorityRequest`는 Controller에서 사용하지 않는다.

프로젝트 생성 예시:

```json
{
  "designerId": "550e8400-e29b-41d4-a716-446655440000",
  "type": "VISUAL",
  "files": [{ "fileType": "IMAGE", "priority": 0, "url": "https://cdn.example.com/image.jpg" }],
  "content": "프로젝트 설명",
  "hashtags": ["그래픽디자인"]
}
```

hashtags는 UUID가 아닌 문자열 목록이며 생략 시 빈 목록이다. 프로젝트 수정은 위 요청에서 designerId를 제외한다. 해시태그 연결·신규 생성 및 파일 교체 정책은 아직 구현되지 않았다.

## 6. 응답 DTO 필드

소스는 5절의 DTO 파일과 같다. 모든 필드는 non-null이며 `CommitteeTeamResponse.members`만 nullable이다. Designer 응답은 아래 계약에 따라 실제 값을 반환한다. 다른 관리 응답은 아직 선언된 계약이다.

| DTO | 필드 |
|---|---|
| `DesignerResponse` | `id: UUID`, `name: String`, `description: String`, `majorType: DesignerMajorType`, `contacts: List<DesignerContactResponse> = emptyList()`, `icons: List<DesignerIconResponse> = emptyList()`, `createdAt: Instant`, `updatedAt: Instant` |
| `DesignerContactResponse` | `id: UUID`, `designerId: UUID`, `type: DesignerContactType`, `content: String`, `createdAt: Instant` |
| `DesignerIconResponse` | `id: UUID`, `designerId: UUID`, `url: String`, `type: DesignerIconType`, `createdAt: Instant` |
| `ProjectResponse` | `id: UUID`, `designer: UUID`, `designerName: String`, `type: ProjectType`, `content: String`, `views: Long`, `createdAt: Instant` |
| `ProjectDetailResponse` | `id: UUID`, `designer: DesignerResponse`, `type: ProjectType`, `content: String`, `views: Long`, `hashtags: List<ProjectHashtagResponse> = emptyList()`, `files: List<ProjectFileResponse> = emptyList()`, `createdAt: Instant` |
| `ProjectFileResponse` | `id: UUID`, `fileType: ProjectFileType`, `priority: Int`, `url: String`, `createdAt: Instant` |
| `ProjectHashtagResponse` | `id: UUID`, `hashtagId: UUID`, `hashtagName: String`, `createdAt: Instant` |
| `HashtagResponse` | `id: UUID`, `name: String`, `createdAt: Instant` |
| `ProfessorResponse` | `id: UUID`, `name: String`, `campus: String`, `labAddress: String`, `contacts: List<ProfessorContactResponse> = emptyList()`, `createdAt: Instant` |
| `ProfessorContactResponse` | `id: UUID`, `professorId: UUID`, `contactType: ProfessorContactType`, `contactValue: String`, `createdAt: Instant` |
| `GuestbookResponse` | `id: UUID`, `authorName: String`, `content: String`, `createdAt: Instant` |
| `CommitteeTeamResponse` | `id: UUID`, `name: String`, `members: List<CommitteeMemberResponse>? = null`, `createdAt: Instant` |
| `CommitteeMemberResponse` | `id: UUID`, `committeeTeamId: UUID`, `name: String`, `type: CommitteeMemberType`, `createdAt: Instant` |

프로젝트 목록의 디자이너 ID 필드명은 designerId가 아닌 designer다. 상세에서는 같은 필드가 디자이너 객체다. 위 응답 DTO에 deletedAt은 없으며 파일 응답에 projectId는 없다.

## 7. 현재 정의되지 않은 API

해시태그·교수·방명록·위원회 팀 단건 조회, 교수 연락처 목록 조회, 조회수 초기화는 현재 Controller에 없다.

프로젝트 파일 개별 생성·수정·삭제 및 우선순위 일괄 변경, 프로젝트 해시태그 연결의 별도 조회·추가·삭제 API도 없다. 프로젝트 생성·수정 DTO에 파일과 해시태그 목록이 포함된다.


## 8. 삭제 정책

삭제는 soft delete로 처리한다. 삭제된 데이터는 DB에만 보존하고 백오피스 목록·조회·수정 대상에서 제외한다. 복구 API와 삭제 데이터 관리 기능은 제공하지 않는다. 상위 데이터 삭제 시 하위 데이터도 함께 soft delete한다. 프로젝트 삭제 시 파일·해시태그 연결을, 팀 삭제 시 팀원을 삭제하는 방향이다. 공유 해시태그 원본은 프로젝트의 하위 소유 데이터가 아니므로 프로젝트 삭제 대상으로 포함하지 않는다. 현재 Designer–Project 외래키와 JPA 관계를 유지한다. 디자이너 삭제 시 소속 프로젝트·파일·해시태그 연결도 함께 soft delete한다.

Designer는 한 트랜잭션에서 연락처·아이콘·프로젝트·프로젝트 파일·해시태그 연결을 soft delete한다. 기존 삭제 행의 삭제 시각·삭제자를 덮어쓰지 않으며 공유 해시태그 원본은 유지한다. 삭제자의 UUID는 인증 principal에서 가져온다. 다른 관리 Controller의 삭제는 아직 204만 반환하므로 서비스 구현 시 동일 정책을 적용해야 한다.
