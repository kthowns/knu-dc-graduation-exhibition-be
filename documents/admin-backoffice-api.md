# 관리자 백오피스 API 명세서

> **프로젝트**: KNU DC 졸업전시 웹 — 관리자 백오피스  
> **작성일**: 2026-10-03  
> **Base URL**: `/api/admin`  
> **인증**: 모든 엔드포인트에 `Authorization: Bearer {admin_key}` 헤더 필수  
> **Admin Key 관리**: DB에 직접 쿼리로 삽입·삭제하며, 서버는 검증만 수행

---

## 목차

1. [공통 규격](#1-공통-규격)
2. [디자이너 API](#2-디자이너-api)
3. [프로젝트 API](#3-프로젝트-api)
4. [해시태그 API](#4-해시태그-api)
5. [교수 API](#5-교수-api)
6. [방명록 API](#6-방명록-api)
7. [운영위원회 API](#7-운영위원회-api)

---

## 1. 공통 규격

### 1.1 공통 응답 구조
- 성공 시
```json
{
  "message": null,
  "data": { }
}
```

| 필드 | 타입 | 설명 |
|------|------|------|
| `data` | object \| array \| null | 응답 데이터 |
| `message` | string \| null | 메시지 |

- 실패 시
```json
{
  "errorCode": "COMMON_0001",
  "message": "서버 내부에 오류가 발생했습니다.",
  "errors": {}
}
```

| 필드          | 타입          | 설명    |
|-------------|-------------|-------|
| `errorCode` | string      | 에러코드  |
| `message`   | string      | 메시지   |
| `errors`    | map \| null | 필드 에러 |

### 1.2 페이지네이션 응답 구조

```json
{
  "success": true,
  "data": {
    "content": [ ],
    "page": 0,
    "size": 20,
    "totalElements": 100,
    "totalPages": 5
  }
}
```

### 1.3 공통 쿼리 파라미터

| 파라미터 | 타입 | 기본값 | 설명 |
|----------|------|--------|------|
| `page` | integer | `0` | 페이지 번호 (0-based) |
| `size` | integer | `20` | 페이지 크기 |
| `includeDeleted` | boolean | `false` | 삭제된 데이터 포함 여부 |

### 1.4 HTTP 상태 코드

| 코드 | 설명 |
|------|------|
| `200 OK` | 조회/수정 성공 |
| `201 Created` | 생성 성공 |
| `204 No Content` | 삭제 성공 |
| `400 Bad Request` | 요청 파라미터/바디 오류 |
| `401 Unauthorized` | Admin Key 없음 또는 유효하지 않음 |
| `404 Not Found` | 리소스 없음 |
| `409 Conflict` | 중복 데이터 충돌 |
| `500 Internal Server Error` | 서버 내부 오류 |

---

## 2. 디자이너 API

Base: `/api/admin/designers`

---

### 2.1 디자이너 목록 조회

```
GET /api/admin/designers
```

**Query Parameters**

| 파라미터 | 타입 | 기본값 | 설명 |
|----------|------|--------|------|
| `page` | integer | `0` | 페이지 번호 |
| `size` | integer | `20` | 페이지 크기 |
| `includeDeleted` | boolean | `false` | 삭제된 디자이너 포함 |
| `majorType` | string | - | 전공 심화 유형 필터 |

**Response `200 OK`**
```json
{
  "success": true,
  "data": {
    "content": [
      {
        "id": "550e8400-e29b-41d4-a716-446655440000",
        "name": "홍길동",
        "description": "그래픽 디자이너입니다.",
        "majorType": "VISUAL",
        "createdAt": "2026-10-01T00:00:00Z",
        "updatedAt": "2026-10-01T00:00:00Z",
        "deletedAt": null
      }
    ],
    "page": 0,
    "size": 20,
    "totalElements": 50,
    "totalPages": 3
  }
}
```

---

### 2.2 디자이너 단건 조회

```
GET /api/admin/designers/{designerId}
```

**Path Parameters**

| 파라미터 | 타입 | 설명 |
|----------|------|------|
| `designerId` | UUID | 디자이너 ID |

**Response `200 OK`**
```json
{
  "success": true,
  "data": {
    "id": "550e8400-e29b-41d4-a716-446655440000",
    "name": "홍길동",
    "description": "그래픽 디자이너입니다.",
    "majorType": "VISUAL",
    "contacts": [
      {
        "id": "...",
        "type": "INSTAGRAM",
        "content": "@hong_design"
      }
    ],
    "icons": [
      {
        "id": "...",
        "url": "https://cdn.example.com/icon.png",
        "type": "PROFILE"
      }
    ],
    "createdAt": "2026-10-01T00:00:00Z",
    "updatedAt": "2026-10-01T00:00:00Z",
    "deletedAt": null
  }
}
```

---

### 2.3 디자이너 생성

```
POST /api/admin/designers
```

**Request Body**
```json
{
  "name": "홍길동",
  "description": "그래픽 디자이너입니다.",
  "majorType": "VISUAL"
}
```

| 필드 | 타입 | 필수 | 설명 |

|------|------|------|------|
| `name` | string | ✅ | 디자이너 이름 |
| `description` | string | ✅ | 소개글 |
| `majorType` | string | ✅ | 전공 심화 유형 |

**Response `201 Created`** — 생성된 디자이너 객체 반환

---

### 2.4 디자이너 수정

```
PUT /api/admin/designers/{designerId}
```

**Request Body**
```json
{
  "name": "홍길동",
  "description": "수정된 소개글입니다.",
  "majorType": "UX"
}
```

| 필드 | 타입 | 필수 | 설명 |
|------|------|------|------|
| `name` | string | ✅ | 디자이너 이름 |
| `description` | string | ✅ | 소개글 |
| `majorType` | string | ✅ | 전공 심화 유형 |

**Response `200 OK`** — 수정된 디자이너 객체 반환

---

### 2.5 디자이너 삭제 (Soft Delete)

```
DELETE /api/admin/designers/{designerId}
```

**Response `204 No Content`**

---

### 2.6 디자이너 복구

```
PATCH /api/admin/designers/{designerId}/restore
```

**Response `200 OK`** — 복구된 디자이너 객체 반환

---

### 2.7 디자이너 연락처 목록 조회

```
GET /api/admin/designers/{designerId}/contacts
```

**Response `200 OK`**
```json
{
  "success": true,
  "data": [
    {
      "id": "...",
      "designerId": "...",
      "type": "INSTAGRAM",
      "content": "@hong_design",
      "createdAt": "2026-10-01T00:00:00Z",
      "deletedAt": null
    }
  ]
}
```

---

### 2.8 디자이너 연락처 추가

```
POST /api/admin/designers/{designerId}/contacts
```

**Request Body**
```json
{
  "type": "INSTAGRAM",
  "content": "@hong_design"
}
```

| 필드 | 타입 | 필수 | 설명 |
|------|------|------|------|
| `type` | string | ✅ | 연락처 유형 (예: `EMAIL`, `INSTAGRAM`, `GITHUB`) |
| `content` | string | ✅ | 연락처 본문 |

**Response `201 Created`**

---

### 2.9 디자이너 연락처 수정

```
PUT /api/admin/designers/{designerId}/contacts/{contactId}
```

**Request Body**
```json
{
  "type": "EMAIL",
  "content": "hong@design.com"
}
```

**Response `200 OK`**

---

### 2.10 디자이너 연락처 삭제

```
DELETE /api/admin/designers/{designerId}/contacts/{contactId}
```

**Response `204 No Content`**

---

### 2.11 디자이너 아이콘 목록 조회

```
GET /api/admin/designers/{designerId}/icons
```

**Response `200 OK`**
```json
{
  "success": true,
  "data": [
    {
      "id": "...",
      "designerId": "...",
      "url": "https://cdn.example.com/icon.png",
      "type": "PROFILE",
      "createdAt": "2026-10-01T00:00:00Z",
      "deletedAt": null
    }
  ]
}
```

---

### 2.12 디자이너 아이콘 추가

```
POST /api/admin/designers/{designerId}/icons
```

**Request Body**
```json
{
  "url": "https://cdn.example.com/icon.png",
  "type": "PROFILE"
}
```

| 필드 | 타입 | 필수 | 설명 |
|------|------|------|------|
| `url` | string | ✅ | 아이콘 파일 URL |
| `type` | string | ✅ | 아이콘 유형 (예: `PROFILE`, `PORTFOLIO`) |

**Response `201 Created`**

---

### 2.13 디자이너 아이콘 수정

```
PUT /api/admin/designers/{designerId}/icons/{iconId}
```

**Request Body**
```json
{
  "url": "https://cdn.example.com/new-icon.png",
  "type": "PROFILE"
}
```

**Response `200 OK`**

---

### 2.14 디자이너 아이콘 삭제

```
DELETE /api/admin/designers/{designerId}/icons/{iconId}
```

**Response `204 No Content`**

---

## 3. 프로젝트 API

Base: `/api/admin/projects`

---

### 3.1 프로젝트 목록 조회

```
GET /api/admin/projects
```

**Query Parameters**

| 파라미터 | 타입 | 기본값 | 설명 |
|----------|------|--------|------|
| `page` | integer | `0` | 페이지 번호 |
| `size` | integer | `20` | 페이지 크기 |
| `includeDeleted` | boolean | `false` | 삭제된 프로젝트 포함 |
| `designerId` | UUID | - | 특정 디자이너의 프로젝트만 필터 |
| `type` | string | - | 프로젝트 유형 필터 |

**Response `200 OK`**
```json
{
  "success": true,
  "data": {
    "content": [
      {
        "id": "...",
        "designerId": "...",
        "designerName": "홍길동",
        "type": "GRAPHIC",
        "content": "프로젝트 설명...",
        "views": 123,
        "createdAt": "2026-10-01T00:00:00Z",
        "deletedAt": null
      }
    ],
    "page": 0,
    "size": 20,
    "totalElements": 80,
    "totalPages": 4
  }
}
```

---

### 3.2 프로젝트 단건 조회

```
GET /api/admin/projects/{projectId}
```

**Response `200 OK`**
```json
{
  "success": true,
  "data": {
    "id": "...",
    "designerId": "...",
    "designerName": "홍길동",
    "type": "GRAPHIC",
    "content": "프로젝트 설명...",
    "views": 123,
    "hashtags": [
      { "id": "...", "name": "#그래픽디자인" }
    ],
    "files": [
      {
        "id": "...",
        "fileType": "IMAGE",
        "priority": 0,
        "url": "https://cdn.example.com/image.jpg"
      }
    ],
    "createdAt": "2026-10-01T00:00:00Z",
    "deletedAt": null
  }
}
```

---

### 3.3 프로젝트 생성

```
POST /api/admin/projects
```

**Request Body**
```json
{
  "designerId": "550e8400-e29b-41d4-a716-446655440000",
  "type": "GRAPHIC",
  "content": "프로젝트 설명입니다."
}
```

| 필드 | 타입 | 필수 | 설명 |
|------|------|------|------|
| `designerId` | UUID | ✅ | 연결할 디자이너 ID |
| `type` | string | ✅ | 프로젝트 유형 |
| `content` | string | ✅ | 프로젝트 본문 (설명) |

**Response `201 Created`**

---

### 3.4 프로젝트 수정

```
PUT /api/admin/projects/{projectId}
```

**Request Body**
```json
{
  "type": "UX",
  "content": "수정된 프로젝트 설명입니다."
}
```

| 필드 | 타입 | 필수 | 설명 |
|------|------|------|------|
| `type` | string | ✅ | 프로젝트 유형 |
| `content` | string | ✅ | 프로젝트 본문 |

**Response `200 OK`**

---

### 3.5 프로젝트 삭제 (Soft Delete)

```
DELETE /api/admin/projects/{projectId}
```

**Response `204 No Content`**

---

### 3.6 프로젝트 복구

```
PATCH /api/admin/projects/{projectId}/restore
```

**Response `200 OK`**

---

### 3.7 프로젝트 조회수 초기화

```
PATCH /api/admin/projects/{projectId}/views/reset
```

**Response `200 OK`**
```json
{
  "success": true,
  "data": {
    "id": "...",
    "views": 0
  }
}
```

---

### 3.8 프로젝트 파일 목록 조회

```
GET /api/admin/projects/{projectId}/files
```

**Response `200 OK`**
```json
{
  "success": true,
  "data": [
    {
      "id": "...",
      "projectId": "...",
      "fileType": "IMAGE",
      "priority": 0,
      "url": "https://cdn.example.com/image.jpg",
      "createdAt": "2026-10-01T00:00:00Z",
      "deletedAt": null
    }
  ]
}
```

---

### 3.9 프로젝트 파일 추가

```
POST /api/admin/projects/{projectId}/files
```

**Request Body**
```json
{
  "fileType": "IMAGE",
  "priority": 0,
  "url": "https://cdn.example.com/image.jpg"
}
```

| 필드 | 타입 | 필수 | 설명 |
|------|------|------|------|
| `fileType` | string | ✅ | 파일 유형 (예: `IMAGE`, `VIDEO`, `PDF`) |
| `priority` | integer | ✅ | 우선순위 (낮을수록 먼저 표시) |
| `url` | string | ✅ | 파일 URL |

**Response `201 Created`**

---

### 3.10 프로젝트 파일 수정

```
PUT /api/admin/projects/{projectId}/files/{fileId}
```

**Request Body**
```json
{
  "fileType": "VIDEO",
  "priority": 1,
  "url": "https://cdn.example.com/video.mp4"
}
```

**Response `200 OK`**

---

### 3.11 프로젝트 파일 삭제

```
DELETE /api/admin/projects/{projectId}/files/{fileId}
```

**Response `204 No Content`**

---

### 3.12 프로젝트 파일 우선순위 일괄 변경

```
PATCH /api/admin/projects/{projectId}/files/priority
```

**Request Body**

파일 ID를 원하는 순서대로 배열로 전달. `priority`는 배열 인덱스(0-based)로 자동 설정된다.

```json
{
  "fileIds": [
    "uuid-file-3",
    "uuid-file-1",
    "uuid-file-2"
  ]
}
```

| 필드 | 타입 | 필수 | 설명 |
|------|------|------|------|
| `fileIds` | UUID[] | ✅ | 파일 ID 배열 (순서 = priority) |

**Response `200 OK`**

---

### 3.13 프로젝트 해시태그 연결 목록 조회

```
GET /api/admin/projects/{projectId}/hashtags
```

**Response `200 OK`**
```json
{
  "success": true,
  "data": [
    {
      "id": "...",
      "projectId": "...",
      "hashtagId": "...",
      "hashtagName": "#그래픽디자인",
      "createdAt": "2026-10-01T00:00:00Z",
      "deletedAt": null
    }
  ]
}
```

---

### 3.14 프로젝트 해시태그 연결 추가

```
POST /api/admin/projects/{projectId}/hashtags
```

**Request Body**
```json
{
  "hashtagId": "550e8400-e29b-41d4-a716-446655440010"
}
```

| 필드 | 타입 | 필수 | 설명 |
|------|------|------|------|
| `hashtagId` | UUID | ✅ | 연결할 해시태그 ID |

**Response `201 Created`**

---

### 3.15 프로젝트 해시태그 연결 삭제

```
DELETE /api/admin/projects/{projectId}/hashtags/{projectHashtagId}
```

**Response `204 No Content`**

---

## 4. 해시태그 API

Base: `/api/admin/hashtags`

---

### 4.1 해시태그 목록 조회

```
GET /api/admin/hashtags
```

**Query Parameters**

| 파라미터 | 타입 | 기본값 | 설명 |
|----------|------|--------|------|
| `includeDeleted` | boolean | `false` | 삭제된 해시태그 포함 |
| `keyword` | string | - | 이름 검색 키워드 |

**Response `200 OK`**
```json
{
  "success": true,
  "data": [
    {
      "id": "...",
      "name": "#그래픽디자인",
      "createdAt": "2026-10-01T00:00:00Z",
      "deletedAt": null
    }
  ]
}
```

---

### 4.2 해시태그 단건 조회

```
GET /api/admin/hashtags/{hashtagId}
```

**Response `200 OK`**

---

### 4.3 해시태그 생성

```
POST /api/admin/hashtags
```

**Request Body**
```json
{
  "name": "#그래픽디자인"
}
```

| 필드 | 타입 | 필수 | 설명 |
|------|------|------|------|
| `name` | string | ✅ | 해시태그 이름 |

**Response `201 Created`**

---

### 4.4 해시태그 수정

```
PUT /api/admin/hashtags/{hashtagId}
```

**Request Body**
```json
{
  "name": "#UX디자인"
}
```

**Response `200 OK`**

---

### 4.5 해시태그 삭제 (Soft Delete)

```
DELETE /api/admin/hashtags/{hashtagId}
```

**Response `204 No Content`**

---

### 4.6 해시태그 복구

```
PATCH /api/admin/hashtags/{hashtagId}/restore
```

**Response `200 OK`**

---

## 5. 교수 API

Base: `/api/admin/professors`

---

### 5.1 교수 목록 조회

```
GET /api/admin/professors
```

**Query Parameters**

| 파라미터 | 타입 | 기본값 | 설명 |
|----------|------|--------|------|
| `page` | integer | `0` | 페이지 번호 |
| `size` | integer | `20` | 페이지 크기 |
| `includeDeleted` | boolean | `false` | 삭제된 교수 포함 |
| `campus` | string | - | 캠퍼스 필터 |

**Response `200 OK`**
```json
{
  "success": true,
  "data": {
    "content": [
      {
        "id": "...",
        "name": "김교수",
        "campus": "대구",
        "labAddress": "IT 대학 203호",
        "createdAt": "2026-10-01T00:00:00Z",
        "deletedAt": null
      }
    ],
    "page": 0,
    "size": 20,
    "totalElements": 10,
    "totalPages": 1
  }
}
```

---

### 5.2 교수 단건 조회

```
GET /api/admin/professors/{professorId}
```

**Response `200 OK`**
```json
{
  "success": true,
  "data": {
    "id": "...",
    "name": "김교수",
    "campus": "대구",
    "labAddress": "IT 대학 203호",
    "contacts": [
      {
        "id": "...",
        "contactType": "EMAIL",
        "contactValue": "kim@knu.ac.kr"
      }
    ],
    "createdAt": "2026-10-01T00:00:00Z",
    "deletedAt": null
  }
}
```

---

### 5.3 교수 생성

```
POST /api/admin/professors
```

**Request Body**
```json
{
  "name": "김교수",
  "campus": "대구",
  "labAddress": "IT 대학 203호"
}
```

| 필드 | 타입 | 필수 | 설명 |
|------|------|------|------|
| `name` | string | ✅ | 교수 이름 |
| `campus` | string | ✅ | 캠퍼스 |
| `labAddress` | string | ✅ | 연구실 주소 |

**Response `201 Created`**

---

### 5.4 교수 수정

```
PUT /api/admin/professors/{professorId}
```

**Request Body**
```json
{
  "name": "김교수",
  "campus": "대구",
  "labAddress": "IT 대학 204호"
}
```

**Response `200 OK`**

---

### 5.5 교수 삭제 (Soft Delete)

```
DELETE /api/admin/professors/{professorId}
```

**Response `204 No Content`**

---

### 5.6 교수 복구

```
PATCH /api/admin/professors/{professorId}/restore
```

**Response `200 OK`**

---

### 5.7 교수 연락처 목록 조회

```
GET /api/admin/professors/{professorId}/contacts
```

**Response `200 OK`**
```json
{
  "success": true,
  "data": [
    {
      "id": "...",
      "professorId": "...",
      "contactType": "EMAIL",
      "contactValue": "kim@knu.ac.kr",
      "createdAt": "2026-10-01T00:00:00Z",
      "deletedAt": null
    }
  ]
}
```

---

### 5.8 교수 연락처 추가

```
POST /api/admin/professors/{professorId}/contacts
```

**Request Body**
```json
{
  "contactType": "EMAIL",
  "contactValue": "kim@knu.ac.kr"
}
```

| 필드 | 타입 | 필수 | 설명 |
|------|------|------|------|
| `contactType` | string | ✅ | 연락처 유형 (예: `EMAIL`, `PHONE`) |
| `contactValue` | string | ✅ | 연락처 본문 |

**Response `201 Created`**

---

### 5.9 교수 연락처 수정

```
PUT /api/admin/professors/{professorId}/contacts/{contactId}
```

**Request Body**
```json
{
  "contactType": "PHONE",
  "contactValue": "053-950-0000"
}
```

**Response `200 OK`**

---

### 5.10 교수 연락처 삭제

```
DELETE /api/admin/professors/{professorId}/contacts/{contactId}
```

**Response `204 No Content`**

---

## 6. 방명록 API

Base: `/api/admin/guestbooks`

---

### 6.1 방명록 목록 조회

```
GET /api/admin/guestbooks
```

**Query Parameters**

| 파라미터 | 타입 | 기본값 | 설명 |
|----------|------|--------|------|
| `page` | integer | `0` | 페이지 번호 |
| `size` | integer | `20` | 페이지 크기 |
| `includeDeleted` | boolean | `false` | 삭제된 방명록 포함 |
| `sort` | string | `createdAt,desc` | 정렬 기준 |

**Response `200 OK`**
```json
{
  "success": true,
  "data": {
    "content": [
      {
        "id": "...",
        "authorName": "방문객",
        "content": "전시가 너무 좋았어요!",
        "createdAt": "2026-10-02T12:00:00Z",
        "deletedAt": null
      }
    ],
    "page": 0,
    "size": 20,
    "totalElements": 200,
    "totalPages": 10
  }
}
```

---

### 6.2 방명록 단건 조회

```
GET /api/admin/guestbooks/{guestbookId}
```

**Response `200 OK`**

---

### 6.3 방명록 생성

```
POST /api/admin/guestbooks
```

**Request Body**
```json
{
  "authorName": "방문객",
  "content": "전시가 너무 좋았어요!"
}
```

| 필드 | 타입 | 필수 | 설명 |
|------|------|------|------|
| `authorName` | string | ✅ | 작성자 이름 |
| `content` | string | ✅ | 방명록 본문 |

**Response `201 Created`**

---

### 6.4 방명록 수정

```
PUT /api/admin/guestbooks/{guestbookId}
```

**Request Body**
```json
{
  "authorName": "방문객",
  "content": "수정된 내용입니다."
}
```

**Response `200 OK`**

---

### 6.5 방명록 삭제 (Soft Delete)

```
DELETE /api/admin/guestbooks/{guestbookId}
```

**Response `204 No Content`**

---

### 6.6 방명록 복구

```
PATCH /api/admin/guestbooks/{guestbookId}/restore
```

**Response `200 OK`**

---

## 7. 운영위원회 API

Base: `/api/admin/committee-teams`

---

### 7.1 위원회 팀 목록 조회

```
GET /api/admin/committee-teams
```

**Query Parameters**

| 파라미터 | 타입 | 기본값 | 설명 |
|----------|------|--------|------|
| `includeDeleted` | boolean | `false` | 삭제된 팀 포함 |
| `includeMembers` | boolean | `false` | 팀원 목록 포함 |

**Response `200 OK`**
```json
{
  "success": true,
  "data": [
    {
      "id": "...",
      "name": "홍보팀",
      "members": [
        {
          "id": "...",
          "name": "김팀장",
          "type": "LEADER"
        }
      ],
      "createdAt": "2026-10-01T00:00:00Z",
      "deletedAt": null
    }
  ]
}
```

---

### 7.2 위원회 팀 단건 조회

```
GET /api/admin/committee-teams/{teamId}
```

**Response `200 OK`**
```json
{
  "success": true,
  "data": {
    "id": "...",
    "name": "홍보팀",
    "members": [
      {
        "id": "...",
        "name": "김팀장",
        "type": "LEADER"
      },
      {
        "id": "...",
        "name": "이팀원",
        "type": "MEMBER"
      }
    ],
    "createdAt": "2026-10-01T00:00:00Z",
    "deletedAt": null
  }
}
```

---

### 7.3 위원회 팀 생성

```
POST /api/admin/committee-teams
```

**Request Body**
```json
{
  "name": "홍보팀"
}
```

| 필드 | 타입 | 필수 | 설명 |
|------|------|------|------|
| `name` | string | ✅ | 팀 이름 |

**Response `201 Created`**

---

### 7.4 위원회 팀 수정

```
PUT /api/admin/committee-teams/{teamId}
```

**Request Body**
```json
{
  "name": "기획팀"
}
```

**Response `200 OK`**

---

### 7.5 위원회 팀 삭제 (Soft Delete)

```
DELETE /api/admin/committee-teams/{teamId}
```

**Response `204 No Content`**

---

### 7.6 위원회 팀 복구

```
PATCH /api/admin/committee-teams/{teamId}/restore
```

**Response `200 OK`**

---

### 7.7 팀원 목록 조회

```
GET /api/admin/committee-teams/{teamId}/members
```

**Response `200 OK`**
```json
{
  "success": true,
  "data": [
    {
      "id": "...",
      "committeeTeamId": "...",
      "name": "김팀장",
      "type": "LEADER",
      "createdAt": "2026-10-01T00:00:00Z",
      "deletedAt": null
    }
  ]
}
```

---

### 7.8 팀원 추가

```
POST /api/admin/committee-teams/{teamId}/members
```

**Request Body**
```json
{
  "name": "박팀원",
  "type": "MEMBER"
}
```

| 필드 | 타입 | 필수 | 설명 |
|------|------|------|------|
| `name` | string | ✅ | 팀원 이름 |
| `type` | string | ✅ | 팀원 구분 (`LEADER` \| `MEMBER`) |

**Response `201 Created`**

---

### 7.9 팀원 수정

```
PUT /api/admin/committee-teams/{teamId}/members/{memberId}
```

**Request Body**
```json
{
  "name": "박팀원",
  "type": "LEADER"
}
```

**Response `200 OK`**

---

### 7.10 팀원 삭제 (Soft Delete)

```
DELETE /api/admin/committee-teams/{teamId}/members/{memberId}
```

**Response `204 No Content`**

---

### 7.11 팀원 복구

```
PATCH /api/admin/committee-teams/{teamId}/members/{memberId}/restore
```

**Response `200 OK`**
