package kh.karazin.foodwise.surprisebox.adapter.in.rest;

import kh.karazin.foodwise.common.money.MoneyJacksonConfig;
import kh.karazin.foodwise.surprisebox.application.port.in.SurpriseBoxUseCase;
import kh.karazin.foodwise.surprisebox.config.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.data.jpa.autoconfigure.DataJpaRepositoriesAutoConfiguration;
import org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Security smoke test for {@link SurpriseBoxController}.
 *
 * <p>Uses an explicit @ContextConfiguration to bypass the main SurpriseBoxApplication
 * (which triggers JPA / Outbox wiring) and configure only what the WebMvc slice
 * needs to verify @PreAuthorize behavior.
 *
 * <p>Requests carry X-Internal-Token because in production all traffic flows
 * through the gateway, which always injects this header.
 */
@WebMvcTest(controllers = SurpriseBoxController.class)
@ContextConfiguration(classes = SurpriseBoxControllerSecurityTest.WebSliceConfig.class)
@Import({SecurityConfig.class, MoneyJacksonConfig.class})
@TestPropertySource(properties = "internal.service.secret=test-internal-secret")
class SurpriseBoxControllerSecurityTest {

    @SpringBootConfiguration
    @EnableAutoConfiguration(exclude = {
            HibernateJpaAutoConfiguration.class,
            DataJpaRepositoriesAutoConfiguration.class
    })
    @ComponentScan(
            basePackageClasses = SurpriseBoxController.class,
            useDefaultFilters = false,
            includeFilters = @ComponentScan.Filter(
                    type = FilterType.ASSIGNABLE_TYPE,
                    classes = SurpriseBoxController.class))
    static class WebSliceConfig {
    }

    private static final String INTERNAL_TOKEN_HEADER = "X-Internal-Token";
    private static final String INTERNAL_TOKEN_VALUE = "test-internal-secret";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SurpriseBoxUseCase surpriseBoxUseCase;

    @Test
    void createSurpriseBox_returns403_whenCallerLacksAdminRole() throws Exception {
        String body = """
                {
                  "title": "Box",
                  "price": { "amount": "100.00", "currency": "UAH" },
                  "storeId": "%s",
                  "storeName": "Store",
                  "storeLat": 50.0,
                  "storeLng": 30.0
                }
                """.formatted(UUID.randomUUID());

        mockMvc.perform(post("/surprise-boxes")
                        .with(user("non-admin").roles("CLIENT"))
                        .with(csrf())
                        .header(INTERNAL_TOKEN_HEADER, INTERNAL_TOKEN_VALUE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden());
    }

    @Test
    void reserveSurpriseBox_isRejected_whenAnonymous() throws Exception {
        mockMvc.perform(post("/surprise-boxes/{id}/reserve", UUID.randomUUID())
                        .with(csrf())
                        .header(INTERNAL_TOKEN_HEADER, INTERNAL_TOKEN_VALUE))
                .andExpect(status().is4xxClientError());
    }
}
