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
- Spring Boot 기본 테스트 환경

기본 프로젝트 실행·테스트·빌드를 확인했습니다.
이미지 업로드 URL 발급·완료 검증 API와 S3 연결을 구성했습니다. 인증·공통 응답 연동 및 파일 DB 기록은 후속 작업입니다.

## 실행

저장소 루트에서 실행합니다.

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
- MySQL 연결 및 영속성 계층
- 공통 응답·예외 처리 — 오류 코드 원본 확인 후 구현
- 메일·Excel·PDF 관련 설정
- 검사 기준 합의에 따른 GitHub Actions CI

AWS·도메인·HTTPS·배포 파이프라인은 배포 담당자와 별도로 진행합니다.
## S3 연결 설정

AWS SDK for Java v2의 S3 및 signin 모듈을 사용합니다. 로컬 인증은 다음 명령으로 설정합니다.

```powershell
aws login --profile ieee-dev --region ap-northeast-2
```

`.env.s3.example`을 참고하여 IntelliJ 실행 환경변수 또는 실행할 터미널에 값을 설정합니다.
예시 파일은 자동으로 로드되지 않습니다. `APP_S3_ENABLED=true`일 때 S3Client와
S3Presigner가 등록되며 버킷명과 이미지 기본 주소가 필수입니다. 기본값은 비활성화이므로
S3를 사용하지 않는 개발 환경과 기존 테스트는 AWS 로그인 없이 실행할 수 있습니다.

- `AWS_PROFILE=ieee-dev`: 로컬에서만 지정
- `AWS_REGION=ap-northeast-2`
- `APP_S3_ENABLED=true`
- `APP_S3_BUCKET`: 환경별 이미지 버킷명
- `APP_IMAGE_BASE_URL`: 환경별 CloudFront HTTPS 주소
- `APP_UPLOAD_URL_TTL_SECONDS=300`: URL 유효시간(초), 1~3600

배포 환경에서는 `AWS_PROFILE`을 지정하지 않고 EC2 IAM 역할을 사용합니다.
자격증명은 DefaultCredentialsProvider가 탐색하며 코드에 액세스 키를 저장하지 않습니다.
로그인이 만료되면 동일 프로필로 다시 로그인합니다.

애플리케이션 시작 성공만으로 AWS 접근 성공을 보장하지 않습니다. 실제 조회 및 업로드 검증은 아래 절차를 따릅니다.

### 실제 S3 연결 확인 (수동 실행)

일반 `test`/`build`에서는 `aws-integration` 태그를 제외합니다.
아래 전용 작업만 실제 AWS에 접근하며, 지정한 기존 이미지의 메타데이터만 조회합니다.
파일을 생성하거나 삭제하지 않습니다. 로그인한 계정은 학회 계정이어야 합니다.

```powershell
$env:AWS_PROFILE = "ieee-dev"
$env:AWS_REGION = "ap-northeast-2"
$env:APP_S3_BUCKET = "ieee-hongik-images-dev-d01"
$env:APP_IMAGE_BASE_URL = "https://d289tp4r6tlxj5.cloudfront.net"
$env:S3_TEST_OBJECT_KEY = "images/test/local-upload.jpg"
.\gradlew.bat s3IntegrationTest
```

테스트는 Spring의 S3Config를 통해 생성된 S3Client를 사용하고 대상 버킷의 소유자가
학회 계정인지도 검사합니다. 성공은 해당 객체의 조회 권한을 검증하며, EC2 권한이나
업로드 API 구현까지 검증하지는 않습니다.

### 이미지 업로드와 완료 확인 API

`APP_S3_ENABLED=true`일 때 아래 API가 등록됩니다. 현재 dev에는 인증 구현이 없으므로
익명 HTTP 요청은 401입니다. Servlet Principal과 ADMIN/REPORTER 역할을 확인하며,
일반 사용자 요청은 403입니다. 로그인 Principal은 변경되지 않는 계정 식별값이어야 합니다.
클라이언트가 임의로 보낸 사용자 ID나 역할 헤더는 신뢰하지 않습니다.
공통 응답/예외 처리 PR 병합 후 팀 규칙에 맞춰 통합해야 합니다.

#### 1. 업로드 URL 요청

`POST /api/v1/files/images/upload-url`

```json
{"contentType":"image/jpeg","size":124500}
```

응답: `objectKey`, `uploadUrl`, `method`(PUT), `requiredHeaders`, `expiresAt`.
서버가 UUID 기반 `images/pending/{uuid}.{jpg|png|webp}` 키를 만들고,
로그인 사용자 식별값의 SHA-256 해시와 신고 크기를 서명된 S3 메타데이터에 묶습니다.
기존에 발급된 메타데이터 없는 URL/수동 업로드 파일은 완료 처리할 수 없습니다.

