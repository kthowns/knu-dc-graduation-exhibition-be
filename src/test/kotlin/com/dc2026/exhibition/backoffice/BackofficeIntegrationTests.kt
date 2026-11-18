package com.dc2026.exhibition.backoffice

import com.dc2026.exhibition.auth.domain.entity.User
import jakarta.persistence.EntityManager
import com.dc2026.exhibition.auth.domain.model.UserRole
import com.dc2026.exhibition.auth.infrastructure.jwt.JwtProvider
import com.dc2026.exhibition.auth.infrastructure.persistence.repository.UserJpaRepository
import com.dc2026.exhibition.common.model.AuthUser
import com.dc2026.exhibition.support.PostgreSqlTestConfiguration
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication
import org.springframework.mock.web.MockMultipartFile
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import java.nio.file.Files
import java.nio.file.Path
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.bean.override.mockito.MockitoBean
import software.amazon.awssdk.services.s3.S3Client
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get as mockGet
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate
import org.springframework.web.context.WebApplicationContext
import tools.jackson.databind.json.JsonMapper
import java.net.CookieManager
import java.net.CookiePolicy
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.util.UUID
import java.util.Base64
import java.time.Duration
import org.springframework.session.SessionRepository
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.security.core.context.SecurityContext
import kotlin.test.assertNull
import kotlin.test.assertNotEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("integration")
@Import(PostgreSqlTestConfiguration::class)
class BackofficeIntegrationTests {
    @MockitoBean
    private lateinit var s3Client: S3Client

    @Autowired private lateinit var users: UserJpaRepository
    @Autowired private lateinit var em: EntityManager
    @Autowired private lateinit var encoder: PasswordEncoder
    @Autowired private lateinit var jwt: JwtProvider
    @Autowired private lateinit var transactions: PlatformTransactionManager
    @Autowired private lateinit var context: WebApplicationContext
    @Autowired private lateinit var sessions: SessionRepository<*>
    @Autowired private lateinit var redis: StringRedisTemplate
    @Value("\${local.server.port}") private var port: Int = 0
    private lateinit var admin: User
    private val password = "backoffice-test-password"

    @BeforeEach
    fun createAdmin() {
        SecurityContextHolder.getContext().authentication = UsernamePasswordAuthenticationToken.authenticated(
            AuthUser(UUID.randomUUID(), UserRole.ADMIN), null, listOf(SimpleGrantedAuthority("ROLE_ADMIN"))
        )
        try {
            admin = TransactionTemplate(transactions).execute {
                users.saveAndFlush(User("admin-${UUID.randomUUID()}", requireNotNull(encoder.encode(password)),
                    UserRole.ADMIN, Instant.now().plusSeconds(86400)))
            }
        } finally {
            SecurityContextHolder.clearContext()
        }
    }

