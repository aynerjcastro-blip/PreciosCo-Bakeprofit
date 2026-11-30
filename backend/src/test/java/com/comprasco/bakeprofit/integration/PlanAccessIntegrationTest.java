package com.comprasco.bakeprofit.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;

import java.util.UUID;
import com.comprasco.bakeprofit.auth.security.JwtSecurity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

@Tag("integration")
@EnabledIfEnvironmentVariable(named = "SPRING_DATASOURCE_URL", matches = ".+")
@SpringBootTest(properties = {"app.ai-quota.free-monthly-limit=20", "app.ai-quota.free-monthly-recipe-limit=10"})
class PlanAccessIntegrationTest {

    @Autowired private WebApplicationContext context;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private JwtSecurity jwt;
    private MockMvc mvc;

    @BeforeEach
    void configureMvc() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Transactional
    @ParameterizedTest
    @CsvSource({"chat,20,0,CONSULTA", "cuidado-facial,20,0,CONSULTA", "supermercados/receta,0,10,RECETA"})
    void monthlyAllowanceHasItsOwnErrorCode(String route, int queries, int recipes, String quotaType) throws Exception {
        String email = UUID.randomUUID() + "@example.test";
        jdbc.update("""
                INSERT INTO users(name,email,password,role,active,auth_provider,registration_date,ai_queries_used,ai_recipes_used)
                VALUES ('Cuota',?,'fixture','USER',true,'LOCAL',now(),?,?)
                """, email, queries, recipes);
        mvc.perform(request(HttpMethod.POST, "/api/ai/" + route)
                .header("Authorization", "Bearer " + jwt.generateToken(email, "USER"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"section":"supermercados","message":"arroz"}
                    """))
            .andExpect(status().isTooManyRequests())
            .andExpect(jsonPath("$.code").value("AI_QUOTA_EXCEEDED"))
            .andExpect(jsonPath("$.quotaType").value(quotaType));
        assertThat(jdbc.queryForObject("SELECT ai_queries_used FROM users WHERE email = ?", Integer.class, email))
            .isEqualTo(queries);
        assertThat(jdbc.queryForObject("SELECT ai_recipes_used FROM users WHERE email = ?", Integer.class, email))
            .isEqualTo(recipes);
    }

    @ParameterizedTest(name = "{0} {1} requiere sesión")
    @CsvSource({
        "POST, /api/ai/chat",
        "POST, /api/ai/chat/stream",
        "POST, /api/ai/cuidado-facial",
        "POST, /api/ai/supermercados/cotizar",
        "POST, /api/ai/supermercados/receta",
        "GET, /api/ai/quota",
        "POST, /api/follows",
        "GET, /api/follows",
        "GET, /api/follows/product/1",
        "PUT, /api/follows/1",
        "DELETE, /api/follows/1",
        "POST, /api/reviews",
        "PUT, /api/reviews/1",
        "DELETE, /api/reviews/1/comment",
        "POST, /api/reviews/1/report"
    })
    void anonymousRequestReceivesStandardError(String method, String path) throws Exception {
        mvc.perform(request(HttpMethod.valueOf(method), path))
            .andExpect(status().isUnauthorized())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.status").value(401))
            .andExpect(jsonPath("$.timestamp").isNotEmpty())
            .andExpect(jsonPath("$.error").isNotEmpty())
            .andExpect(jsonPath("$.message").isNotEmpty())
            .andExpect(jsonPath("$.path").value(path));
    }
}
