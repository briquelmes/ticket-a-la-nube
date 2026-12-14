package cl.duoc.ticketconsumer.config;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import cl.duoc.ticketconsumer.controller.ConsumerController;
import cl.duoc.ticketconsumer.repository.TicketRepository;
import cl.duoc.ticketconsumer.service.TicketProcessingService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(ConsumerController.class)
@Import(SecurityConfig.class)
class SecurityConfigTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private TicketRepository ticketRepository;
    @MockBean
    private TicketProcessingService ticketProcessingService;
    @MockBean
    private org.springframework.amqp.rabbit.connection.ConnectionFactory connectionFactory;
    @MockBean
    private JwtDecoder jwtDecoder;

    @Test
    void deniesRequestWithoutToken() throws Exception {
        mockMvc.perform(get("/api/consumer/tickets"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void deniesRequestWithDownloadRole() throws Exception {
        mockMvc.perform(get("/api/consumer/tickets")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_Ticket.Download"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void permitsRequestWithAdminRole() throws Exception {
        mockMvc.perform(get("/api/consumer/tickets")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_Ticket.Admin"))))
                .andExpect(status().isOk());
    }
}
