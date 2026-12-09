package com.example.authserver.config

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.core.Authentication
import org.springframework.security.oauth2.core.AuthorizationGrantType
import org.springframework.security.oauth2.core.oidc.endpoint.OidcParameterNames
import org.springframework.security.oauth2.server.authorization.OAuth2TokenType
import org.springframework.security.oauth2.server.authorization.token.JwtEncodingContext
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenCustomizer

@Configuration
class TokenConfig {

	/**
	 * JWT를 서명하기 직전에 claim을 추가해요.
	 * - access token: 사용자 역할(roles) → Resource Server가 인가 판단에 사용
	 * - ID token: preferred_username → Client가 화면에 표시
	 */
	@Bean
	fun tokenCustomizer(): OAuth2TokenCustomizer<JwtEncodingContext> =
		OAuth2TokenCustomizer { context ->
			val principal = context.getPrincipal<Authentication>() ?: return@OAuth2TokenCustomizer

			if (context.tokenType == OAuth2TokenType.ACCESS_TOKEN &&
				context.authorizationGrantType != AuthorizationGrantType.CLIENT_CREDENTIALS
			) {
				val roles = principal.authorities
					.mapNotNull { it.authority }
					.filter { it.startsWith("ROLE_") }
					.map { it.removePrefix("ROLE_") }
				context.claims.claim("roles", roles)
			}

			if (context.tokenType.value == OidcParameterNames.ID_TOKEN) {
				context.claims.claim("preferred_username", principal.name)
			}
		}
}
