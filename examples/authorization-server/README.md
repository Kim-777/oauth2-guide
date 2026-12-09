# Spring Boot + Kotlin Authorization Server 예제

[OAuth 2.0 가이드](../../index.html)의 실습 편([spring.html](../../spring.html))에서 설명하는 예제 프로젝트예요.
Spring Security 7에 포함된 OAuth2 Authorization Server로 OAuth 2.1 / OIDC 서버를 띄워요.

| 항목 | 버전 |
|---|---|
| Spring Boot | 4.2.0 |
| Spring Security | 7.2.0 (Authorization Server 포함) |
| Kotlin | 2.4.21 |
| JDK | 21 |

## 실행

```bash
./gradlew bootRun      # http://localhost:9000
./gradlew test         # 통합 테스트 7개
```

## 미리 등록된 사용자와 client

| 사용자 | 비밀번호 | 역할 |
|---|---|---|
| `alice` | `password` | USER |
| `admin` | `password` | USER, ADMIN |

| client_id | 종류 | grant type | secret | redirect URI |
|---|---|---|---|---|
| `demo-web` | confidential | authorization_code, refresh_token | `demo-web-secret` | `http://127.0.0.1:8080/login/oauth2/code/demo-web` |
| `demo-spa` | public | authorization_code | 없음 (PKCE만) | `http://127.0.0.1:5173/callback` |
| `batch-server` | confidential | client_credentials | `batch-secret` | – |
| `demo-device` | confidential | device_code | `demo-device-secret` | – |

## 빠르게 확인하기

```bash
# discovery 문서
curl -s http://localhost:9000/.well-known/openid-configuration

# client credentials
curl -s -u batch-server:batch-secret \
  -d grant_type=client_credentials -d scope=reports.read \
  http://localhost:9000/oauth2/token
```

브라우저로 Authorization Code + PKCE 흐름을 따라가는 방법, device code, PAR, refresh token rotation, 폐기까지는 가이드의 "실행하고 확인하기" 장에 정리돼 있어요.

## 파일 구성

```
src/main/kotlin/com/example/authserver/
├── AuthorizationServerApplication.kt
└── config/
    ├── SecurityConfig.kt   # SecurityFilterChain 2개, 사용자, PasswordEncoder
    ├── ClientConfig.kt     # RegisteredClientRepository (client 4개)
    ├── JwkConfig.kt        # 서명 키(JWKSource), JwtDecoder
    └── TokenConfig.kt      # token claim 커스터마이징
src/main/resources/application.yml   # port, issuer
src/test/kotlin/.../AuthorizationServerTests.kt
```

> 이 예제는 학습용이에요. 사용자·client·token·서명 키가 모두 메모리에 있어서 재시작하면 사라져요.
> 운영 전에 바꿔야 할 것은 가이드의 "운영 전에 바꿀 것" 장을 참고하세요.
