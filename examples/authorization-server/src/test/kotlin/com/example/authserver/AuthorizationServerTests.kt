package com.example.authserver

import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.http.HttpHeaders
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import org.springframework.web.util.UriComponentsBuilder
import java.security.MessageDigest
import java.util.Base64
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

@SpringBootTest
@AutoConfigureMockMvc
class AuthorizationServerTests(@Autowired private val mockMvc: MockMvc) {

	@Test
	fun `discovery 문서에 issuer와 endpoint 주소가 있다`() {
		mockMvc.get("/.well-known/openid-configuration").andExpect {
			status { isOk() }
			jsonPath("$.issuer") { value("http://localhost:9000") }
			jsonPath("$.token_endpoint") { value("http://localhost:9000/oauth2/token") }
			jsonPath("$.jwks_uri") { value("http://localhost:9000/oauth2/jwks") }
			jsonPath("$.code_challenge_methods_supported[0]") { value("S256") }
		}
	}

	@Test
	fun `client credentials로 access token을 받는다 - refresh token은 없다`() {
		mockMvc.post("/oauth2/token") {
			with(httpBasic("batch-server", "batch-secret"))
			param("grant_type", "client_credentials")
			param("scope", "reports.read")
		}.andExpect {
			status { isOk() }
			jsonPath("$.access_token") { exists() }
			jsonPath("$.token_type") { value("Bearer") }
			jsonPath("$.scope") { value("reports.read") }
			jsonPath("$.refresh_token") { doesNotExist() }
		}
	}

	@Test
	fun `secret이 틀리면 invalid_client`() {
		mockMvc.post("/oauth2/token") {
			with(httpBasic("batch-server", "wrong-secret"))
			param("grant_type", "client_credentials")
		}.andExpect {
			status { isUnauthorized() }
			jsonPath("$.error") { value("invalid_client") }
		}
	}

	@Test
	fun `등록되지 않은 scope는 invalid_scope`() {
		mockMvc.post("/oauth2/token") {
			with(httpBasic("batch-server", "batch-secret"))
			param("grant_type", "client_credentials")
			param("scope", "admin")
		}.andExpect {
			status { isBadRequest() }
			jsonPath("$.error") { value("invalid_scope") }
		}
	}

	// GET /oauth2/authorize는 query string에서 파라미터를 읽어요. 그래서 param()이 아니라 queryParam()을 써요.

	@Test
	fun `authorization code + PKCE - code_verifier가 맞아야 token을 준다`() {
		val verifier = "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"
		val redirectUri = "http://127.0.0.1:5173/callback"

		// ① 로그인한 alice가 authorize endpoint에 접근 → 동의가 필요 없는 client라 바로 redirect
		val location = mockMvc.get("/oauth2/authorize") {
			with(user("alice").roles("USER"))
			queryParam("response_type", "code")
			queryParam("client_id", "demo-spa")
			queryParam("redirect_uri", redirectUri)
			queryParam("scope", "calendar.read") // openid를 빼서 ID token 없이 PKCE만 확인
			queryParam("state", "xyz")
			queryParam("code_challenge", s256(verifier))
			queryParam("code_challenge_method", "S256")
		}.andExpect {
			status { is3xxRedirection() }
		}.andReturn().response.getHeader(HttpHeaders.LOCATION)

		val query = UriComponentsBuilder.fromUriString(assertNotNull(location)).build().queryParams
		assertEquals("xyz", query.getFirst("state")) // state는 그대로 돌아와야 해요
		val code = assertNotNull(query.getFirst("code"))

		// ② code_verifier가 틀리면 실패
		mockMvc.post("/oauth2/token") {
			param("grant_type", "authorization_code")
			param("client_id", "demo-spa")
			param("code", code)
			param("redirect_uri", redirectUri)
			param("code_verifier", "this-is-not-the-original-verifier-0123456789")
		}.andExpect {
			status { isBadRequest() }
			jsonPath("$.error") { value("invalid_grant") }
		}

		// ③ 원래 code_verifier면 성공. public client라 refresh token은 없어요.
		mockMvc.post("/oauth2/token") {
			param("grant_type", "authorization_code")
			param("client_id", "demo-spa")
			param("code", code)
			param("redirect_uri", redirectUri)
			param("code_verifier", verifier)
		}.andExpect {
			status { isOk() }
			jsonPath("$.access_token") { exists() }
			jsonPath("$.scope") { value("calendar.read") }
			jsonPath("$.refresh_token") { doesNotExist() }
		}
	}

	@Test
	fun `PKCE 없이 오면 redirect URI로 invalid_request를 돌려준다`() {
		mockMvc.get("/oauth2/authorize") {
			with(user("alice").roles("USER"))
			queryParam("response_type", "code")
			queryParam("client_id", "demo-spa")
			queryParam("redirect_uri", "http://127.0.0.1:5173/callback")
			queryParam("scope", "openid")
			queryParam("state", "xyz")
		}.andExpect {
			status { is3xxRedirection() }
			header { string(HttpHeaders.LOCATION, org.hamcrest.Matchers.containsString("error=invalid_request")) }
		}
	}

	@Test
	fun `등록되지 않은 redirect URI면 redirect하지 않고 400`() {
		mockMvc.get("/oauth2/authorize") {
			with(user("alice").roles("USER"))
			queryParam("response_type", "code")
			queryParam("client_id", "demo-spa")
			queryParam("redirect_uri", "https://evil.example.com/callback")
			queryParam("scope", "openid")
			queryParam("code_challenge", s256("dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"))
			queryParam("code_challenge_method", "S256")
		}.andExpect {
			status { isBadRequest() }
		}
	}

	private fun s256(verifier: String): String =
		Base64.getUrlEncoder().withoutPadding().encodeToString(
			MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII)),
		)
}
