package com.opscore.eomp;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.opscore.eomp.identity.AuthenticationDtos;
import com.opscore.eomp.shared.api.ApiException;
import com.opscore.eomp.shared.email.EmailSender;
import com.opscore.eomp.shared.security.RedisRateLimiter;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.MediaType;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(properties = "app.registration-enabled=true")
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
@Import(EompBackendApplicationTests.EmailSenderTestConfiguration.class)
class EompBackendApplicationTests {
	private static final List<SentEmail> SENT_EMAILS = new CopyOnWriteArrayList<>();
	private static final String PASSWORD = "Local-E2E-Password-2026!";

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Autowired
	MockMvc mockMvc;

	@Autowired
	JsonMapper jsonMapper;

	@Autowired
	RedisRateLimiter rateLimiter;

	@BeforeEach
	void clearSentEmails() {
		SENT_EMAILS.clear();
	}

	@Container
	static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

	@Container
	static final GenericContainer<?> redis =
			new GenericContainer<>(DockerImageName.parse("redis:7.4-alpine")).withExposedPorts(6379);

	@DynamicPropertySource
	static void configureProperties(DynamicPropertyRegistry registry) {
		registry.add("spring.datasource.url", postgres::getJdbcUrl);
		registry.add("spring.datasource.username", postgres::getUsername);
		registry.add("spring.datasource.password", postgres::getPassword);
		registry.add("spring.data.redis.host", redis::getHost);
		registry.add("spring.data.redis.port", redis::getFirstMappedPort);
		registry.add("spring.security.jwt.secret", () -> "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=");
	}

	@Test
	void contextLoads() {
		assertTrue(postgres.isRunning());
		assertTrue(jdbcTemplate.queryForObject(
				"select to_regclass('eomp.password_reset_tokens') is not null", Boolean.class));
	}

