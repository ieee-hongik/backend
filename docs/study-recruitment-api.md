# Study 모집 공개 조회 API 초안

## 범위
모집의 기본 저장 모델과 비로그인 목록·상세 조회만 제공한다. 관리자 쓰기·신청·과목·조 편성·참여 확정은 후속 작업이다.
PR #14가 아직 dev에 반영되지 않아 계정·학기 FK와 필터는 포함하지 않는다. 병합 후 공통 모델을 연결한다.
제목 200자·본문 일반 텍스트·게시 상태 및 아래 접수 상태는 개발 초안이며 확정 기획으로 간주하지 않는다.
본문은 일반 텍스트로 렌더링한다. HTML 직접 삽입을 허용하지 않는다.

## 저장 모델
`study_recruitment`: id, title, description, application_starts_at, application_ends_at,
status(DRAFT/PUBLISHED/CANCELLED), published_at, created_at, updated_at, version.
시각은 Java Instant로 다루고 JSON은 UTC ISO-8601이다. JPA 시각 저장도 UTC로 통일한다.
시작 < 종료, 제목 공백 금지 및 최대 200자를 검증한다. 공개 전에는 published_at이 NULL이다.
현재 공개 여부는 status=PUBLISHED AND published_at<=현재 시각이다.
초안·취소·공개 예정·존재하지 않는 ID는 동일한 404를 반환한다.
접수가 마감되어도 공개 모집은 계속 조회할 수 있다.

## API
| Method | 경로 | 파라미터 | 결과 |
| --- | --- | --- | --- |
| GET | /api/v1/studies/recruitments | page=0, size=10 | 공개 목록 |
| GET | /api/v1/studies/recruitments/{id} | 양수 id | 공개 상세 |

page는 0 이상 정수, size는 1~100이며 page×size는 2,147,483,647 이하여야 한다. publishedAt DESC, id DESC로 정렬한다.
목록은 data.items/page/size/totalElements/totalPages를 반환한다. 결과 없는 페이지는 200과 빈 items이다.
목록 항목: id, title, applicationStartsAt, applicationEndsAt, publishedAt, applicationStatus.
상세는 목록 항목에 description을 추가한다. 내부 게시 상태·버전·계정 정보는 반환하지 않는다.
`ApiResponse`의 success/data/error 공통 구조를 사용한다.

- UPCOMING: now < applicationStartsAt
- OPEN: applicationStartsAt <= now < applicationEndsAt
- CLOSED: applicationEndsAt <= now

위 표시용 상태는 신청 가능 자격이나 참여 제한 검사 결과를 의미하지 않는다.
유효하지 않은 범위는 400 INVALID_STUDY_QUERY, 숫자 변환 실패는 공통 400 BAD_REQUEST,
미공개·없는 모집은 404 STUDY_RECRUITMENT_NOT_FOUND이다.

## 개발·검증
Spring Data JPA를 추가했으며 기존 development의 ddl-auto:update로 로컬 테이블을 생성한다.
운영 스키마는 자동 변경하지 않는다. 운영 반영 전 #18의 Flyway 규칙에 맞는 마이그레이션이 필요하다.
쓰기 API·초기 샘플 데이터는 제공하지 않아 새 DB의 목록은 비어 있는 것이 정상이다.
H2 MySQL 모드의 실제 Repository+Service+MockMvc 통합 테스트로 공개 차단·기간 경계·정렬·페이지·오류를 검증한다.
테스트 전용 application-test는 H2와 create-drop을 사용한다. 실제 MySQL SQL/DDL 호환성 검증은 별도 필요하다.

## 미정
학기·과목 연결, 신청 후 공고 수정 정책, 취소 공고 공개 여부, 본문 에디터 형식은 후속 확인한다.
현재 취소 공고 비노출은 안전한 공개 범위를 위한 개발 초안이다.
