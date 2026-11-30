package com.comprasco.bakeprofit.integration;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.OffsetDateTime;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import com.comprasco.bakeprofit.auth.security.JwtSecurity;

@Tag("integration")
@EnabledIfEnvironmentVariable(named = "SPRING_DATASOURCE_URL", matches = ".+")
@SpringBootTest(properties = {
    "app.ai-quota.free-monthly-limit=20",
    "app.ai-quota.free-monthly-recipe-limit=10",
    "app.ai-quota.free-message-max-chars=200",
    "app.plans.free.follow-limit=5"
})
class AccountPlanIntegrationTest {

    private static final String PATH = "/api/account/plan";

    @Autowired private WebApplicationContext context;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private JwtSecurity jwt;
    private MockMvc mvc;

    @BeforeEach
    void configureMvc() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    @Transactional
    void reportsSeparateCountersAndOnlyUnblockedFollowsWithoutUpdatingThem() throws Exception {
        String email = newEmail();
        Long userId = insertUser(email, "USER");
        OffsetDateTime resetAt = OffsetDateTime.parse("2000-12-01T00:00:00Z");
        jdbc.update("UPDATE users SET ai_queries_used=3, ai_recipes_used=1, ai_queries_reset_at=? WHERE id=?",
                resetAt, userId);

        Long categoryId = jdbc.queryForObject(
                "INSERT INTO categories(name,active,registration_date) VALUES (?,true,now()) RETURNING id",
                Long.class, "Plan " + userId);
        Long leafId = jdbc.queryForObject("""
                INSERT INTO categories(name,parent_id,active,registration_date)
                VALUES ('Hoja',?,true,now()) RETURNING id
                """, Long.class, categoryId);
        insertFollow(userId, leafId, "Producto activo", false);
        insertFollow(userId, leafId, "Producto bloqueado", true);

        for (int requestNumber = 0; requestNumber < 2; requestNumber++) {
            mvc.perform(withToken(email, "USER"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(content().json("""
                    {
                      "plan": "FREE",
                      "aiQueries": {"used": 3, "limit": 20, "resetAt": "2000-12-01T00:00:00Z"},
                      "recipeQueries": {"used": 1, "limit": 10, "resetAt": "2000-12-01T00:00:00Z"},
                      "follows": {"used": 1, "limit": 5},
                      "maxMessageChars": 200
                    }
                    """, JsonCompareMode.STRICT));
        }
    }

    @Test
    @Transactional
    void reportsFreeDefaultsForAnAccountWithoutUsage() throws Exception {
        String email = newEmail();
        insertUser(email, "USER");

        mvc.perform(withToken(email, "USER"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.plan").value("FREE"))
            .andExpect(jsonPath("$.aiQueries.used").value(0))
            .andExpect(jsonPath("$.aiQueries.resetAt").isNotEmpty())
            .andExpect(jsonPath("$.recipeQueries.used").value(0))
            .andExpect(jsonPath("$.recipeQueries.resetAt").isNotEmpty())
            .andExpect(jsonPath("$.follows.used").value(0));
    }

    @Test
    @Transactional
    void serializesUnlimitedCapsAsExplicitNulls() throws Exception {
        String email = newEmail();
        Long userId = insertUser(email, "USER");
        jdbc.update("UPDATE users SET plan='PREMIUM' WHERE id=?", userId);

        mvc.perform(withToken(email, "USER"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.plan").value("PREMIUM"))
            .andExpect(jsonPath("$.aiQueries.limit").hasJsonPath())
            .andExpect(jsonPath("$.aiQueries.limit").isEmpty())
            .andExpect(jsonPath("$.recipeQueries.limit").hasJsonPath())
            .andExpect(jsonPath("$.recipeQueries.limit").isEmpty())
            .andExpect(jsonPath("$.follows.limit").hasJsonPath())
            .andExpect(jsonPath("$.follows.limit").isEmpty())
            .andExpect(jsonPath("$.maxMessageChars").hasJsonPath())
            .andExpect(jsonPath("$.maxMessageChars").isEmpty());
    }

    @Test
    @Transactional
    void requiresAnAuthenticatedConsumer() throws Exception {
        mvc.perform(get(PATH))
            .andExpect(status().isUnauthorized())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.status").value(401))
            .andExpect(jsonPath("$.path").value(PATH));

        String email = newEmail();
        insertUser(email, "ADMIN");
        mvc.perform(withToken(email, "ADMIN"))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.status").value(403));
    }

    private String newEmail() {
        return UUID.randomUUID() + "@example.test";
    }

    private Long insertUser(String email, String role) {
        return jdbc.queryForObject("""
                INSERT INTO users(name,email,password,role,active,auth_provider,registration_date)
                VALUES ('Mi plan',?,'fixture',?,true,'LOCAL',now()) RETURNING id
                """, Long.class, email, role);
    }

    private MockHttpServletRequestBuilder withToken(String email, String role) {
        return get(PATH).header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt.generateToken(email, role));
    }

    private void insertFollow(Long userId, Long leafId, String name, boolean blockedByPlan) {
        Long productId = jdbc.queryForObject("""
                INSERT INTO products(name,category_id,active,registration_date)
                VALUES (?,?,true,now()) RETURNING id
                """, Long.class, name, leafId);
        jdbc.update("""
                INSERT INTO follows(user_id,product_id,notification_active,registration_date,alert_active_since,blocked_by_plan)
                VALUES (?,?,false,now(),now(),?)
                """, userId, productId, blockedByPlan);
    }
}