	@Test
	void publicRegistrationAndLoginIssueAUsableTenantSession() throws Exception {
		String email = "phase5-" + UUID.randomUUID() + "@opscore.test";
		String organizationName = "Phase Five " + UUID.randomUUID();
		AuthenticationDtos.AuthenticationResponse registered =
				registerUser(email, organizationName, PASSWORD);
		assertEquals(email, registered.email());

		MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"email":"%s","password":"%s"}
								""".formatted(email, PASSWORD)))
				.andExpect(status().isOk())
				.andReturn();
		AuthenticationDtos.AuthenticationResponse session = jsonMapper.readValue(
				loginResult.getResponse().getContentAsString(),
				AuthenticationDtos.AuthenticationResponse.class);

		mockMvc.perform(get("/api/v1/me/organizations")
						.header("Authorization", "Bearer " + session.accessToken()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].name").value(organizationName));

		UUID organizationId = organizationId(registered.userId());
		mockMvc.perform(get("/api/v1/organizations/{organizationId}/assets", organizationId)
						.header("Authorization", "Bearer " + session.accessToken())
						.param("page", "0")
						.param("size", "100")
						.param("sort", "updatedAt")
						.param("direction", "DESC"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.items").isArray());

		assertTrue(jdbcTemplate.queryForObject(
				"select exists (select 1 from eomp.organization_members m join eomp.organizations o "
						+ "on o.id = m.organization_id where o.name = ? and m.user_id = ?)",
				Boolean.class,
				organizationName,
				session.userId()));
	}

	@Test
	void passwordResetEmailChangesPasswordAndConsumesItsToken() throws Exception {
		String email = "reset-" + UUID.randomUUID() + "@opscore.test";
		registerUser(email, "Reset " + UUID.randomUUID(), PASSWORD);

		mockMvc.perform(post("/api/v1/auth/password/forgot")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"email":"%s"}
								""".formatted(email)))
				.andExpect(status().isAccepted());

		String token = tokenFromEmail("/reset-password#token=");
		String newPassword = "Local-E2E-New-Password-2026!";
		String resetRequest = """
				{"token":"%s","password":"%s"}
				""".formatted(token, newPassword);
		mockMvc.perform(post("/api/v1/auth/password/reset")
						.contentType(MediaType.APPLICATION_JSON)
						.content(resetRequest))
				.andExpect(status().isOk());

		mockMvc.perform(post("/api/v1/auth/password/reset")
						.contentType(MediaType.APPLICATION_JSON)
						.content(resetRequest))
				.andExpect(status().isBadRequest());
		mockMvc.perform(post("/api/v1/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"email":"%s","password":"%s"}
								""".formatted(email, PASSWORD)))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
		mockMvc.perform(post("/api/v1/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"email":"%s","password":"%s"}
								""".formatted(email, newPassword)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.email").value(email));
	}

	@Test
	void invitationEmailCreatesOneTimeOrganizationMembership() throws Exception {
		String organizationName = "Invited " + UUID.randomUUID();
		AuthenticationDtos.AuthenticationResponse owner =
				registerUser("owner-" + UUID.randomUUID() + "@opscore.test", organizationName, PASSWORD);
		UUID organizationId = organizationId(owner.userId());
		String inviteeEmail = "invitee-" + UUID.randomUUID() + "@opscore.test";

		mockMvc.perform(post("/api/v1/organizations/{organizationId}/invitations", organizationId)
						.header("Authorization", "Bearer " + owner.accessToken())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"email":"%s","roleCode":"TECHNICIAN"}
								""".formatted(inviteeEmail)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.email").value(inviteeEmail));

		String token = tokenFromEmail("/invitations/accept#token=");
		String inviteePassword = "Local-E2E-Invitee-Password-2026!";
		String acceptRequest = """
				{"token":"%s","fullName":"Phase Five Invitee","password":"%s"}
				""".formatted(token, inviteePassword);
		mockMvc.perform(post("/api/v1/auth/invitations/accept")
						.contentType(MediaType.APPLICATION_JSON)
						.content(acceptRequest))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.email").value(inviteeEmail));

		assertTrue(jdbcTemplate.queryForObject(
				"select exists (select 1 from eomp.organization_members m "
						+ "join eomp.users u on u.id = m.user_id "
						+ "where m.organization_id = ? and u.email = ? and m.role_code = 'TECHNICIAN' and m.active)",
				Boolean.class,
				organizationId,
				inviteeEmail));
		mockMvc.perform(post("/api/v1/auth/invitations/accept")
						.contentType(MediaType.APPLICATION_JSON)
						.content(acceptRequest))
				.andExpect(status().isBadRequest());
	}

	@Test
	void redisRateLimiterReturnsTooManyRequestsAfterConfiguredLimit() {
		String identifier = UUID.randomUUID().toString();
		rateLimiter.enforce("phase5-test", identifier, 2, Duration.ofMinutes(1));
		rateLimiter.enforce("phase5-test", identifier, 2, Duration.ofMinutes(1));
		ApiException exception = assertThrows(
				ApiException.class,
				() -> rateLimiter.enforce("phase5-test", identifier, 2, Duration.ofMinutes(1)));
		assertEquals(org.springframework.http.HttpStatus.TOO_MANY_REQUESTS, exception.getStatus());
		assertEquals("RATE_LIMIT_EXCEEDED", exception.getCode());
	}

	private AuthenticationDtos.AuthenticationResponse registerUser(
			String email, String organizationName, String password) throws Exception {
		String registrationBody = """
				{
				  "fullName": "Phase Five E2E",
				  "email": "%s",
				  "password": "%s",
				  "organizationName": "%s"
				}
				""".formatted(email, password, organizationName);
		MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content(registrationBody))
				.andExpect(status().isCreated())
				.andReturn();
		return jsonMapper.readValue(
				result.getResponse().getContentAsString(),
				AuthenticationDtos.AuthenticationResponse.class);
	}

	private UUID organizationId(UUID userId) {
		return jdbcTemplate.queryForObject(
				"select organization_id from eomp.organization_members where user_id = ?",
				UUID.class,
				userId);
	}

	private static String tokenFromEmail(String linkPrefix) {
		String body = SENT_EMAILS.stream()
				.map(SentEmail::body)
				.filter(message -> message.contains(linkPrefix))
				.findFirst()
				.orElseThrow(() -> new AssertionError("Expected email with link prefix " + linkPrefix));
		Matcher matcher = Pattern.compile(Pattern.quote(linkPrefix) + "([^\\s]+)").matcher(body);
		if (!matcher.find()) {
			throw new AssertionError("Email did not contain a token after " + linkPrefix);
		}
		return matcher.group(1);
	}

	@TestConfiguration(proxyBeanMethods = false)
	static class EmailSenderTestConfiguration {
		@Bean
		@Primary
		EmailSender emailSender() {
			return (recipient, subject, body) -> SENT_EMAILS.add(new SentEmail(recipient, subject, body));
		}
	}

	private record SentEmail(String recipient, String subject, String body) {
	}

}
