package com.example.authserver.config

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.core.annotation.Order
import org.springframework.http.MediaType
import org.springframework.security.config.Customizer
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.core.userdetails.User
import org.springframework.security.core.userdetails.UserDetailsService
import org.springframework.security.crypto.factory.PasswordEncoderFactories
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.security.provisioning.InMemoryUserDetailsManager
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint
import org.springframework.security.web.util.matcher.MediaTypeRequestMatcher

@Configuration
class SecurityConfig {

	/**
	 * ① OAuth2 / OIDC endpoint 전용 체인.
	 * /oauth2/authorize, /oauth2/token, /oauth2/jwks, /.well-known/... 같은 요청만 여기로 들어와요.
	 */
	@Bean
	@Order(1)
	fun authorizationServerSecurityFilterChain(http: HttpSecurity): SecurityFilterChain {
		http
			.oauth2AuthorizationServer { authorizationServer ->
				authorizationServer
					// OpenID Connect 1.0 (ID token, /userinfo, OIDC discovery)
					.oidc(Customizer.withDefaults())
					// Device Code grant (기본값은 꺼져 있어요)
					.deviceAuthorizationEndpoint(Customizer.withDefaults())
					.deviceVerificationEndpoint(Customizer.withDefaults())
					// PAR: 인가 요청 파라미터를 브라우저 대신 back channel로 먼저 보내기 (기본값은 꺼져 있어요)
					.pushedAuthorizationRequestEndpoint(Customizer.withDefaults())
				// 이 체인은 Authorization Server endpoint 요청에만 적용돼요.
				http.securityMatcher(authorizationServer.endpointsMatcher)
			}
			.authorizeHttpRequests { it.anyRequest().authenticated() }
			// 로그인 안 한 "브라우저"가 /oauth2/authorize에 오면 로그인 페이지로 보내요.
			// (Accept: */* 인 curl·API 요청은 redirect 대신 401을 받도록 ALL은 제외)
			.exceptionHandling {
				it.defaultAuthenticationEntryPointFor(
					LoginUrlAuthenticationEntryPoint("/login"),
					MediaTypeRequestMatcher(MediaType.TEXT_HTML).apply {
						setIgnoredMediaTypes(setOf(MediaType.ALL))
					},
				)
			}

		return http.build()
	}

	/**
	 * ② 나머지 전부: 사용자 로그인 화면(/login)과 그 밖의 페이지.
	 */
	@Bean
	@Order(2)
	fun defaultSecurityFilterChain(http: HttpSecurity): SecurityFilterChain {
		http
			.authorizeHttpRequests { it.anyRequest().authenticated() }
			.formLogin(Customizer.withDefaults())

		return http.build()
	}

	@Bean
	fun passwordEncoder(): PasswordEncoder = PasswordEncoderFactories.createDelegatingPasswordEncoder()

	/** 예제용 사용자. 실제로는 DB나 사내 IdP와 연결해요. */
	@Bean
	fun userDetailsService(passwordEncoder: PasswordEncoder): UserDetailsService =
		InMemoryUserDetailsManager(
			User.withUsername("alice")
				.password(passwordEncoder.encodeOrThrow("password"))
				.roles("USER")
				.build(),
			User.withUsername("admin")
				.password(passwordEncoder.encodeOrThrow("password"))
				.roles("USER", "ADMIN")
				.build(),
		)
}

/**
 * Spring Security 7은 JSpecify null 표기를 써서 Kotlin에서 encode()가 String?으로 보여요.
 * 예제 곳곳에서 쓰기 편하게 non-null로 바꿔 주는 확장 함수예요.
 */
fun PasswordEncoder.encodeOrThrow(rawPassword: String): String = checkNotNull(encode(rawPassword))
