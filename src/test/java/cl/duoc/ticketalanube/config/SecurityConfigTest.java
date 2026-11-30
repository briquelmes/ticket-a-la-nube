package cl.duoc.ticketalanube.config;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import cl.duoc.ticketalanube.controller.TicketController;
import cl.duoc.ticketalanube.service.TicketService;

@WebMvcTest(TicketController.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties = {
		"spring.security.oauth2.resourceserver.jwt.issuer-uri=https://issuer.example/",
		"spring.security.oauth2.resourceserver.jwt.jwk-set-uri=https://issuer.example/keys"
})
class SecurityConfigTest {

	@Autowired
	private MockMvc mockMvc;

	@MockBean
	private TicketService ticketService;

	@MockBean
	private JwtDecoder jwtDecoder;

	@Test
	void rejectsRequestsWithoutBearerToken() throws Exception {
		mockMvc.perform(get("/api/tickets"))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void allowsRequestsWithAuthenticatedJwt() throws Exception {
		when(ticketService.history(null, null, null)).thenReturn(List.of());

		mockMvc.perform(get("/api/tickets").with(jwt()))
				.andExpect(status().isOk())
				.andExpect(content().json("[]"));
	}
}
