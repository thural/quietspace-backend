package dev.thural.quietspace.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.MOCK,
        properties = "spring.h2.console.enabled=false"
)
@ActiveProfiles("dev")
class H2ConsoleDisabledSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void h2Console_shouldRequireAuthenticationAndDenyFramesWhenDisabled() throws Exception {
        mockMvc.perform(get("/h2-console"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("X-Frame-Options", "DENY"));
    }

    @Test
    void h2ConsolePost_shouldStillRequireCsrfWhenDisabled() throws Exception {
        mockMvc.perform(post("/h2-console/login.do"))
                .andExpect(status().isForbidden());
    }
}