프론트는 응답의 **모든 requiredHeaders를 변경 없이** 포함해 uploadUrl로 바이너리를 PUT합니다.
FormData나 백엔드 Authorization 헤더는 S3에 전달하지 않습니다. URL을 로그에 남기지 않습니다.
브라우저 직접 업로드에는 실제 프론트 Origin과 requiredHeaders에 포함된 헤더
(`Content-Type`, `x-amz-meta-upload-owner`, `x-amz-meta-declared-size` 등)를 허용하는 S3 CORS가
필요합니다. 단순 Content-Type만 허용했던 초기 CORS 예시는 이 변경 이후 충분하지 않습니다.
프론트 주소가 정해진 후 실제 응답 헤더에 맞춰 설정합니다.

#### 2. 업로드 완료 확인

`POST /api/v1/files/images/complete`

```json
{"objectKey":"images/pending/서버가-발급한-UUID.jpg"}
```

같은 로그인 사용자로 요청해야 합니다. 성공 응답 예시:

```json
{
  "objectKey":"images/ready/서버가-발급한-UUID.png",
  "imageUrl":"https://CLOUDFRONT_DOMAIN/images/ready/서버가-발급한-UUID.png",
  "status":"READY",
  "contentType":"image/png",
  "size":82000,
  "width":800,
  "height":600
}
```

처리 순서:

1. pending 키 형식, S3 메타데이터의 업로더와 신고 용량 확인
2. HeadObject의 실제 크기·Content-Type 확인
3. ETag 조건부 GetObject로 같은 파일 스냅샷 조회, 최대 5MiB+1까지만 읽고 스트림 중단
4. 실제 포맷과 선언 포맷 대조, 크기 일치 및 이미지 전체 디코딩 검증
5. 픽셀을 새 PNG로 인코딩해 부가 메타데이터·후행 데이터 제거
6. `images/ready/{uuid}.png`에 `If-None-Match: *`로 신규 저장, READY 결과 반환

초안 정책(팀 확인 필요): JPEG/PNG/WebP 입력 최대 5MiB, 한 변 최대 8192px,
총 1600만 픽셀, 정규화 PNG 최대 10MiB. 다중 프레임으로 식별된 이미지는 거부하고
공개 결과는 단일 정적 PNG로만 생성합니다. WebP 디코딩은 TwelveMonkeys ImageIO를 사용합니다.
정규화 결과는 원본의 메타데이터·애니메이션·색상 프로필을 보존하는 용도가 아닙니다.

동일 키를 반복/동시에 완료해도 이미 저장된 ready 파일은 덮어쓰지 않습니다.
기존 ready 파일이 같은 사용자·원본 키와 연결돼 있으면 그 결과를 반환합니다.
pending 파일은 재시도와 동시 요청을 위해 즉시 삭제하지 않습니다.
Presigned PUT은 만료 전 재사용 가능하지만 ready 키는 그 URL의 쓰기 대상이 아닙니다.

주요 오류: 잘못된 키/입력 400, 미인증 401, 권한/소유자 불일치 403, 파일 없음 404,
동시 변경 409, 실제 크기·포맷·디코딩 검증 실패 422, AWS 권한/통신 문제 503.
GetObject만 허용하고 ListBucket이 없는 역할에서는 없는 객체에 S3가 403을 반환할 수 있으므로
그 경우 API는 파일 없음과 권한 오류를 구분하지 못하고 503을 반환할 수 있습니다.

#### 공개 경로 설정 (외부 연동 전 필요)

CloudFront OAC용 S3 버킷 정책에서 `s3:GetObject`의 Resource를 아래 경로로 제한합니다.
다른 서비스/IAM 정책은 덮어쓰지 않고 기존 CloudFront SourceArn 조건을 유지합니다.

```text
arn:aws:s3:::ieee-hongik-images-dev-d01/images/ready/*
```

퍼블릭 액세스 차단은 유지합니다. 기존 버킷 전체 `/*` 허용은 pending 파일도 공개하므로
이 제한 적용 전에는 검증 전 파일의 비공개를 보장하지 않습니다. 이전에 캐시된 pending
파일이 있다면 해당 경로 캐시 무효화도 별도로 필요합니다. 이 코드 변경은 AWS 정책을 수정하지 않습니다.
백엔드 역할에는 `images/*`의 GetObject/PutObject가 필요합니다. 완료 기능은 DeleteObject를
호출하지 않습니다. pending/실패/미사용 파일의 수명 주기와 삭제는 별도 정책으로 정해야 합니다.

#### 검증 및 남은 연결