    @Test
    fun `DESIGNER logs in at shared page with linked active Designer and session expiration applies`() {
        val id = UUID.randomUUID()
        val name = "designer-${UUID.randomUUID()}"
        val secret = UUID.randomUUID().toString()
        val designerId = TransactionTemplate(transactions).execute {
            val designer = com.dc2026.exhibition.designer.domain.entity.Designer("login-$id", "intro",
                com.dc2026.exhibition.designer.domain.model.DesignerMajorType.VISUAL, "English Name")
            em.persist(designer)
            users.saveAndFlush(User(name, requireNotNull(encoder.encode(secret)), UserRole.DESIGNER,
                Instant.now().plusSeconds(86400), designer.id))
            designer.id!!
        }!!
        val client = client()
        val loginResponse = post(client, "/admin/login", mapOf("username" to name, "password" to secret,
            "_csrf" to csrf(get(client, "/admin/login"))))
        assertEquals(302, loginResponse.statusCode())
        assertTrue(loginResponse.headers().firstValue("Location").orElse("").endsWith("/admin"))
        val dashboard = get(client, "/admin")
        assertEquals(200, dashboard.statusCode())
        assertTrue(dashboard.body().contains("DESIGNER"))
        assertTrue(!dashboard.body().contains("/admin/users"))
        assertTrue(Regex("<dt>디자이너 수</dt>\\s*<dd>1</dd>").containsMatchIn(dashboard.body()))
        assertTrue(Regex("<dt>작품 수</dt>\\s*<dd>0</dd>").containsMatchIn(dashboard.body()))
        assertTrue(!dashboard.body().contains("디자이너 계정 수"))
        assertEquals(200, get(client, "/admin/designers/$designerId").statusCode())
        for (path in listOf("/api/my-docs", "/api/swagger-ui/index.html", "/api/swagger-ui/swagger-ui.css",
            "/api/swagger-ui/swagger-ui-bundle.js", "/api/swagger-ui/swagger-initializer.js",
            "/api/api-spec", "/api/api-spec/swagger-config", "/api/api-spec.yaml")) {
            assertEquals(403, get(client, path).statusCode(), path)
        }
        assertEquals(403, get(client, "/admin/users").statusCode())
        TransactionTemplate(transactions).execute {
            val accountId = em.createNativeQuery("select id from users where username = ?1", UUID::class.java)
                .setParameter(1, name).singleResult as UUID
            em.find(User::class.java, accountId).expiredAt = Instant.now().minusSeconds(1)
        }
        assertTrue(get(client, "/admin").headers().firstValue("Location").orElse("").endsWith("?expired"))
        assertEquals(200, get(client, "/api/v1/designers").statusCode())
    }

    @Test
    fun `expired admin cannot log in and expiration revokes an existing session`() {
        val client = client()
        login(client)
        TransactionTemplate(transactions).execute {
            em.find(User::class.java, admin.id!!).expiredAt = Instant.now().minusSeconds(1)
        }
        val expired = get(client, "/admin")
        assertEquals(302, expired.statusCode())
        assertTrue(expired.headers().firstValue("Location").orElse("").endsWith("/admin/login?expired"))
        assertEquals(302, get(client, "/admin/designers").statusCode())
        assertEquals(200, get(client, "/api/v1/designers").statusCode())
        val attempt = post(client, "/admin/login", mapOf("username" to admin.username,
            "password" to password, "_csrf" to csrf(get(client, "/admin/login"))))
        assertTrue(attempt.headers().firstValue("Location").orElse("").endsWith("/admin/login?error"))
    }

    @Test
    fun `login page renders CSRF token and anonymous management access redirects`() {
        val client = client()
        val loginPage = get(client, "/admin/login")
        assertEquals(200, loginPage.statusCode())
        assertTrue(loginPage.body().contains("백오피스 로그인"))
        csrf(loginPage)
        for (path in listOf("/admin", "/admin/designers", "/admin/projects",
            "/admin/professors", "/admin/guestbooks", "/admin/committee-teams")) {
            val response = get(client, path)
            assertEquals(302, response.statusCode(), path)
            assertTrue(response.headers().firstValue("Location").orElse("").endsWith("/admin/login"))
        }
        assertEquals(200, get(client, "/admin/assets/admin.css").statusCode())
    }

    @Test
    fun `admin session can render every management page and logout`() {
        val client = client()
        login(client)
        val dashboard = get(client, "/admin")
        assertEquals(200, dashboard.statusCode())
        assertTrue(dashboard.body().contains("운영 대시보드"))
        assertTrue(dashboard.body().contains("/admin/users"))
        assertTrue(!dashboard.body().contains("/admin/hashtags"))
        for (label in listOf("디자이너 수", "작품 수", "교수 수", "방명록 수", "팀 수", "팀원 수", "디자이너 계정 수")) {
            assertTrue(Regex("<dt>$label</dt>\\s*<dd>[0-9,]+</dd>").containsMatchIn(dashboard.body()), label)
        }
        for (path in listOf("designers", "projects", "professors", "guestbooks", "committee-teams")) {
            val response = get(client, "/admin/$path")
            assertEquals(200, response.statusCode(), path)
            val expected = when (path) {
                "designers" -> "디자이너 등록"
                "projects" -> "작품 등록"
                "guestbooks" -> "삭제된 글을 포함"
                "committee-teams" -> "팀 등록"
                "professors" -> "교수 등록"
                else -> error("Unknown management page: $path")
            }
            assertTrue(response.body().contains(expected), path)
        }
        val logout = post(client, "/admin/logout", mapOf("_csrf" to csrf(dashboard)))
        assertEquals(302, logout.statusCode())
        assertEquals(302, get(client, "/admin").statusCode())
    }

