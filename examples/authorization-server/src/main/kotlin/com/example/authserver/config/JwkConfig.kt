package com.example.authserver.config

import com.nimbusds.jose.jwk.JWKSet
import com.nimbusds.jose.jwk.RSAKey
import com.nimbusds.jose.jwk.source.ImmutableJWKSet
import com.nimbusds.jose.jwk.source.JWKSource
import com.nimbusds.jose.proc.SecurityContext
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.config.annotation.web.configuration.OAuth2AuthorizationServerConfiguration
import org.springframework.security.oauth2.jwt.JwtDecoder
import java.security.KeyPairGenerator
import java.security.interfaces.RSAPrivateKey
import java.security.interfaces.RSAPublicKey
import java.util.UUID

@Configuration
class JwkConfig {

	/**
	 * token 서명 키. private key로 서명하고, public key는 /oauth2/jwks로 공개돼요.
	 * 예제라서 서버가 뜰 때마다 새로 만들어요. → 재시작하면 이전 token은 검증에 실패해요.
	 * 운영에서는 KMS·Vault 등에 보관한 키를 읽어 오고, kid를 바꿔 가며 rotation 해요.
	 */
	@Bean
	fun jwkSource(): JWKSource<SecurityContext> = ImmutableJWKSet(JWKSet(generateRsaKey()))

	/** /userinfo 처럼 Authorization Server 자신이 access token을 검증할 때 써요. */
	@Bean
	fun jwtDecoder(jwkSource: JWKSource<SecurityContext>): JwtDecoder =
		OAuth2AuthorizationServerConfiguration.jwtDecoder(jwkSource)

	private fun generateRsaKey(): RSAKey {
		val keyPair = KeyPairGenerator.getInstance("RSA")
			.apply { initialize(2048) }
			.generateKeyPair()
		return RSAKey.Builder(keyPair.public as RSAPublicKey)
			.privateKey(keyPair.private as RSAPrivateKey)
			.keyID(UUID.randomUUID().toString())
			.build()
	}
}
