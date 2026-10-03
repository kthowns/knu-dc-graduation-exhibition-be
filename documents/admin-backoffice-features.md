# 관리자 백오피스 기능 정의서

> **프로젝트**: KNU DC 졸업전시 웹 — 관리자 백오피스  
> **작성일**: 2026-10-03  
> **대상**: 전시 운영 관리자

---

## 목차

1. [개요](#1-개요)
2. [디자이너 관리](#2-디자이너-관리)
3. [프로젝트 관리](#3-프로젝트-관리)
4. [해시태그 관리](#4-해시태그-관리)
5. [교수 관리](#5-교수-관리)
6. [방명록 관리](#6-방명록-관리)
7. [운영위원회 관리](#7-운영위원회-관리)
8. [공통 정책](#8-공통-정책)

---

## 1. 개요

관리자 백오피스는 KNU DC 졸업전시 사이트의 모든 데이터를 관리자가 직접 생성·조회·수정·삭제할 수 있는 내부 운영 시스템입니다.

### 1.1 접근 대상

| 역할 | 설명 |
|------|------|
| 관리자 | `admin_keys` 테이블의 유효한 키를 보유한 운영자 |

### 1.2 기술 기반

- **백엔드**: Kotlin + Spring Boot
- **DB**: PostgreSQL (Flyway 마이그레이션)
- **인증 방식**: Admin Key 기반 (Bearer Token)

### 1.3 Admin Key 관리 정책

- Admin Key는 **애플리케이션에서 관리하지 않으며**, DB에 직접 쿼리로 삽입·삭제한다.
- 서버는 요청 헤더의 키가 `admin_keys` 테이블에 존재하는지 **검증만** 수행한다.
- 유효하지 않은 키로 요청 시 `401 Unauthorized` 반환

---

## 2. 디자이너 관리

> 관련 테이블: `designers`, `designer_contacts`, `designer_icons`

### 2.1 기능 설명

졸업전시에 참여하는 디자이너 정보를 관리한다.  
디자이너는 연락처(SNS, 이메일 등)와 아이콘 이미지를 여러 개 보유할 수 있다.

### 2.2 기능 목록

#### 디자이너 (Designers)

| # | 기능명 | 설명 |
|---|--------|------|
| DSN-01 | 디자이너 목록 조회 | 전체 디자이너 목록 (페이지네이션, 삭제 포함 여부 필터) |
| DSN-02 | 디자이너 단건 조회 | ID 기반 디자이너 상세 정보 (연락처·아이콘 포함) |
| DSN-03 | 디자이너 생성 | 이름, 소개글, 전공 심화 유형 입력 후 생성 |
| DSN-04 | 디자이너 수정 | 이름, 소개글, 전공 심화 유형 수정 |
| DSN-05 | 디자이너 삭제 | Soft delete (`deleted_at` 설정) |
| DSN-06 | 디자이너 복구 | Soft delete 해제 (`deleted_at` → null) |

#### 디자이너 연락처 (Designer Contacts)

| # | 기능명 | 설명 |
|---|--------|------|
| DCT-01 | 연락처 목록 조회 | 특정 디자이너의 연락처 목록 조회 |
| DCT-02 | 연락처 추가 | 연락처 유형(type), 연락처 본문(content) 입력 후 추가 |
| DCT-03 | 연락처 수정 | 연락처 유형 및 본문 수정 |
| DCT-04 | 연락처 삭제 | Soft delete |

#### 디자이너 아이콘 (Designer Icons)

| # | 기능명 | 설명 |
|---|--------|------|
| DIC-01 | 아이콘 목록 조회 | 특정 디자이너의 아이콘 목록 조회 |
| DIC-02 | 아이콘 추가 | 아이콘 URL, 유형(type) 입력 후 추가 |
| DIC-03 | 아이콘 수정 | URL 및 유형 수정 |
| DIC-04 | 아이콘 삭제 | Soft delete |

### 2.3 필드 정의

#### designers

| 필드 | 타입 | 설명 | 제약 |
|------|------|------|------|
| `id` | UUID | 고유 식별자 | PK |
| `name` | varchar(255) | 디자이너 이름 | NOT NULL |
| `description` | text | 소개글 | NOT NULL |
| `major_type` | varchar(255) | 전공 심화 유형 | NOT NULL |
| `created_at` | timestamptz | 생성 일시 | NOT NULL, default now() |
| `updated_at` | timestamptz | 수정 일시 | NOT NULL, default now() |
| `deleted_at` | timestamptz | 삭제 일시 | NULL 가능 (Soft delete) |

#### designer_contacts

| 필드 | 타입 | 설명 | 제약 |
|------|------|------|------|
| `id` | UUID | 고유 식별자 | PK |
| `designer_id` | UUID | 디자이너 참조 | NOT NULL, FK |
| `type` | varchar(255) | 연락처 유형 (예: `EMAIL`, `INSTAGRAM`) | NOT NULL |
| `content` | varchar(255) | 연락처 본문 (예: `user@email.com`) | NOT NULL |

#### designer_icons

| 필드 | 타입 | 설명 | 제약 |
|------|------|------|------|
| `id` | UUID | 고유 식별자 | PK |
| `designer_id` | UUID | 디자이너 참조 | NOT NULL, FK |
| `url` | varchar(255) | 파일 URL | NOT NULL |
| `type` | varchar(255) | 아이콘 유형 (예: `PROFILE`, `PORTFOLIO`) | NOT NULL |

---

## 3. 프로젝트 관리

> 관련 테이블: `projects`, `project_hashtags`, `project_files`

### 3.1 기능 설명

디자이너의 작품(프로젝트)을 관리한다.  
프로젝트는 해시태그와 N:M 관계이며, 파일을 여러 개 보유할 수 있다.

### 3.2 기능 목록

#### 프로젝트 (Projects)

| # | 기능명 | 설명 |
|---|--------|------|
| PRJ-01 | 프로젝트 목록 조회 | 전체 프로젝트 목록 (페이지네이션, 디자이너 필터, 삭제 포함 여부 필터) |
| PRJ-02 | 프로젝트 단건 조회 | ID 기반 프로젝트 상세 정보 (파일·해시태그 포함) |
| PRJ-03 | 프로젝트 생성 | 디자이너 ID, 유형, 본문 입력 후 생성 |
| PRJ-04 | 프로젝트 수정 | 유형, 본문 수정 |
| PRJ-05 | 프로젝트 삭제 | Soft delete |
| PRJ-06 | 프로젝트 복구 | Soft delete 해제 |
| PRJ-07 | 조회수 초기화 | `views` 값을 0으로 리셋 |

#### 프로젝트 파일 (Project Files)

| # | 기능명 | 설명 |
|---|--------|------|
| PFL-01 | 파일 목록 조회 | 특정 프로젝트의 파일 목록 조회 |
| PFL-02 | 파일 추가 | 파일 유형, URL, 우선순위(priority) 입력 후 추가 |
| PFL-03 | 파일 수정 | 파일 유형, URL, 우선순위 수정 |
| PFL-04 | 파일 삭제 | Soft delete |
| PFL-05 | 파일 우선순위 일괄 변경 | 파일 ID 배열을 순서대로 전달하여 priority 일괄 재정렬 |

#### 프로젝트 해시태그 연결 (Project Hashtags)

| # | 기능명 | 설명 |
|---|--------|------|
| PHT-01 | 해시태그 연결 목록 조회 | 특정 프로젝트에 연결된 해시태그 목록 조회 |
| PHT-02 | 해시태그 연결 추가 | 프로젝트에 해시태그 연결 |
| PHT-03 | 해시태그 연결 삭제 | Soft delete |

### 3.3 필드 정의

#### projects

| 필드 | 타입 | 설명 | 제약 |
|------|------|------|------|
| `id` | UUID | 고유 식별자 | PK |
| `designer_id` | UUID | 디자이너 참조 | NOT NULL, FK |
| `type` | varchar(255) | 프로젝트 유형 (예: `GRAPHIC`, `UX`, `BRAND`) | NOT NULL |
| `content` | text | 프로젝트 본문 (설명) | NOT NULL |
| `views` | bigint | 조회수 | NOT NULL, default 0 |

#### project_files

| 필드 | 타입 | 설명 | 제약 |
|------|------|------|------|
| `id` | UUID | 고유 식별자 | PK |
| `project_id` | UUID | 프로젝트 참조 | NOT NULL, FK |
| `file_type` | varchar(255) | 파일 유형 (예: `IMAGE`, `VIDEO`, `PDF`) | NOT NULL |
| `priority` | integer | 우선순위 (낮을수록 먼저 표시) | NOT NULL, default 0 |
| `url` | varchar(255) | 파일 URL | NOT NULL |

---

## 4. 해시태그 관리

> 관련 테이블: `hashtags`

### 4.1 기능 설명

프로젝트에 연결되는 해시태그를 관리한다.

### 4.2 기능 목록

| # | 기능명 | 설명 |
|---|--------|------|
| HT-01 | 해시태그 목록 조회 | 전체 해시태그 목록 (삭제 포함 여부 필터) |
| HT-02 | 해시태그 단건 조회 | ID 기반 단건 조회 |
| HT-03 | 해시태그 생성 | 이름 입력 후 생성 |
| HT-04 | 해시태그 수정 | 이름 수정 |
| HT-05 | 해시태그 삭제 | Soft delete |
| HT-06 | 해시태그 복구 | Soft delete 해제 |

### 4.3 필드 정의

| 필드 | 타입 | 설명 | 제약 |
|------|------|------|------|
| `id` | UUID | 고유 식별자 | PK |
| `name` | varchar(255) | 해시태그 이름 (예: `#그래픽디자인`) | NOT NULL |

---

## 5. 교수 관리

> 관련 테이블: `professors`, `professor_contacts`

### 5.1 기능 설명

지도 교수 정보를 관리한다.  
교수는 여러 연락처(이메일, 전화 등)를 보유할 수 있다.

### 5.2 기능 목록

#### 교수 (Professors)

| # | 기능명 | 설명 |
|---|--------|------|
| PRF-01 | 교수 목록 조회 | 전체 교수 목록 (캠퍼스 필터, 삭제 포함 여부 필터) |
| PRF-02 | 교수 단건 조회 | ID 기반 교수 상세 정보 (연락처 포함) |
| PRF-03 | 교수 생성 | 이름, 캠퍼스, 연구실 주소 입력 후 생성 |
| PRF-04 | 교수 수정 | 이름, 캠퍼스, 연구실 주소 수정 |
| PRF-05 | 교수 삭제 | Soft delete |
| PRF-06 | 교수 복구 | Soft delete 해제 |

#### 교수 연락처 (Professor Contacts)

| # | 기능명 | 설명 |
|---|--------|------|
| PCT-01 | 연락처 목록 조회 | 특정 교수의 연락처 목록 조회 |
| PCT-02 | 연락처 추가 | 연락처 유형(contact_type), 연락처 본문(contact_value) 입력 후 추가 |
| PCT-03 | 연락처 수정 | 연락처 유형 및 본문 수정 |
| PCT-04 | 연락처 삭제 | Soft delete |

### 5.3 필드 정의

#### professors

| 필드 | 타입 | 설명 | 제약 |
|------|------|------|------|
| `id` | UUID | 고유 식별자 | PK |
| `name` | varchar(255) | 교수 이름 | NOT NULL |
| `campus` | varchar(255) | 캠퍼스 (예: `대구`, `상주`) | NOT NULL |
| `lab_address` | varchar(255) | 연구실 주소 | NOT NULL |

#### professor_contacts

| 필드 | 타입 | 설명 | 제약 |
|------|------|------|------|
| `id` | UUID | 고유 식별자 | PK |
| `professor_id` | UUID | 교수 참조 | NOT NULL, FK |
| `contact_type` | varchar(255) | 연락처 유형 (예: `EMAIL`, `PHONE`) | NOT NULL |
| `contact_value` | varchar(255) | 연락처 본문 (예: `prof@knu.ac.kr`) | NOT NULL |

---

## 6. 방명록 관리

> 관련 테이블: `guestbooks`

### 6.1 기능 설명

전시 방문자가 남긴 방명록을 관리한다.  
관리자는 부적절한 방명록을 삭제하거나 내용을 수정할 수 있다.

### 6.2 기능 목록

| # | 기능명 | 설명 |
|---|--------|------|
| GB-01 | 방명록 목록 조회 | 전체 방명록 목록 (페이지네이션, 삭제 포함 여부 필터, 날짜 정렬) |
| GB-02 | 방명록 단건 조회 | ID 기반 단건 조회 |
| GB-03 | 방명록 생성 | 작성자 이름, 본문 입력 후 생성 |
| GB-04 | 방명록 수정 | 작성자 이름, 본문 수정 |
| GB-05 | 방명록 삭제 | Soft delete |
| GB-06 | 방명록 복구 | Soft delete 해제 |

### 6.3 필드 정의

| 필드 | 타입 | 설명 | 제약 |
|------|------|------|------|
| `id` | UUID | 고유 식별자 | PK |
| `author_name` | varchar(255) | 작성자 이름 | NOT NULL |
| `content` | text | 방명록 본문 | NOT NULL |

---

## 7. 운영위원회 관리

> 관련 테이블: `committee_teams`, `committees`

### 7.1 기능 설명

전시를 운영하는 위원회 팀과 팀원을 관리한다.  
팀은 여러 팀원을 보유하며, 각 팀원은 팀장/팀원으로 구분된다.

### 7.2 기능 목록

#### 위원회 팀 (Committee Teams)

| # | 기능명 | 설명 |
|---|--------|------|
| CT-01 | 팀 목록 조회 | 전체 팀 목록 (삭제 포함 여부 필터, 팀원 포함) |
| CT-02 | 팀 단건 조회 | ID 기반 팀 상세 정보 (팀원 목록 포함) |
| CT-03 | 팀 생성 | 팀 이름 입력 후 생성 |
| CT-04 | 팀 수정 | 팀 이름 수정 |
| CT-05 | 팀 삭제 | Soft delete |
| CT-06 | 팀 복구 | Soft delete 해제 |

#### 위원회 팀원 (Committees)

| # | 기능명 | 설명 |
|---|--------|------|
| CM-01 | 팀원 목록 조회 | 특정 팀의 팀원 목록 조회 |
| CM-02 | 팀원 추가 | 팀원 이름, 구분(type) 입력 후 추가 |
| CM-03 | 팀원 수정 | 팀원 이름 및 구분 수정 |
| CM-04 | 팀원 삭제 | Soft delete |
| CM-05 | 팀원 복구 | Soft delete 해제 |

### 7.3 필드 정의

#### committee_teams

| 필드 | 타입 | 설명 | 제약 |
|------|------|------|------|
| `id` | UUID | 고유 식별자 | PK |
| `name` | varchar(255) | 팀 이름 (예: `홍보팀`, `기획팀`) | NOT NULL |

#### committees

| 필드 | 타입 | 설명 | 제약 |
|------|------|------|------|
| `id` | UUID | 고유 식별자 | PK |
| `committee_team_id` | UUID | 팀 참조 | NOT NULL, FK |
| `name` | varchar(255) | 팀원 이름 | NOT NULL |
| `type` | varchar(255) | 팀원 구분 (예: `LEADER`, `MEMBER`) | NOT NULL |
| `created_at` | timestamptz | 생성 일시 | NOT NULL, default now() |
| `updated_at` | timestamptz | 수정 일시 | NOT NULL, default now() |
| `deleted_at` | timestamptz | 삭제 일시 | NULL 가능 (Soft delete) |

---

## 8. 공통 정책

### 8.1 인증

- 모든 관리자 API는 `Authorization: Bearer {admin_key}` 헤더 필수
- Admin Key는 DB에 직접 쿼리로 관리하며, 서버는 검증만 수행한다.
- 인증 실패 시 `401 Unauthorized` 반환

### 8.2 Soft Delete

- 대부분의 테이블은 `deleted_at` 컬럼으로 Soft delete 운영
- 목록 조회 시 기본은 활성 데이터만 반환 (`deleted_at IS NULL`)
- `includeDeleted=true` 쿼리 파라미터로 삭제된 데이터 포함 가능

### 8.3 응답 형식

```json
{
  "success": true,
  "data": { ... },
  "message": null
}
```

- 오류 시 `success: false`, `message`에 오류 설명 반환

### 8.4 페이지네이션

- `page` (0-based), `size` (기본 20) 쿼리 파라미터 사용
- 응답에 `totalElements`, `totalPages`, `content` 포함

### 8.5 ID 생성

- 모든 `id`는 서버에서 UUID v4로 생성

### 8.6 타임존

- 서버는 UTC 기준으로 타임스탬프 저장
- API 응답은 ISO 8601 형식 (`2026-10-03T08:00:00Z`)