    @Test
    fun `wrong password and deleted account cannot authenticate`() {
        val client = client()
        val wrongPassword = post(client, "/admin/login", mapOf(
            "username" to admin.username, "password" to "wrong", "_csrf" to csrf(get(client, "/admin/login"))
        ))
        assertEquals(302, wrongPassword.statusCode())
        assertTrue(wrongPassword.headers().firstValue("Location").orElse("").endsWith("/admin/login?error"))
        assertEquals(302, get(client, "/admin").statusCode())
        TransactionTemplate(transactions).execute {
            em.find(User::class.java, admin.id!!).delete(UUID.randomUUID())
        }
        val deleted = post(client, "/admin/login", mapOf(
            "username" to admin.username, "password" to password, "_csrf" to csrf(get(client, "/admin/login"))
        ))
        assertTrue(deleted.headers().firstValue("Location").orElse("").endsWith("/admin/login?error"))
    }

    @Test
    fun `login and logout require CSRF tokens`() {
        val client = client()
        assertEquals(403, post(client, "/admin/login", mapOf("username" to admin.username, "password" to password)).statusCode())
        login(client)
        assertEquals(403, post(client, "/admin/logout", emptyMap()).statusCode())
        assertEquals(200, get(client, "/admin").statusCode())
    }

    @Test
    fun `JWT and admin session authentication are isolated`() {
        val client = client()
        val token = jwt.generateAccessToken(admin.id!!, UserRole.ADMIN)
        val request = HttpRequest.newBuilder(uri("/admin")).header("Authorization", "Bearer $token").GET().build()
        assertEquals(302, client.send(request, HttpResponse.BodyHandlers.ofString()).statusCode())
        assertEquals(200, get(client, "/api/v1/designers").statusCode())
        login(client)
        // 공개 API 경로 외의 요청은 후순위 JWT 보안 체인에서 인증을 요구함
        assertTrue(get(client, "/session-check").statusCode() in listOf(401, 403))
        val jwtLogin = client.send(HttpRequest.newBuilder(uri("/api/v1/auth/login"))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString("""{"username":"${admin.username}","password":"$password"}"""))
            .build(), HttpResponse.BodyHandlers.ofString())
        assertEquals(200, jwtLogin.statusCode())
        val issued = JsonMapper.builder().build().readTree(jwtLogin.body()).get("data").get("accessToken").stringValue()
        assertTrue(jwt.validateToken(issued))
    }

    @Test
    fun `documentation requires backoffice session and serves UI resources and only public API schemas`() {
        val client = client()
        val paths = listOf("/api/my-docs", "/api/swagger-ui/index.html", "/api/swagger-ui/swagger-ui.css",
            "/api/swagger-ui/swagger-ui-bundle.js", "/api/swagger-ui/swagger-initializer.js",
            "/api/api-spec", "/api/api-spec/swagger-config", "/api/api-spec.yaml")
        val token = jwt.generateAccessToken(admin.id!!, UserRole.ADMIN)
        for (path in paths) {
            val anonymous = get(client, path)
            assertEquals(302, anonymous.statusCode(), path)
            assertTrue(anonymous.headers().firstValue("Location").orElse("").endsWith("/admin/login"), path)
            val request = HttpRequest.newBuilder(uri(path)).header("Authorization", "Bearer $token").GET().build()
            assertEquals(302, client.send(request, HttpResponse.BodyHandlers.ofString()).statusCode(), path)
        }
        login(client)
        val entry = get(client, "/api/my-docs")
        assertEquals(302, entry.statusCode())
        assertTrue(entry.headers().firstValue("Location").orElse("").contains("/api/swagger-ui/index.html"))
        paths.filter { it != "/api/my-docs" }.forEach { assertEquals(200, get(client, it).statusCode(), it) }

        val mapper = JsonMapper.builder().build()
        val spec = mapper.readTree(get(client, "/api/api-spec").body())
        val documentedPaths = spec.get("paths").propertyNames().asSequence().toList()
        assertTrue(documentedPaths.isNotEmpty())
        assertTrue(documentedPaths.all { it.startsWith("/api/v1/") })
        assertNotNull(spec.get("paths").get("/api/v1/designers"))
        assertNotNull(spec.get("components").get("schemas").get("DesignerSummaryResult"))
        val config = mapper.readTree(get(client, "/api/api-spec/swagger-config").body())
        assertEquals("/api/api-spec", config.get("url").stringValue())
        assertTrue(get(client, "/api/swagger-ui/swagger-initializer.js").body().contains("/api/api-spec/swagger-config"))

        post(client, "/admin/logout", mapOf("_csrf" to csrf(get(client, "/admin"))))
        assertEquals(302, get(client, "/api/api-spec").statusCode())
    }

    @Test
    fun `documentation revokes expired sessions and rejects unsupported roles`() {
        val client = client()
        login(client)
        TransactionTemplate(transactions).execute {
            em.find(User::class.java, admin.id!!).expiredAt = Instant.now().minusSeconds(1)
        }
        val expired = get(client, "/api/api-spec")
        assertEquals(302, expired.statusCode())
        assertTrue(expired.headers().firstValue("Location").orElse("").endsWith("/admin/login?expired"))
        val mvc = MockMvcBuilders.webAppContextSetup(context)
            .apply<DefaultMockMvcBuilder>(springSecurity()).build()
        mvc.perform(mockGet("/api/api-spec").with(user("viewer").roles("USER")))
            .andExpect(status().isForbidden)
    }

    @Test
    fun `authenticated non admin cannot access management pages`() {
        val mvc = MockMvcBuilders.webAppContextSetup(context)
            .apply<DefaultMockMvcBuilder>(springSecurity()).build()
        mvc.perform(mockGet("/admin/designers").with(user("viewer").roles("USER")))
            .andExpect(status().isForbidden)
    }

    @Test
    fun `image upload requires admin and CSRF and serves stored image publicly`() {
        val mvc = MockMvcBuilders.webAppContextSetup(context)
            .apply<DefaultMockMvcBuilder>(springSecurity()).build()
        val output = ByteArrayOutputStream()
        ImageIO.write(BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), "png", output)
        val file = MockMultipartFile("file", "../../profile.png", "image/png", output.toByteArray())
        mvc.perform(multipart("/admin/uploads/images").file(file).with(anonymous()).with(csrf()))
            .andExpect(status().is3xxRedirection)
        mvc.perform(multipart("/admin/uploads/images").file(file).with(user("viewer").roles("USER")).with(csrf()))
            .andExpect(status().isForbidden)
        mvc.perform(multipart("/admin/uploads/images").file(file).with(user("admin").roles("ADMIN")))
            .andExpect(status().isForbidden)
        val response = mvc.perform(multipart("/admin/uploads/images").file(file)
            .with(authentication(UsernamePasswordAuthenticationToken.authenticated(AuthUser(admin.id!!, UserRole.ADMIN),
                null, listOf(SimpleGrantedAuthority("ROLE_ADMIN"))))).with(csrf()))
            .andExpect(status().isCreated).andReturn().response
        val url = JsonMapper.builder().build().readTree(response.contentAsString).get("url").stringValue()
        assertTrue(url.startsWith("/api/images/"))
        try {
            val image = mvc.perform(mockGet(url)).andExpect(status().isOk).andReturn().response
            kotlin.test.assertContentEquals(output.toByteArray(), image.contentAsByteArray)
        } finally {
            Files.deleteIfExists(Path.of("uploads", url.substringAfterLast('/')))
        }
        mvc.perform(multipart("/admin/uploads/images")
            .file(MockMultipartFile("file", "fake.png", "image/png", "not an image".toByteArray()))
            .with(user("admin").roles("ADMIN")).with(csrf()))
            .andExpect(status().isBadRequest)
    }

    @Test
    fun `Redis stores authenticated sessions with TTL and logout invalidates a copied cookie`() {
        val client = client()
        get(client, "/admin/login")
        val beforeLogin = sessionId(client)
        login(client)
        val id = sessionId(client)
        assertNotEquals(beforeLogin, id)
        assertNull(sessions.findById(beforeLogin))
        val stored = assertNotNull(sessions.findById(id))
        val security = assertNotNull(stored.getAttribute<SecurityContext>("SPRING_SECURITY_CONTEXT"))
        assertEquals(admin.id, (security.authentication!!.principal as AuthUser).id)
        assertEquals(Duration.ofMinutes(30), stored.maxInactiveInterval)
        val key = "dc-exhibition:session:sessions:$id"
        assertTrue(redis.getExpire(key) in 1L..1800L)

        val copied = client()
        val cookie = (client.cookieHandler().get() as CookieManager).cookieStore.cookies.single { it.name == "JSESSIONID" }
        (copied.cookieHandler().get() as CookieManager).cookieStore.add(uri("/"),
            cookie.clone() as java.net.HttpCookie)
        assertEquals(200, get(copied, "/admin").statusCode())
        assertEquals(302, post(client, "/admin/logout", mapOf("_csrf" to csrf(get(client, "/admin")))).statusCode())
        assertNull(sessions.findById(id))
        assertEquals(false, redis.hasKey(key))
        assertEquals(302, get(copied, "/admin").statusCode())
    }

    @Test
    fun `expired Redis session requires login and public API does not create a session`() {
        val publicClient = client()
        assertEquals(200, get(publicClient, "/api/v1/projects").statusCode())
        assertTrue((publicClient.cookieHandler().get() as CookieManager).cookieStore.cookies.isEmpty())
        val client = client()
        login(client)
        val id = sessionId(client)
        assertEquals(true, redis.expire("dc-exhibition:session:sessions:$id", Duration.ZERO))
        assertNull(sessions.findById(id))
        assertEquals(302, get(client, "/admin").statusCode())
    }

    private fun sessionId(client: HttpClient): String {
        val cookie = (client.cookieHandler().get() as CookieManager).cookieStore.cookies.single { it.name == "JSESSIONID" }
        return String(Base64.getDecoder().decode(cookie.value.trim('"')), StandardCharsets.UTF_8)
    }

    private fun client() = HttpClient.newBuilder().cookieHandler(CookieManager(null, CookiePolicy.ACCEPT_ALL)).build()
    private fun uri(path: String) = URI("http://localhost:$port$path")
    private fun get(client: HttpClient, path: String) = client.send(
        HttpRequest.newBuilder(uri(path)).GET().build(), HttpResponse.BodyHandlers.ofString()
    )
    private fun post(client: HttpClient, path: String, fields: Map<String, String>): HttpResponse<String> {
        val encoded = fields.entries.joinToString("&") {
            URLEncoder.encode(it.key, StandardCharsets.UTF_8) + "=" + URLEncoder.encode(it.value, StandardCharsets.UTF_8)
        }
        return client.send(HttpRequest.newBuilder(uri(path)).header("Content-Type", "application/x-www-form-urlencoded")
            .POST(HttpRequest.BodyPublishers.ofString(encoded)).build(), HttpResponse.BodyHandlers.ofString())
    }
    private fun csrf(response: HttpResponse<String>): String {
        val field = Regex("<input[^>]*name=\"_csrf\"[^>]*>").find(response.body())
        assertNotNull(field, "Rendered form must contain a CSRF input")
        return Regex("value=\"([^\"]+)\"").find(field.value)!!.groupValues[1]
    }
    private fun login(client: HttpClient) {
        val response = post(client, "/admin/login", mapOf(
            "username" to admin.username, "password" to password, "_csrf" to csrf(get(client, "/admin/login"))
        ))
        assertEquals(302, response.statusCode())
        assertTrue(response.headers().firstValue("Location").orElse("").endsWith("/admin"))
    }
}
