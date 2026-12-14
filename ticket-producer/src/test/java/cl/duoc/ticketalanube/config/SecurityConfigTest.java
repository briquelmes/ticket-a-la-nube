package cl.duoc.ticketalanube.config;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import cl.duoc.ticketalanube.controller.RabbitMQAdminController;
import cl.duoc.ticketalanube.controller.TicketController;
import cl.duoc.ticketalanube.dto.TicketQueuedResponse;
import cl.duoc.ticketalanube.model.TicketStatus;
import cl.duoc.ticketalanube.service.AdminRabbitService;
import cl.duoc.ticketalanube.service.TicketService;

@WebMvcTest({ TicketController.class, RabbitMQAdminController.class })
@Import(SecurityConfig.class)
@TestPropertySource(properties = {
		"spring.security.oauth2.resourceserver.jwt.issuer-uri=https://issuer.example/",
		"spring.security.oauth2.resourceserver.jwt.jwk-set-uri=https://issuer.example/keys"
})
class SecurityConfigTest {

	private static final SimpleGrantedAuthority DOWNLOAD_ROLE =
			new SimpleGrantedAuthority("ROLE_Ticket.Download");
	private static final SimpleGrantedAuthority ADMIN_ROLE =
			new SimpleGrantedAuthority("ROLE_Ticket.Admin");

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private SecurityConfig securityConfig;

	@MockBean
	private TicketService ticketService;

	@MockBean
	private AdminRabbitService adminRabbitService;

	@MockBean
	private JwtDecoder jwtDecoder;

	@Test
	void rejectsRequestsWithoutBearerToken() throws Exception {
		mockMvc.perform(get("/api/tickets"))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void downloadRoleCanDownloadAndIsDeniedEveryAdminOperation() throws Exception {
		when(ticketService.downloadByEventOrUser("event1", null)).thenReturn(new byte[] { 1 });
		when(ticketService.download("ticket1")).thenReturn(new byte[] { 1 });

		mockMvc.perform(get("/api/tickets/download").param("eventId", "event1").with(jwt().authorities(DOWNLOAD_ROLE)))
				.andExpect(status().isOk());
		mockMvc.perform(get("/api/tickets/ticket1/download").with(jwt().authorities(DOWNLOAD_ROLE)))
				.andExpect(status().isOk());
		mockMvc.perform(post("/api/tickets").contentType(MediaType.APPLICATION_JSON)
				.content("{\"eventId\":\"event1\",\"userId\":\"user1\"}").with(jwt().authorities(DOWNLOAD_ROLE)))
				.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/tickets").with(jwt().authorities(DOWNLOAD_ROLE)))
				.andExpect(status().isForbidden());
		mockMvc.perform(put("/api/tickets/ticket1").contentType(MediaType.APPLICATION_JSON)
				.content("{\"eventId\":\"event1\",\"userId\":\"user1\",\"status\":\"VENDIDO\"}")
				.with(jwt().authorities(DOWNLOAD_ROLE)))
				.andExpect(status().isForbidden());
		mockMvc.perform(delete("/api/tickets/ticket1").with(jwt().authorities(DOWNLOAD_ROLE)))
				.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/tickets/events/event1/statistics").with(jwt().authorities(DOWNLOAD_ROLE)))
				.andExpect(status().isForbidden());
	}

	@Test
	void adminRoleCanManageTicketsAndRabbitButCannotDownload() throws Exception {
		when(ticketService.create(any())).thenReturn(new TicketQueuedResponse(
				"ticket1", "correlation1", "event1", "user1", TicketStatus.RESERVADO,
				"events/event1/users/user1/ticket1.pdf", "ENQUEUED", "Ticket encolado"));

		mockMvc.perform(post("/api/tickets").contentType(MediaType.APPLICATION_JSON)
				.content("{\"eventId\":\"event1\",\"userId\":\"user1\",\"status\":\"RESERVADO\"}")
				.with(jwt().authorities(ADMIN_ROLE)))
				.andExpect(status().isAccepted());
		mockMvc.perform(put("/api/tickets/ticket1").contentType(MediaType.APPLICATION_JSON)
				.content("{\"eventId\":\"event1\",\"userId\":\"user1\",\"status\":\"VENDIDO\"}")
				.with(jwt().authorities(ADMIN_ROLE)))
				.andExpect(status().isOk());
		mockMvc.perform(delete("/api/tickets/ticket1").with(jwt().authorities(ADMIN_ROLE)))
				.andExpect(status().isNoContent());
		mockMvc.perform(get("/api/tickets/events/event1/statistics").with(jwt().authorities(ADMIN_ROLE)))
				.andExpect(status().isOk());
		mockMvc.perform(get("/api/tickets").with(jwt().authorities(ADMIN_ROLE)))
				.andExpect(status().isOk());
		mockMvc.perform(post("/rabbit-admin/colas/sample").with(jwt().authorities(ADMIN_ROLE)))
				.andExpect(status().isOk());
		mockMvc.perform(post("/rabbit-admin/exchanges/sample").with(jwt().authorities(ADMIN_ROLE)))
				.andExpect(status().isOk());
		mockMvc.perform(post("/rabbit-admin/bindings").contentType(MediaType.APPLICATION_JSON)
				.content("{\"nombreCola\":\"sample\",\"nombreExchange\":\"exchange\",\"routingKey\":\"key\"}")
				.with(jwt().authorities(ADMIN_ROLE)))
				.andExpect(status().isOk());
		mockMvc.perform(delete("/rabbit-admin/colas/sample").with(jwt().authorities(ADMIN_ROLE)))
				.andExpect(status().isNoContent());
		mockMvc.perform(delete("/rabbit-admin/exchanges/sample").with(jwt().authorities(ADMIN_ROLE)))
				.andExpect(status().isNoContent());
		mockMvc.perform(get("/api/tickets/download").param("eventId", "event1").with(jwt().authorities(ADMIN_ROLE)))
				.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/tickets/ticket1/download").with(jwt().authorities(ADMIN_ROLE)))
				.andExpect(status().isForbidden());
	}

	@Test
	void convertsMicrosoftRolesClaimToRoleAuthorities() {
		Jwt jwt = Jwt.withTokenValue("token")
				.header("alg", "none")
				.claim("roles", List.of("Ticket.Admin", "Ticket.Download"))
				.issuedAt(Instant.now())
				.expiresAt(Instant.now().plusSeconds(60))
				.build();

		var authentication = securityConfig.jwtAuthenticationConverter().convert(jwt);

		assertTrue(authentication.getAuthorities().contains(ADMIN_ROLE));
		assertTrue(authentication.getAuthorities().contains(DOWNLOAD_ROLE));
	}
}
