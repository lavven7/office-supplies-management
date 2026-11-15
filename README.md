# Office Supplies Management

JSON REST API도 제공합니다. 인증 절차와 엔드포인트는 [REST API 문서](docs/rest-api.md)를 참고하세요. 기존 Thymeleaf 화면은 계속 사용할 수 있습니다.

사내 비품의 재고와 요청·승인 업무를 관리하는 웹 애플리케이션입니다.

사용자는 필요한 비품을 요청하고 처리 상태를 확인할 수 있으며, 관리자는 요청 승인·반려와 재고 입고 및 비품 관리를 수행할 수 있습니다.

요청 승인 과정에서 **요청 상태 변경·재고 차감·출고 이력 저장을 하나의 트랜잭션으로 처리**하고, 역할별 권한과 요청 소유자 검증으로 업무 규칙을 적용했습니다.

## Live Demo

- 서비스: [Office Supplies Management](https://officesupplies.duckdns.org)
- HTTPS 적용 완료
- 테스트 목적의 데모 서비스이므로 실제 개인정보를 입력하지 마세요.

### 데모 계정

| 권한 | 이메일 | 비밀번호 |
|---|---|---|
| 관리자 | `admin1@office.local` | `OfficeDemoAdmin1&` |
| 사용자 | `user1@office.local` | `OfficeDemoUser1&` |

> 공개 데모 계정은 기능 체험을 위한 계정입니다.  
> 데모 데이터는 다른 방문자의 테스트로 변경될 수 있습니다.  
> 다른 방문자를 위해 기존 데이터를 과도하게 변경하거나 비활성화하지 말아 주세요.

### 체험 순서

1. 사용자 계정으로 로그인하여 비품 요청을 생성합니다.
2. 관리자 계정으로 로그인하여 해당 요청을 승인하거나 반려합니다.
3. 승인한 비품의 상세 화면에서 재고 수량과 출고 이력을 확인합니다.

## 주요 기능

| 영역 | 주요 기능 |
|---|---|
| 인증 및 권한 | 이메일 로그인, BCrypt 비밀번호 해싱, `ADMIN`·`USER` 역할별 접근 제어 |
| 비품 관리 | 목록·상세 조회, 관리자 비품 등록 및 비활성화, 최소 재고 기준 부족 상태 확인 |
| 재고 관리 | 관리자 입고, 요청 승인 시 재고 차감, 입고·출고 전후 수량 및 처리자 기록 |
| 비품 요청 | 요청 생성, 승인·반려, 반려 사유 입력, 본인의 대기 요청 취소 |
| 요청 접근 제어 | 일반 사용자는 본인 요청만 조회, 관리자 자기 요청 승인·반려 차단 |

## 핵심 구현

### 요청 승인과 재고 변경의 원자성

요청 승인 시 다음 변경 사항을 `@Transactional`로 하나의 트랜잭션 안에서 처리합니다.

- 요청 상태를 `APPROVED`로 변경하고 승인자·승인 시각 기록
- 요청 상세 품목별 재고 차감
- `OUTBOUND` 재고 이력에 출고 수량·변경 전후 재고·처리자 기록

승인 과정에서는 자기 요청 승인 여부와 요청 상태를 검증하고, 재고 차감 시 보유 수량이 충분한지 확인합니다.

재고 부족 등의 예외가 발생하면 승인 과정의 변경 사항을 모두 롤백합니다. 이를 통해 요청만 승인되거나, 재고만 차감되거나, 출고 이력이 누락되는 상황을 방지합니다.

### 도메인 규칙과 서비스 흐름 분리

수량 검증, 재고 증가·차감, 요청 상태 전이 등의 규칙은 엔티티 메서드에서 처리합니다.

서비스 계층은 엔티티 조회, 요청자 검증, 재고 이력 저장 및 트랜잭션 범위를 담당합니다. 도메인 규칙은 단위 테스트로, 서비스와 데이터베이스의 연동 흐름은 통합 테스트로 검증합니다.

### 역할과 요청 소유자에 따른 접근 제어

Spring Security로 관리자 기능에 대한 역할별 접근을 제한합니다.

요청 조회·취소 시에는 서비스 계층에서 요청 소유자를 추가로 검증합니다. 일반 사용자는 본인의 요청만 조회할 수 있고, 본인의 `REQUESTED` 상태 요청만 취소할 수 있습니다.

관리자도 자신의 요청을 승인하거나 반려할 수 없도록 검증합니다.

## 핵심 비즈니스 규칙

- 승인 가능한 요청은 `REQUESTED` 상태여야 합니다.
- 요청자는 자신의 요청을 직접 승인하거나 반려할 수 없습니다.
- 요청자는 본인의 `REQUESTED` 상태 요청만 취소할 수 있습니다.
- 승인된 요청 수량만큼 비품 재고가 차감됩니다.
- 현재 재고보다 많은 수량은 승인할 수 없습니다.
- 승인·반려·취소된 요청은 다시 처리할 수 없습니다.
- 비활성화된 비품은 새 요청 대상으로 사용할 수 없습니다.
- 재고 변경은 입고·출고 이력으로 기록됩니다.

## 기술 스택

<p>
  <img src="https://img.shields.io/badge/Java-21-007396?style=flat-square&logo=openjdk&logoColor=white" alt="Java 21">
  <img src="https://img.shields.io/badge/Spring_Boot-3.5-6DB33F?style=flat-square&logo=springboot&logoColor=white" alt="Spring Boot">
  <img src="https://img.shields.io/badge/Spring_Security-6DB33F?style=flat-square&logo=springsecurity&logoColor=white" alt="Spring Security">
  <img src="https://img.shields.io/badge/JPA-Hibernate-59666C?style=flat-square&logo=hibernate&logoColor=white" alt="JPA Hibernate">
  <img src="https://img.shields.io/badge/Thymeleaf-005F0F?style=flat-square&logo=thymeleaf&logoColor=white" alt="Thymeleaf">
</p>

<p>
  <img src="https://img.shields.io/badge/MySQL-8.0-4479A1?style=flat-square&logo=mysql&logoColor=white" alt="MySQL">
  <img src="https://img.shields.io/badge/Gradle-02303A?style=flat-square&logo=gradle&logoColor=white" alt="Gradle">
  <img src="https://img.shields.io/badge/JUnit_5-25A162?style=flat-square&logo=junit5&logoColor=white" alt="JUnit 5">
  <img src="https://img.shields.io/badge/AWS-EC2_%7C_RDS-232F3E?style=flat-square&logo=amazonwebservices&logoColor=white" alt="AWS">
  <img src="https://img.shields.io/badge/Nginx-009639?style=flat-square&logo=nginx&logoColor=white" alt="Nginx">
</p>

| 영역 | 기술 |
|---|---|
| Language | Java 21 |
| Backend | Spring Boot 3.5, Spring MVC |
| Security | Spring Security 6, BCrypt |
| ORM | Spring Data JPA, Hibernate |
| View | Thymeleaf, HTML, CSS |
| Database | MySQL 8, H2 Test Database |
| Test | JUnit 5, AssertJ, Spring Boot Test |
| Build | Gradle |
| Infrastructure | AWS EC2, Amazon RDS |
| Web Server | Nginx |
| HTTPS | Let's Encrypt, Certbot |
| Domain | DuckDNS |
| Process | systemd |

## 시스템 구성

```mermaid
flowchart LR
    Client["사용자 브라우저"]
    DNS["DuckDNS<br/>도메인 조회"]
    RDS[("Amazon RDS<br/>MySQL")]

    subgraph EC2["AWS EC2"]
        Nginx["Nginx<br/>HTTPS / Reverse Proxy"]
        App["Spring Boot<br/>127.0.0.1:8080"]
    end

    Client -.->|DNS 조회| DNS
    Client -->|HTTPS| Nginx
    Nginx -->|HTTP| App
    App -->|JDBC| RDS
```

- DuckDNS를 통해 서비스 도메인을 EC2의 공인 IP로 연결합니다.
- 브라우저의 HTTPS 요청은 Nginx가 받아 Spring Boot 애플리케이션으로 전달합니다.
- Spring Boot는 EC2 내부의 `127.0.0.1:8080`에서만 동작하며 8080 포트를 외부에 공개하지 않습니다.
- 웹 서비스는 80·443 포트를 공개하고, SSH 접근은 관리자 IP로 제한합니다.
- RDS 접근은 애플리케이션 서버의 보안 그룹으로 제한합니다.
- 운영 DB 접속 정보는 서버 환경변수로 관리합니다.
- systemd로 애플리케이션 프로세스를 관리합니다.

## ERD

```mermaid
erDiagram
    USERS ||--o{ ITEM_REQUESTS : requests
    USERS |o--o{ ITEM_REQUESTS : approves
    USERS ||--o{ INVENTORY_HISTORIES : creates
    ITEM_REQUESTS ||--|{ ITEM_REQUEST_DETAILS : contains
    ITEMS ||--o{ ITEM_REQUEST_DETAILS : requested
    ITEMS ||--o{ INVENTORY_HISTORIES : records

    USERS {
        bigint id PK
        varchar employee_number UK
        varchar name
        varchar email UK
        varchar password
        varchar department
        varchar position
        enum role
    }

    ITEMS {
        bigint id PK
        varchar name
        text description
        varchar category
        decimal unit_price
        int current_stock
        int minimum_stock
        boolean active
    }

    ITEM_REQUESTS {
        bigint id PK
        bigint requester_id FK
        bigint approver_id FK
        enum status
        datetime approval_date
        varchar reject_reason
    }

    ITEM_REQUEST_DETAILS {
        bigint id PK
        bigint item_request_id FK
        bigint item_id FK
        int quantity
    }

    INVENTORY_HISTORIES {
        bigint id PK
        bigint item_id FK
        bigint created_by FK
        enum history_type
        int quantity
        int before_stock
        int after_stock
    }
```

- 요청과 요청 상세를 분리하여 하나의 요청에 여러 품목을 연결할 수 있도록 구성했습니다. 현재 요청 생성 화면은 단일 품목 요청을 지원합니다.
- 대기 중이거나 취소된 요청은 승인자가 없을 수 있습니다.
- 재고 이력에는 변경 전후 수량과 처리자를 기록하여 입고·출고 내역을 추적합니다.

## 테스트

도메인 단위 테스트로 수량·재고·상태 전이 규칙을 검증하고, H2 기반 서비스 통합 테스트로 요청 승인·취소 및 재고 입고 흐름을 검증합니다.

### 도메인 단위 테스트

- 비품 재고 증가·차감
- 0 이하 수량 방지
- 보유 재고 초과 차감 방지
- 최소 재고 판정
- 요청 상태 전이
- 자기 요청 승인 방지

### 서비스 통합 테스트

| 대상 | 검증 내용 |
|---|---|
| 요청 승인 | 승인 상태·승인자·승인 시각, 재고 차감, `OUTBOUND` 이력 및 변경 전후 재고 |
| 요청 취소 | 본인 대기 요청 취소, 타인의 요청 취소 차단 |
| 재고 입고 | 재고 증가, `INBOUND` 이력 및 변경 전후 재고·처리자 |

통합 테스트는 테스트 프로파일의 H2 데이터베이스를 사용합니다. 재고 부족과 출고 이력 저장 예외 발생 시 승인 변경이 남지 않는지 검증합니다. 같은 비품을 대상으로 한 두 요청의 동시 승인과 같은 요청의 중복 승인에서는 `@Version`을 적용해 한 작업만 성공하는지 확인합니다. REST API 통합 테스트는 세션 인증, CSRF, 권한 및 요청 소유자 검증, JSON 오류 응답을 확인합니다.

### 테스트 실행

```bash
./gradlew test
```

Windows:

```powershell
.\gradlew.bat test
```

## 로컬 실행 방법

### 1. 저장소 복제

```bash
git clone https://github.com/lavven7/office-supplies-management.git
cd office-supplies-management
```

### 2. MySQL 데이터베이스 준비

```sql
CREATE DATABASE office_supplies
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;
```

### 3. 환경변수 설정

실행 환경에 다음 환경변수를 설정합니다.

```text
DB_URL=jdbc:mysql://localhost:3306/office_supplies?serverTimezone=UTC&characterEncoding=UTF-8
DB_USERNAME=데이터베이스_사용자
DB_PASSWORD=데이터베이스_비밀번호
```

### 4. 애플리케이션 실행

Java 21이 설치된 환경에서 실행합니다.

```bash
./gradlew bootRun
```

Windows:

```powershell
.\gradlew.bat bootRun
```

브라우저에서 다음 주소로 접속합니다.

```text
http://localhost:8080
```

## 배포 과정에서 해결한 문제

### 운영 DB 연결 실패

애플리케이션 실행 환경에 JDBC URL이 올바르게 전달되지 않아 Hibernate가 Dialect를 결정하지 못하는 문제가 발생했습니다.

운영 설정을 `application-prod.properties`로 분리하고, DB URL·사용자명·비밀번호를 환경변수로 외부화했습니다. systemd의 `EnvironmentFile`을 통해 애플리케이션에 운영 환경변수를 전달하도록 구성했습니다.

### Nginx 502 Bad Gateway

Nginx는 실행 중이었지만 Spring Boot 서비스가 RDS 인증 실패로 종료되어 8080 포트에 연결할 수 없었습니다.

`systemctl status`와 `journalctl`로 애플리케이션 로그를 확인하여 RDS 인증 실패를 찾았습니다. 접속 정보를 수정한 뒤 Spring Boot가 `127.0.0.1:8080`에서 정상 실행되는지 확인하고, Nginx 리버스 프록시 연결을 검증했습니다.

### 배포 보안 구성

- EC2의 8080 포트 외부 공개 제거
- SSH 접근을 관리자 IP로 제한
- 웹 서비스의 HTTP·HTTPS 포트 공개
- RDS 접근을 EC2의 애플리케이션 보안 그룹으로 제한
- Let's Encrypt 인증서 적용 및 자동 갱신 설정
- 실제 비밀정보를 Git에서 제외하고 환경변수로 관리

## 향후 개선 사항

- **MySQL 통합 테스트 추가**: 운영과 같은 DB 엔진에서 승인 롤백과 동시성 동작 검증
- **요청 목록 조회 개선**: 검색·상태 필터·페이징 적용
- **배포 및 스키마 관리 자동화**: Flyway 기반 DB 마이그레이션과 GitHub Actions 기반 빌드·테스트 자동화

## 화면

### 로그인

<p align="center">
  <img src="docs/images/01-login.png" alt="로그인 화면" width="800">
</p>

### 비품 요청 작성

<p align="center">
  <img src="docs/images/02-request-form.png" alt="비품 요청 작성 화면" width="800">
</p>

### 요청 생성 및 상태 확인

<p align="center">
  <img src="docs/images/03-request-list.png" alt="비품 요청 목록" width="800">
</p>

### 관리자 요청 승인·반려

<p align="center">
  <img src="docs/images/04-request-approval.png" alt="요청 승인 및 반려 화면" width="800">
</p>

### 비품 상세 및 재고 변경 이력

<p align="center">
  <img src="docs/images/05-item-detail.png" alt="비품 상세 및 재고 이력" width="800">
</p>
