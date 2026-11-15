# REST API

현재 프로젝트는 도메인별 패키지 안에 Controller → Service → Repository를 배치한 계층형 아키텍처입니다.
기존 Thymeleaf 화면과 함께 `/api/**` JSON API를 제공합니다. DTO는 전송용 객체이며 아키텍처 이름이 아닙니다.
코드 주석의 MVP는 최소 기능 제품(Minimum Viable Product)을 의미하며 Model–View–Presenter 패턴을 뜻하지 않습니다.

## 인증

기존 웹과 동일한 세션 기반 인증을 사용합니다. 쿠키(`JSESSIONID`)를 유지해야 합니다.
로그인 성공/로그아웃은 `204`, 잘못된 로그인은 `401` JSON 응답입니다.
API 인증 실패는 로그인 화면으로 리다이렉트하지 않습니다.

1. `GET /api/auth/csrf` 호출로 세션 쿠키와 `{headerName, parameterName, token}`을 받습니다.
2. `POST /api/auth/login`에 `application/x-www-form-urlencoded` 형식의 `email`, `password`를 보내고, 반환된 `headerName` 헤더에 `token`을 넣습니다.
3. 로그인 후 CSRF 토큰이 갱신되므로 `GET /api/auth/csrf`를 다시 호출합니다.
4. 이후 POST 요청에는 갱신된 CSRF 헤더를 사용합니다. 업무 데이터는 `application/json`으로 보냅니다.
5. `POST /api/auth/logout`에도 CSRF 헤더가 필요합니다.

브라우저에서 같은 출처로 호출하는 예:

```javascript
async function csrf() {
  const response = await fetch('/api/auth/csrf', { credentials: 'same-origin' });
  if (!response.ok) throw new Error('CSRF 토큰 조회 실패');
  return response.json();
}

async function login(email, password) {
  const token = await csrf();
  const response = await fetch('/api/auth/login', {
    method: 'POST',
    credentials: 'same-origin',
    headers: { [token.headerName]: token.token },
    body: new URLSearchParams({ email, password })
  });
  if (!response.ok) throw new Error('로그인 실패');
  return csrf(); // 이후 변경 요청에 사용할 새 토큰
}

async function createRequest(token, itemId, quantity) {
  const response = await fetch('/api/requests', {
    method: 'POST',
    credentials: 'same-origin',
    headers: { 'Content-Type': 'application/json', [token.headerName]: token.token },
    body: JSON.stringify({ itemId, quantity })
  });
  const body = await response.json();
  if (!response.ok) throw new Error(body.message);
  return body;
}
```

## 엔드포인트

| 메서드 | 경로 | 설명 | 권한/성공 상태 |
|---|---|---|---|
| GET | `/api/auth/csrf` | CSRF 토큰 조회 | 공개, 200 |
| POST | `/api/auth/login` | 폼 형식 로그인 | 공개, 204 |
| POST | `/api/auth/logout` | 로그아웃 | 204 |
| GET | `/api/auth/me` | 로그인 사용자 조회 | 로그인, 200 |
| GET | `/api/items` | 전체 비품 조회 (`?activeOnly=true`로 활성 비품만 조회) | 로그인, 200 |
| GET | `/api/items/{id}` | 비품 상세 | 로그인, 200 |
| GET | `/api/items/{id}/histories` | 재고 이력 | 로그인, 200 |
| POST | `/api/items` | 비품 등록 | ADMIN, 201 + Location |
| POST | `/api/items/{id}/deactivation` | 비품 비활성화 | ADMIN, 204 |
| POST | `/api/items/{id}/inbounds` | 입고 | ADMIN, 204 |
| GET | `/api/requests` | 접근 가능한 요청 목록 | 로그인, 200 |
| GET | `/api/requests/{id}` | 접근 가능한 요청 상세 | 로그인, 200 |
| POST | `/api/requests` | 단일 품목 요청 생성 | 로그인, 201 + Location |
| POST | `/api/requests/{id}/approval` | 요청 승인 | ADMIN, 204 |
| POST | `/api/requests/{id}/rejection` | 요청 반려 | ADMIN, 204 |
| POST | `/api/requests/{id}/cancellation` | 본인 대기 요청 취소 | 요청자, 204 |

기존 서비스의 자기 요청 승인/반려 금지, 소유자 검증, 재고 처리 트랜잭션을 동일하게 적용합니다.

## JSON 요청 예시

비품 등록:

```json
{"name":"A4 용지","description":"복사용지","category":"사무용품","unitPrice":5000,"currentStock":100,"minimumStock":10}
```

입고:

```json
{"quantity":20}
```

비품 요청 생성:

```json
{"itemId":1,"quantity":2}
```

반려:

```json
{"rejectReason":"수량을 조정해 주세요."}
```

오류 응답은 `{ "code": "ITEM_NOT_FOUND", "message": "비품을 찾을 수 없습니다." }` 형식입니다.
입력 오류는 400, 미인증은 401, 권한/CSRF 오류는 403, 없는 데이터는 404, 동시 변경 충돌은 409입니다.
현재 목록 API는 페이지네이션 없이 배열을 반환합니다. 프런트엔드 분리와 JWT 인증은 추가하지 않았으며 기존 화면도 유지됩니다.