일반 `test`는 실제 AWS 호출 없이 유효 이미지·WebP 디코딩, 소유권, 크기·포맷 오류,
다운로드 상한, 변경 중 요청, 중복 완료 및 HTTP 권한 검사를 확인합니다.
`s3IntegrationTest`는 기존 테스트 이미지의 메타데이터 조회만 하는 수동 AWS 테스트이며,
완료 흐름의 실제 S3 쓰기·CloudFront 조회·EC2 컨테이너 검증을 대신하지 않습니다.

READY 상태와 소유 정보는 현재 S3 객체/메타데이터에 보관합니다. 파일 DB ID, 게시글 연결,
삭제 이력, 요청 횟수 제한 및 인증 통합은 후속 작업입니다. 게시글 저장 API에서도 ready 키와
소유자를 서버에서 확인해야 하며, 클라이언트가 보낸 imageUrl만 신뢰해서는 안 됩니다.

### 실제 AWS 업로드 전체 흐름 테스트 (개발 버킷 전용)

일반 test/build와 조회 전용 s3IntegrationTest에서는 실행되지 않습니다.
전용 s3UploadIntegrationTest 작업과 RUN_AWS_UPLOAD_TEST=true를 함께 지정해야 실행됩니다.
대상은 ieee-hongik-images-dev-d01, 서울 리전, 현재 개발 CloudFront로 제한하며
HeadBucket의 expectedBucketOwner로 학회 계정 소유 여부를 먼저 확인합니다.

```powershell
aws login --profile ieee-dev --region ap-northeast-2
$env:AWS_PROFILE = "ieee-dev"
$env:AWS_REGION = "ap-northeast-2"
$env:APP_S3_BUCKET = "ieee-hongik-images-dev-d01"
$env:APP_IMAGE_BASE_URL = "https://d289tp4r6tlxj5.cloudfront.net"
$env:RUN_AWS_UPLOAD_TEST = "true"
.\gradlew.bat s3UploadIntegrationTest
Remove-Item Env:\RUN_AWS_UPLOAD_TEST
```

검증 항목:
- 테스트가 만든 작은 PNG를 실제 발급 URL과 requiredHeaders로 PUT
- 다른 사용자의 완료 요청 403, 실제 검증 후 READY 저장
- 동일 완료 요청 반복 시 결과·ETag 유지
- 실제 존재하는 pending 이미지의 익명 CloudFront 접근 차단
- ready 이미지 CloudFront 200, PNG 픽셀·크기·S3 원본 바이트 일치

테스트는 인증 API를 우회하는 운영 기능을 만들지 않고 Spring Service를 직접 호출합니다.
로그인/권한 매핑, 브라우저 CORS, EC2 컨테이너 실행까지 검증하는 테스트는 아닙니다.
배포와 OAC 정책 반영이 완료된 뒤 실행합니다. CloudFront pending 차단이 실패하면
S3 버킷 정책의 Resource가 images/ready/*로 제한됐는지 확인합니다.

테스트는 실제 AWS 요청과 작은 공개용 테스트 이미지를 생성합니다.
finally에서 이 실행이 발급받은 정확한 두 키만 소유자 메타데이터를 확인하고 삭제합니다.
S3 prefix 전체 삭제나 기존 데이터 삭제는 하지 않습니다. 버전 관리가 켜져 있으면
확인한 정확한 객체 버전을 삭제합니다. 정리 실패는 테스트 실패로 보고하며, 이때 출력된
정확한 테스트 키만 확인해 정리합니다. 프로세스 강제 종료 시에는 finally가 보장되지 않습니다.
CloudFront 캐시는 S3 정리 후에도 TTL 동안 작은 테스트 이미지 사본을 보관할 수 있습니다.

테스트 자격증명에는 HeadBucket에 필요한 버킷 확인 권한과 images/*의 GetObject/PutObject,
테스트 정리용 DeleteObject가 필요합니다. 버전 관리 버킷에서는 DeleteObjectVersion도
필요합니다. 이 정리 권한은 로컬 테스트용이며 현재 운영 완료 API 자체는 삭제를 호출하지 않습니다.
운영 버킷이나 다른 CloudFront 주소로 테스트를 돌리려면 보호 조건을 임의로 제거하지 말고
환경별 테스트 정책을 먼저 정합니다. 기존 aws login 세션이 만료되면 재로그인이 필요합니다.

검증 기록 (2026-12-02): 개발 버킷에서 s3UploadIntegrationTest 1건 통과,
일반 테스트 25건 통과, Spotless 및 diff 검사 통과. 실제 PUT에서 발견된 Content-Type의
대소문자 중복 전송 문제도 수정하고 회귀 검사를 추가했습니다. 테스트가 생성한 pending/ready
두 객체의 정리도 성공했습니다. EC2 컨테이너와 브라우저 CORS는 이 검증에 포함하지 않습니다.
