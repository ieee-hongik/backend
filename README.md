# 홍익대학교 IEEE 웹사이트 — Backend

홍익대학교 IEEE 웹사이트의 백엔드 저장소입니다.

## 관련 저장소

- Frontend: https://github.com/ieee-hongik/frontend
- Backend: https://github.com/ieee-hongik/backend

## 개발 환경

| 항목 | 버전·도구 |
| --- | --- |
| Java | 21 |
| 초기 실행 확인 JDK | Eclipse Temurin 21.0.12 |
| Spring Boot | 4.1.2 |
| 빌드 도구 | Gradle 9.8.2 · Groovy DSL |
| IDE | IntelliJ IDEA |

Gradle은 저장소에 포함된 Wrapper를 사용합니다.
IntelliJ의 Project SDK와 Gradle JVM을 JDK 21로 설정합니다.

## 현재 구성

- Spring Web MVC
- Validation
- 자동 작업 실패 기록용 JDBC 저장 계층과 MySQL 드라이버
- Spring Boot 기본 테스트 환경

기본 프로젝트 실행·테스트·빌드를 확인했습니다.
이미지 업로드 URL 발급·완료 검증 API와 S3·CloudFront 연결, 공통 응답·예외 처리를 구성했습니다.

팀원 사용 방법: [이미지 업로드 사용 가이드](#이미지-업로드-사용-가이드)

## 실행

저장소 루트에서 실행합니다.

기본 `development` 프로필은 로컬 MySQL을 사용합니다. `.env.dev.example`을 `.env.dev`로 복사해 비밀번호를 변경하고 `docker compose --env-file .env.dev -f compose.dev.yaml up -d`로 DB를 시작합니다. Spring 실행 환경에도 같은 `DB_USERNAME`, `DB_PASSWORD`와 필요한 경우 `DB_PORT`를 등록합니다. Compose의 `--env-file`은 IntelliJ나 호스트에서 실행하는 Spring 프로세스에 환경변수를 자동 전달하지 않습니다.

자동 작업 실패 기록은 현재 `development`·`test` 프로필에서 비활성화되어 있습니다. 해당 기능의 로컬 검증은 별도 `prod` 프로필과 로컬 DB의 `DB_URL`·`DB_USERNAME`·`DB_PASSWORD`를 사용하며, 빈 로컬 DB에서만 `SPRING_SQL_INIT_MODE=always`로 실패 기록 테이블을 초기화합니다. 운영 DB에서는 자동 초기화를 활성화하지 않습니다.

Windows PowerShell:

```powershell
.\gradlew.bat bootRun
```

macOS / Linux:

```sh
./gradlew bootRun
```

기본 포트는 8080입니다.
아직 루트 경로의 API가 없으므로 / 요청의 404 응답은 정상입니다.

## 테스트 및 빌드

Windows PowerShell:

```powershell
.\gradlew.bat build
```

macOS / Linux:

```sh
./gradlew build
```

build는 기본 테스트를 포함합니다.
빌드 결과는 build/libs 아래에 생성됩니다.

테스트만 실행할 경우:

```powershell
.\gradlew.bat test
```

기본 앱 시작 테스트는 `test` 프로필에서 DB 없이 실행합니다. 자동 작업 실패 기록 테스트는 별도 `job-failure-test` 프로필에서 임베디드 H2 및 실패 기록 스키마를 사용합니다.

## 자동 작업에서 실패 기록 남기기

자동 작업 클래스에 `AutomaticJobFailureRecorder`를 주입합니다. 아래 예시는 호출 방식이며 `jobType`과 대상 종류는 업무 코드에서 정한 고정 식별자입니다. 식별자는 영문 대문자로 시작하고 영문 대문자·숫자·밑줄을 최대 80자까지 쓸 수 있습니다. 개별 대상이 없는 작업은 두 번째 인자로 `null`을 전달합니다.

```java
try {
    worker.process(targetId);
} catch (RuntimeException failure) {
    failureRecorder.recordFailure(jobType, new AutomaticJobFailureRecorder.Target(targetType, targetId), failure);
    throw failure;
}
```

위 코드는 스케줄러에서 실제 업무를 수행하는 트랜잭션 메서드를 호출하는 경계에 둡니다. 업무가 실패한 뒤 원래 예외를 다시 던져 스케줄러가 실패를 알 수 있게 합니다. 여러 대상을 처리할 때 중단·계속 여부는 각 업무에서 결정합니다.

`AutomaticJobFailureRecorder`는 `REQUIRES_NEW`로 실패 기록 저장을 별도 트랜잭션에서 처리합니다. 호출 시점에 업무 트랜잭션이 열려 있어도 별도 커밋하므로 업무 롤백과 독립적입니다. 가능하면 업무 트랜잭션을 종료한 뒤 호출하면 동시에 필요한 DB 연결 수를 줄일 수 있습니다.

테이블에는 작업과 대상 식별자, UTC 실패 시각, 예외 클래스, 고정 오류 안내를 저장합니다. 실패 기록 ID는 서버 로그 검색에도 사용합니다. 원본 예외 메시지·스택 트레이스는 이 기능이 저장하거나 로그에 추가하지 않습니다. 기록 저장이 실패하면 DB에 행을 남기지 못할 수 있으며, 로그에 실패 ID·검증된 작업 종류·예외 클래스를 남깁니다. 호출자는 원래 업무 오류를 다시 던질 수 있습니다.

## 브랜치 규칙

| 브랜치 | 용도 |
| --- | --- |
| main | 배포용 |
| dev | 개발 통합용 |
| 타입/#이슈번호 | 개별 작업용 |

- 작업 브랜치는 최신 dev에서 생성합니다.
- 작업 브랜치 → dev는 Squash and merge를 사용합니다.
- dev → main은 Create a merge commit을 사용합니다.
- PR 작성자를 제외한 다른 개발자 최소 1명의 승인을 받습니다.
- main 머지는 팀장 DAYOUN1205가 담당합니다.
- main·dev에 직접 푸시하지 않습니다.
- 완료한 작업 브랜치는 수동 삭제합니다.

최초 커밋·브랜치 생성은 보호 설정 적용 전에 진행합니다.

## 브랜치·커밋 타입

| 타입 | 용도 |
| --- | --- |
| feat | 새로운 기능 추가 |
| fix | 버그 수정 |
| refactor | 기능 변경 없는 코드 구조 개선 |
| docs | 문서 작성·수정 |
| chore | 기타 설정·유지보수 |
| build | 빌드 설정·의존성 변경 |
| test | 테스트 추가·수정 |
| style | 코드 형식 변경 |
| design | UI·CSS 변경 |

브랜치 예: feat/#1

## 커밋 규칙

- 형식: 타입: 변경 내용
- 타입은 영문 소문자, 설명은 한글로 작성합니다.
- 제목 끝에 마침표를 붙이지 않습니다.
- 제목은 가능한 한 50자 이내로 간결하게 작성합니다.
- 커밋에 이슈 번호를 넣지 않습니다.
- 관련 이슈는 작업 브랜치와 PR에 표시합니다.
- 본문은 필요한 경우에만 작성하며 제목과 빈 줄로 구분합니다.

예: chore: 백엔드 기본 프로젝트 및 협업 설정 추가

## 설정 파일 관리

- 공통 설정은 application.properties 등으로 관리합니다.
- 실제 비밀값을 공통 설정 파일에 직접 작성하지 않습니다.
- .env 및 application-local 설정 파일은 Git에서 제외합니다.
- 환경변수 항목이 정해지면 비밀값 없이 예시 파일과 설정 방법을 추가합니다.
- Gradle Wrapper 파일과 gradle-wrapper.jar는 커밋합니다.

## 추후 구성

- 기능명세·ERD에 따른 도메인별 레이어드 구조
- 도메인별 MySQL 테이블 및 영속성 계층 확장
- 메일·Excel·PDF 관련 설정

AWS·도메인·HTTPS·배포 파이프라인은 배포 담당자와 별도로 진행합니다.

## 이미지 업로드 사용 가이드

S3·CloudFront와 공통 이미지 업로드 기능은 구성·검증이 완료되어 있습니다.
게시글·갤러리 등 기능 담당자는 아래 설정과 공통 API/Service를 재사용하면 됩니다.
코드는 PR #23의 `feat/#22` 브랜치에 있으며, 머지 후에는 최신 `dev`에서 사용할 수 있습니다.

| 구분 | 제공하는 내용 | 담당 기능에서 연결할 내용 |
| --- | --- | --- |
| 인프라 | 개발 S3, CloudFront, EC2 Role 권한, S3 CORS | 기존 개발 리소스 재사용 |
| 공통 업로드 | 임시 업로드 URL, 실제 파일 검증, 완료 이미지 주소, 공통 응답 | 프론트에서 업로드 순서 호출 |
| 로그인 | 인증된 사용자·역할을 받는 연결 규약 및 테스트 | 인증 기능에서 사용자 정보 제공 |
| 게시글·갤러리 | 완료된 이미지의 `objectKey`·`imageUrl` 반환 | 자신의 데이터에 이미지 연결·저장 |

현재 로그인 API 자체는 별도 작업입니다. 인증 연결 전 HTTP 호출의 401은 S3 실패가 아닙니다.
백엔드 담당자는 공통 Service와 수동 AWS 통합 테스트를 지금도 사용할 수 있습니다.
프론트 담당자는 AWS CLI나 액세스 키 없이, 인증된 백엔드 API를 통해 업로드합니다.

### 1. 개발 리소스

| 항목 | 값 |
| --- | --- |
| 리전 | `ap-northeast-2` (서울) |
| 이미지 버킷 | `ieee-hongik-images-dev-d01` |
| 이미지 조회 기본 주소 | `https://d289tp4r6tlxj5.cloudfront.net` |
| 프론트 개발 배포 주소 | `https://dm3mb697l7lxs.cloudfront.net` |
| 임시 업로드 위치 | `images/pending/` |
| 검증 완료 위치 | `images/ready/` |

CloudFront는 `images/ready/*`만 공개합니다. `pending` 주소 접근이 차단되는 것은 정상입니다.
기본 제한은 JPEG/PNG/WebP 입력 5MiB, 한 변 8192px·총 1600만 픽셀, 최종 PNG 10MiB입니다.
최종 이미지는 정적 PNG이므로 원본 메타데이터·색상 프로필·애니메이션을 보존하지 않습니다.

### 2. 백엔드 로컬 설정

학회 AWS 프로젝트의 작업 권한과 AWS CLI v2가 필요합니다. 명령은 백엔드 저장소 루트에서 실행합니다.
자신의 PC에서 로그인한 뒤 [.env.s3.example](.env.s3.example)의 값을 실행 환경변수에 넣습니다.
예시 파일을 복사하는 것만으로 Spring Boot가 자동으로 읽지는 않습니다.

```powershell
aws login --profile ieee-dev --region ap-northeast-2
aws sts get-caller-identity --profile ieee-dev

$env:APP_S3_ENABLED = "true"
$env:AWS_PROFILE = "ieee-dev"
$env:AWS_REGION = "ap-northeast-2"
$env:APP_S3_BUCKET = "ieee-hongik-images-dev-d01"
$env:APP_IMAGE_BASE_URL = "https://d289tp4r6tlxj5.cloudfront.net"
$env:APP_UPLOAD_URL_TTL_SECONDS = "300"
$env:APP_IMAGE_CORS_ALLOWED_ORIGINS = "http://localhost:5173,http://127.0.0.1:5173,https://dm3mb697l7lxs.cloudfront.net"

.\gradlew.bat bootRun
```

확인한 계정 ID는 `015454941458`이어야 합니다. IntelliJ 실행 시에는
Run → Edit Configurations → Environment variables에 같은 값을 등록합니다.
위 명령은 PowerShell 예시입니다. macOS/Linux에서는 환경변수를 `export 이름=값`으로 지정하고 `./gradlew`를 사용합니다.
기존 DB 등 다른 환경변수는 유지합니다. S3를 사용하지 않을 때는 `APP_S3_ENABLED`를 생략하거나 false로 둡니다.

| 환경변수 | 의미 |
| --- | --- |
| `APP_S3_ENABLED` | S3 공통 기능 활성화. 기본 false |
| `AWS_PROFILE` | 로컬 로그인 프로필. EC2에서는 설정하지 않음 |
| `AWS_REGION` | S3 리전. 기본 서울 |
| `APP_S3_BUCKET` | 이미지 버킷명. 활성화 시 필수 |
| `APP_IMAGE_BASE_URL` | CloudFront 이미지 조회 기본 주소. 활성화 시 필수 |
| `APP_UPLOAD_URL_TTL_SECONDS` | 업로드 URL 유효시간(초). 기본 300, 1~3600 |
| `APP_IMAGE_CORS_ALLOWED_ORIGINS` | 이미지 API를 호출할 프론트 Origin. 쉼표로 구분하며 미설정 시 교차 출처 접근 미허용 |

### 3. 프론트 업로드 순서

`업로드 URL 요청 → S3에 파일 PUT → 완료 확인 요청 → 반환된 ready 키를 업무 데이터에 연결`

#### ① 업로드 URL 요청

`POST /api/v1/files/images/upload-url`

```json
{
  "contentType": "image/jpeg",
  "size": 124500
}
```

`contentType`과 `size`에는 선택한 파일의 `file.type`, `file.size`를 전달합니다.
공통 성공 응답의 `data`는 다음 구조입니다. 주소와 헤더 값은 실제 발급 응답을 사용합니다.

```json
{
  "success": true,
  "data": {
    "objectKey": "images/pending/123e4567-e89b-42d3-a456-426614174000.jpg",
    "uploadUrl": "https://S3_PRESIGNED_UPLOAD_URL",
    "method": "PUT",
    "requiredHeaders": {
      "Content-Type": ["image/jpeg"],
      "x-amz-meta-upload-owner": ["SERVER_SIGNED_VALUE"],
      "x-amz-meta-declared-size": ["124500"]
    },
    "expiresAt": "2026-12-03T12:05:00Z"
  },
  "error": null
}
```

#### ② S3로 파일 전송

반환된 `uploadUrl`로 원본 파일을 PUT하고, **모든 `requiredHeaders`를 그대로** 전달합니다.

신고한 `size`는 `Content-Length` 서명에 포함됩니다. 실제 파일 크기가 다르면 PUT 단계에서 거절됩니다. `Content-Length`와 `Host`는 브라우저가 자동으로 설정하므로 `requiredHeaders`에 포함하지 않으며, 프론트에서 직접 설정하지 않습니다.
파일은 FormData가 아닌 바이너리 본문으로 전송합니다.
S3 요청에는 백엔드의 Authorization 헤더나 쿠키를 붙이지 않습니다.

#### ③ 업로드 완료 확인

S3 PUT이 성공한 뒤, ①과 동일한 로그인 사용자로 요청합니다.

`POST /api/v1/files/images/complete`

```json
{
  "objectKey": "images/pending/123e4567-e89b-42d3-a456-426614174000.jpg"
}
```

백엔드는 소유자·실제 용량·포맷·해상도를 확인하고 픽셀을 새 PNG로 저장합니다.
성공 응답 예시:

```json
{
  "success": true,
  "data": {
    "objectKey": "images/ready/123e4567-e89b-42d3-a456-426614174000.png",
    "imageUrl": "https://d289tp4r6tlxj5.cloudfront.net/images/ready/123e4567-e89b-42d3-a456-426614174000.png",
    "status": "READY",
    "contentType": "image/png",
    "size": 82000,
    "width": 800,
    "height": 600
  },
  "error": null
}
```

같은 파일의 완료 요청을 반복해도 기존 ready 파일은 덮어쓰지 않습니다.
S3 PUT 성공만으로 이미지 등록이 끝난 것은 아니며, ③까지 성공해야 사용 가능한 이미지입니다.

#### 프론트 재사용 예시 (TypeScript)

`apiPost`는 팀의 백엔드 API 클라이언트를 연결하는 인자입니다.
백엔드 주소·인증·오류 처리를 담당하고, `ApiResponse.success`를 확인한 후 `data`를 반환하도록 구현합니다.
S3 전송에는 인증 헤더를 자동 추가하는 API 클라이언트 대신 일반 `fetch`를 사용합니다.

```typescript
type ApiPost = <T>(path: string, body: unknown) => Promise<T>

type UploadUrlData = {
  objectKey: string
  uploadUrl: string
  method: 'PUT'
  requiredHeaders: Record<string, string[]>
  expiresAt: string
}

type ReadyImage = {
  objectKey: string
  imageUrl: string
  status: 'READY'
  contentType: 'image/png'
  size: number
  width: number
  height: number
}

export async function uploadImage(file: File, apiPost: ApiPost): Promise<ReadyImage> {
  const issued = await apiPost<UploadUrlData>('/api/v1/files/images/upload-url', {
    contentType: file.type,
    size: file.size,
  })

  const headers = new Headers()
  for (const [name, values] of Object.entries(issued.requiredHeaders)) {
    for (const value of values) headers.append(name, value)
  }

  const uploaded = await fetch(issued.uploadUrl, {
    method: issued.method,
    headers,
    body: file,
    credentials: 'omit',
  })
  if (!uploaded.ok) throw new Error(`이미지 전송 실패 (${uploaded.status})`)

  return apiPost<ReadyImage>('/api/v1/files/images/complete', {
    objectKey: issued.objectKey,
  })
}
```

화면 표시는 완료 응답의 `imageUrl`로 하고, 게시글 등 저장 요청에는 완료된 `objectKey`를 연결합니다.
임시 `uploadUrl`이나 `images/pending/*` 키를 게시글 이미지로 저장하지 않습니다.

### 4. 백엔드 기능에서 공통 Service 재사용

기존 공통 API를 사용할 때는 이미지 업로드용 Controller를 다시 만들 필요가 없습니다.
자신의 업무 API 내부에서 호출할 때는 아래 Service를 주입합니다.

| 클래스 | 호출 방법 | 반환 |
| --- | --- | --- |
| `ImageUploadService` | `createUploadUrl(new ImageUploadUrlRequest(contentType, size), accountId)` | PUT URL·필수 헤더·pending 키 |
| `ImageCompletionService` | `complete(pendingObjectKey, accountId)` | 검증된 ready 키·조회 URL |

`accountId` 인자의 타입은 **String**입니다. 예를 들어 인증된 계정 ID가 Long이면 다음처럼 호출합니다.

```java
// uploads: 주입받은 ImageUploadService
// completion: 주입받은 ImageCompletionService
// authenticatedAccountId: 서버 인증 결과에서 얻은 Long 계정 ID
String ownerId = authenticatedAccountId.toString();

ImageUploadUrlResponse issued = uploads.createUploadUrl(
    new ImageUploadUrlRequest(contentType, fileSize), ownerId);

// 클라이언트가 S3 PUT을 끝낸 다음의 완료 요청에서 호출합니다.
ImageUploadCompleteResponse ready = completion.complete(pendingObjectKey, ownerId);
```

Service를 직접 호출하는 업무 API에서는 호출자가 업로드 권한을 검사해야 합니다.
계정 ID를 요청 본문이나 임의의 사용자 ID 헤더에서 받으면 안 됩니다.
완료된 파일의 게시글·갤러리 연결과 DB 저장은 해당 기능에서 처리하며,
저장 시에도 서버에서 파일 소유권을 확인해야 합니다. 클라이언트가 보낸 키·URL만 신뢰하지 않습니다.

### 5. 인증 기능 담당자의 연결 규약

이 부분은 S3 재설정이 아니라 로그인 기능과 공통 API를 연결하는 작업입니다.

- `request.getUserPrincipal().getName()`에 변경되지 않는 계정 ID 문자열 제공
- 관리자·기자단에 `ROLE_ADMIN`·`ROLE_REPORTER` 제공
- Spring Security의 Servlet 래퍼를 통한 `getUserPrincipal()`·`isUserInRole()` 연결
- SecurityFilterChain의 CORS 활성화 및 preflight 허용, 필터 단계 401·403 공통 응답 연결

표준 역할 매핑은 계약 테스트로 확인했습니다. 현재 Spring Security 의존성은 테스트에만 있습니다.
로그인 구현 전 미인증 호출은 401, 현재 정책상 일반 사용자의 업로드는 403입니다.
일반 회원의 프로필 사진 등에 사용하려면 해당 용도의 업로드 권한을 별도 정의합니다.

### 6. 프론트 주소가 달라질 때 CORS 수정

S3와 백엔드 API의 CORS는 서로 다른 설정입니다. 포트가 바뀌면 Origin도 달라집니다.

| 요청 | 수정 위치 |
| --- | --- |
| 프론트 → 백엔드의 URL 발급·완료 API | 백엔드 `APP_IMAGE_CORS_ALLOWED_ORIGINS` |
| 프론트 → S3 PUT | [deploy/s3/images-cors.dev.json](deploy/s3/images-cors.dev.json)의 `AllowedOrigins` |

Origin은 `http://localhost:5173`처럼 경로나 마지막 `/` 없이 입력합니다.
개발 환경에는 현재 localhost:5173, 127.0.0.1:5173, 프론트 개발 CloudFront가 등록되어 있습니다.
S3 설정을 바꿨다면 아래 명령으로 적용합니다.

```powershell
aws s3api put-bucket-cors --bucket ieee-hongik-images-dev-d01 --cors-configuration file://deploy/s3/images-cors.dev.json --profile ieee-dev --region ap-northeast-2
```

백엔드 API는 Authorization·Content-Type, S3는 응답의 세 가지 서명 헤더를 허용합니다.
현재 백엔드 CORS는 cross-origin 쿠키를 허용하지 않습니다. 쿠키 인증을 선택할 경우에는
인증 구현에서 신뢰 Origin·credentials·CSRF 정책을 함께 조정합니다.

### 7. 오류 확인

실패 응답은 `success=false`, `data=null`, `error.code`·`error.message` 형식입니다.

| 현상 | 확인할 부분 |
| --- | --- |
| API 401 `AUTHENTICATION_REQUIRED` | 로그인 연결 또는 로그인 상태. S3 설정 문제가 아님 |
| API 403 `UPLOAD_FORBIDDEN` | 관리자·기자단 역할 또는 동일 업로더 여부 |
| API 400 | 필수 항목·신고 용량·허용 MIME·pending 키 형식 |
| API 422 `INVALID_IMAGE` | 실제 파일 형식·크기·픽셀 제한, 손상된 파일 여부 |
| API 409 `UPLOAD_CONFLICT` | 업로드 중 파일 변경. 상태 확인 후 재시도 |
| API 503 `STORAGE_UNAVAILABLE` | 로컬 AWS 세션 만료, Role 권한, S3 통신 |
| S3 PUT 403 | URL 만료, 필수 헤더 누락·변경·중복. 새 URL로 재시도 |
| OPTIONS/CORS 오류 | 실제 프론트의 프로토콜·호스트·포트가 두 CORS 설정과 일치하는지 |
| pending의 CloudFront 403/404 | 검증 전 접근 차단이므로 정상 |
| ready의 CloudFront 403 | 파일 존재와 OAC 정책의 ready 경로 허용 확인 |

S3에 GetObject만 있고 ListBucket이 없으면, 없는 객체도 S3가 403을 반환하여 API에서 503으로 보일 수 있습니다.
인증이 만료되면 `aws login --profile ieee-dev --region ap-northeast-2`로 다시 로그인합니다.
Presigned URL과 토큰·자격증명은 로그·커밋·채팅에 올리지 않습니다.

### 8. 테스트 실행

일반 테스트는 AWS 로그인 없이 실행되며 실제 AWS 테스트는 제외됩니다.

```powershell
.\gradlew.bat test
```

실제 업로드를 확인하려면 2번의 로컬 환경변수·AWS 로그인을 설정한 다음 실행합니다.
로그인 API가 없어도 공통 Service를 직접 검증할 수 있습니다.

```powershell
$env:RUN_AWS_UPLOAD_TEST = "true"
try {
  .\gradlew.bat s3UploadIntegrationTest
} finally {
  Remove-Item Env:\RUN_AWS_UPLOAD_TEST -ErrorAction SilentlyContinue
}
```

테스트는 개발 버킷과 현재 이미지 CloudFront만 대상으로 하며, 작은 이미지를 직접 생성합니다.
실제 PUT·완료·CORS·CloudFront 조회·다른 사용자 거부·중복 완료를 확인한 뒤,
이 실행이 만든 정확한 pending/ready 키만 소유 표식을 확인하고 정리합니다.
테스트 실행 계정에는 GetObject·PutObject 외 정리용 DeleteObject가 필요하고,
버전 관리 사용 시 DeleteObjectVersion도 필요합니다. HeadBucket 확인 권한도 필요합니다.
정리 실패나 강제 종료로 파일이 남으면 출력된 해당 테스트 키만 확인해 정리합니다.
CloudFront 캐시는 S3 정리 후에도 TTL 동안 작은 테스트 이미지 사본을 보관할 수 있습니다.

기존 파일의 메타데이터 조회만 확인하는 선택적 테스트:

```powershell
$env:S3_TEST_OBJECT_KEY = "images/test/local-upload.jpg"
.\gradlew.bat s3IntegrationTest
```

위 파일이 실제로 존재해야 합니다. 전체 업로드 검증에는 `s3UploadIntegrationTest`를 사용합니다.

<details>
<summary>배포 및 검증 기록</summary>

EC2에서는 `AWS_PROFILE` 없이 기존 Role을 사용하고, S3 활성화·버킷·CloudFront·Origin 환경변수를 전달합니다.
기본 런타임 권한은 이미지 경로의 GetObject·PutObject이며, 완료 API 자체는 DeleteObject를 호출하지 않습니다.
개발 버킷은 비공개이고 CloudFront OAC의 GetObject 대상은 `images/ready/*`로 제한되어 있습니다.

2026-12-03 검증 결과:
- 일반 테스트 41개, 실제 AWS 업로드 통합 테스트 1개, 빌드·Spotless·GitHub CI 통과
- S3 CORS의 허용 Origin·필수 헤더 및 미허용 Origin 차단 확인
- EC2의 공식 AWS CLI 일회성 컨테이너에서 고정 키 없이 IEEE-ec2-role 인증 및 S3 읽기·쓰기 성공
- 테스트 객체·진단 컨테이너 정리 완료

당시 EC2에는 배포된 백엔드 앱이 없어 일회성 컨테이너로 검증했습니다.
현재 Java 앱을 실제 배포한 뒤의 동작 확인과는 구분하며, 앱 배포·재시작은 수행하지 않았습니다.
pending/미사용 파일 정리 주기와 업무 DB 연결은 사용하는 기능에서 별도 정책으로 관리합니다.

</details>
