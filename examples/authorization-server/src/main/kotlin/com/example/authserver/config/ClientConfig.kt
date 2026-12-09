package com.example.authserver.config

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.security.oauth2.core.AuthorizationGrantType
import org.springframework.security.oauth2.core.ClientAuthenticationMethod
import org.springframework.security.oauth2.core.oidc.OidcScopes
import org.springframework.security.oauth2.server.authorization.client.InMemoryRegisteredClientRepository
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository
import org.springframework.security.oauth2.server.authorization.settings.ClientSettings
import org.springframework.security.oauth2.server.authorization.settings.TokenSettings
import java.time.Duration
import java.util.UUID

@Configuration
class ClientConfig {

	@Bean
	fun registeredClientRepository(passwordEncoder: PasswordEncoder): RegisteredClientRepository =
		InMemoryRegisteredClientRepository(
			webClient(passwordEncoder),
			spaClient(),
			batchClient(passwordEncoder),
			deviceClient(passwordEncoder),
		)

	/** 서버에서 도는 웹앱: confidential client + 동의 화면 + refresh token rotation */
	private fun webClient(passwordEncoder: PasswordEncoder): RegisteredClient =
		RegisteredClient.withId(UUID.randomUUID().toString())
			.clientId("demo-web")
			.clientSecret(passwordEncoder.encodeOrThrow("demo-web-secret"))
			.clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
			.authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
			.authorizationGrantType(AuthorizationGrantType.REFRESH_TOKEN)
			.redirectUri("http://127.0.0.1:8080/login/oauth2/code/demo-web")
			.postLogoutRedirectUri("http://127.0.0.1:8080/")
			.scope(OidcScopes.OPENID)
			.scope(OidcScopes.PROFILE)
			.scope("calendar.read")
			.scope("calendar.write")
			.clientSettings(
				ClientSettings.builder()
					.requireProofKey(true) // confidential client라도 PKCE 필수
					.requireAuthorizationConsent(true) // 동의 화면 표시
					.build(),
			)
			.tokenSettings(
				TokenSettings.builder()
					.accessTokenTimeToLive(Duration.ofMinutes(10))
					.refreshTokenTimeToLive(Duration.ofDays(7))
					.reuseRefreshTokens(false) // refresh할 때마다 새 refresh token 발급 (rotation)
					.build(),
			)
			.build()

	/** 브라우저 SPA: public client. secret이 없고 PKCE로만 보호해요. */
	private fun spaClient(): RegisteredClient =
		RegisteredClient.withId(UUID.randomUUID().toString())
			.clientId("demo-spa")
			.clientAuthenticationMethod(ClientAuthenticationMethod.NONE)
			.authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
			.redirectUri("http://127.0.0.1:5173/callback")
			.scope(OidcScopes.OPENID)
			.scope("calendar.read")
			.clientSettings(
				ClientSettings.builder()
					.requireProofKey(true)
					.requireAuthorizationConsent(false)
					.build(),
			)
			.tokenSettings(
				TokenSettings.builder()
					.accessTokenTimeToLive(Duration.ofMinutes(5))
					.build(),
			)
			.build()

	/** 사용자 없이 도는 배치 서버: client credentials */
	private fun batchClient(passwordEncoder: PasswordEncoder): RegisteredClient =
		RegisteredClient.withId(UUID.randomUUID().toString())
			.clientId("batch-server")
			.clientSecret(passwordEncoder.encodeOrThrow("batch-secret"))
			.clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
			.authorizationGrantType(AuthorizationGrantType.CLIENT_CREDENTIALS)
			.scope("reports.read")
			.tokenSettings(
				TokenSettings.builder()
					.accessTokenTimeToLive(Duration.ofMinutes(5))
					.build(),
			)
			.build()

	/**
	 * 키보드 입력이 불편한 TV·CLI: device code.
	 * 실제 기기 앱은 보통 public client지만, Spring Authorization Server는 device endpoint에서
	 * public client 인증(secret 없음)을 기본 제공하지 않아요. 예제를 단순하게 하려고 secret을 붙였어요.
	 * public client로 하려면 AuthenticationConverter/Provider를 직접 추가해야 해요.
	 */
	private fun deviceClient(passwordEncoder: PasswordEncoder): RegisteredClient =
		RegisteredClient.withId(UUID.randomUUID().toString())
			.clientId("demo-device")
			.clientSecret(passwordEncoder.encodeOrThrow("demo-device-secret"))
			.clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
			.authorizationGrantType(AuthorizationGrantType.DEVICE_CODE)
			.scope("calendar.read")
			.clientSettings(
				ClientSettings.builder()
					.requireAuthorizationConsent(true)
					.build(),
			)
			.build()
}
