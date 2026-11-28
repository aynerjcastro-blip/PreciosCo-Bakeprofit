package com.comprasco.bakeprofit.integration;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import com.comprasco.bakeprofit.auth.entity.*;
import com.comprasco.bakeprofit.auth.repository.UserRepository;
import com.comprasco.bakeprofit.auth.security.JwtSecurity;
import com.comprasco.bakeprofit.follow.exception.FollowLimitExceededException;
import com.comprasco.bakeprofit.follow.repository.FollowRepository;
import com.comprasco.bakeprofit.follow.service.*;
import com.comprasco.bakeprofit.notification.event.PriceRegisteredEvent;
import com.comprasco.bakeprofit.notification.service.NotificationService;
import com.comprasco.bakeprofit.price.service.PriceDropDetector;
import com.comprasco.bakeprofit.price.service.PriceDropListener;
import com.comprasco.bakeprofit.subscription.service.OrderWebhookService;
import com.mercadopago.client.order.OrderClient;
import com.mercadopago.resources.order.Order;

@SpringBootTest(properties = {
    "app.plans.free.follow-limit=5", "spring.datasource.hikari.maximum-pool-size=2",
    "app.mercadopago.access-token=integration-fixture", "app.notifications.initial-delay=PT24H"
})
@Tag("integration")
@EnabledIfEnvironmentVariable(named = "SPRING_DATASOURCE_URL", matches = ".+")
class FreemiumFollowIntegrationTest {

    @Autowired private JdbcTemplate jdbc;
    @Autowired private UserRepository users;
    @Autowired private FollowRepository follows;
    @Autowired private FollowService followService;
    @Autowired private FollowPlanService plans;
    @Autowired private OrderWebhookService webhook;
    @Autowired private JwtSecurity jwt;
    @Autowired private WebApplicationContext context;
    @MockitoBean private OrderClient orders;

    private User user;
    private Long category;
    private Long leaf;
    private final List<Long> products = new ArrayList<>();
    private MockMvc mvc;

    @BeforeEach
    void prepare() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        user = new User();
        user.setName("HT-25");
        user.setRole(Role.USER);
        user.setPassword("fixture");
        user.setEmail(UUID.randomUUID() + "@example.test");
        users.saveAndFlush(user);
        category = jdbc.queryForObject("INSERT INTO categories(name,active,registration_date) VALUES (?,true,now()) RETURNING id",
            Long.class, "HT-25 " + user.getId());
        leaf = jdbc.queryForObject("INSERT INTO categories(name,parent_id,active,registration_date) VALUES ('Hoja',?,true,now()) RETURNING id",
            Long.class, category);
        for (int i = 0; i < 8; i++) {
            products.add(jdbc.queryForObject("""
                INSERT INTO products(name,category_id,active,registration_date) VALUES (?,?,true,now()) RETURNING id
                """, Long.class, "Producto HT-25 " + i, leaf));
        }
    }

    @AfterEach
    void clean() {
        jdbc.update("DELETE FROM follows WHERE user_id=?", user.getId());
        jdbc.update("DELETE FROM payment_transactions WHERE user_id=?", user.getId());
        jdbc.update("DELETE FROM subscriptions WHERE user_id=?", user.getId());
        jdbc.update("DELETE FROM users WHERE id=?", user.getId());
        jdbc.update("DELETE FROM products WHERE category_id=?", leaf);
        jdbc.update("DELETE FROM categories WHERE id=?", leaf);
        jdbc.update("DELETE FROM categories WHERE id=?", category);
    }

    private void followFirst(int count) {
        products.stream().limit(count).forEach(id -> followService.create(user, id, null));
    }

    @Test
    void freeUserCanFollowFiveProductsAndDuplicatesKeepTheirConflict() throws Exception {
        followFirst(5);
        String token = "Bearer " + jwt.generateToken(user.getEmail(), "USER");
        mvc.perform(post("/api/follows").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                .content("{\"productId\":" + products.get(5) + "}"))
            .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("PLAN_LIMIT_REACHED"));
        mvc.perform(post("/api/follows").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                .content("{\"productId\":" + products.getFirst() + "}"))
            .andExpect(status().isConflict());
        assertThat(follows.countByUserIdAndBlockedByPlanFalse(user.getId())).isEqualTo(5);
    }

    @Test
    void concurrentRequestsForLastPlaceAllowExactlyOne() throws Exception {
        followFirst(4);
        CountDownLatch ready = new CountDownLatch(2);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(contender(ready, products.get(4)));
            var second = pool.submit(contender(ready, products.get(5)));
            assertThat(List.of(first.get(15, TimeUnit.SECONDS), second.get(15, TimeUnit.SECONDS)))
                .containsExactlyInAnyOrder(true, false);
        }
        assertThat(follows.countByUserIdAndBlockedByPlanFalse(user.getId())).isEqualTo(5);
    }

    private Callable<Boolean> contender(CountDownLatch ready, Long productId) {
        return () -> {
            ready.countDown();
            if (!ready.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("Falta el segundo hilo");
            try {
                followService.create(user, productId, null);
                return true;
            } catch (FollowLimitExceededException expected) {
                return false;
            }
        };
    }

    private List<Long> sevenFollows() {
        jdbc.update("UPDATE users SET plan='PREMIUM' WHERE id=?", user.getId());
        followFirst(7);
        var ids = jdbc.queryForList("SELECT id FROM follows WHERE user_id=? ORDER BY id", Long.class, user.getId());
        // El primero tiene la fecha más reciente. Los otros seis empatan en fecha.
        jdbc.update("UPDATE follows SET registration_date = timestamp '2000-01-01' WHERE user_id=?", user.getId());
        jdbc.update("UPDATE follows SET registration_date = timestamp '2001-01-01' WHERE id=?", ids.getFirst());
        return ids;
    }

    private List<Long> downgradeSeven() {
        List<Long> ids = sevenFollows();
        jdbc.update("UPDATE users SET plan='FREE' WHERE id=?", user.getId());
        plans.reconcileFollowLimitForPlan(user.getId(), Plan.FREE);
        assertThat(jdbc.queryForList("SELECT id FROM follows WHERE user_id=? AND blocked_by_plan ORDER BY id",
            Long.class, user.getId())).containsExactly(ids.get(1), ids.get(2));
        return ids;
    }

    @Test
    void blockedFollowsAreExcludedFromBothPriceDropChecks() {
        var ids = downgradeSeven();
        NotificationService notifications = mock(NotificationService.class);
        new PriceDropDetector(follows, notifications).detect();
        verify(notifications, never()).detectForFollow(ids.get(1));
        verify(notifications).detectForFollow(ids.getFirst());
        clearInvocations(notifications);
        var listener = new PriceDropListener(follows, notifications);
        listener.onPriceRegistered(new PriceRegisteredEvent(1L, products.get(1), 1L));
        verifyNoInteractions(notifications);
        listener.onPriceRegistered(new PriceRegisteredEvent(2L, products.getFirst(), 1L));
        verify(notifications).detectForFollow(ids.getFirst());
    }

    @Test
    void deletingBlockedFollowKeepsLimitAndDeletingActiveFollowFreesPlace() {
        var ids = downgradeSeven();
        followService.delete(user, ids.get(1));
        assertThatThrownBy(() -> followService.create(user, products.get(7), null))
            .isInstanceOf(FollowLimitExceededException.class);
        followService.delete(user, ids.getFirst());
        followService.create(user, products.get(7), null);
        assertThat(follows.countByUserIdAndBlockedByPlanFalse(user.getId())).isEqualTo(5);
    }

    @Test
    void accreditedOrderUnblocksAllSevenFollows() throws Exception {
        downgradeSeven();
        String reference = UUID.randomUUID().toString();
        String orderId = "ORD" + reference.replace("-", "");
        jdbc.update("""
                INSERT INTO payment_transactions(user_id,external_reference,status,amount,currency)
                VALUES (?,?,'CREATED',10000,'COP')
                """, user.getId(), reference);
        Order order = mock(Order.class);
        when(order.getId()).thenReturn(orderId);
        when(order.getType()).thenReturn("online");
        when(order.getStatus()).thenReturn("processed");
        when(order.getStatusDetail()).thenReturn("accredited");
        when(order.getExternalReference()).thenReturn(reference);
        when(order.getCurrency()).thenReturn("COP");
        when(order.getTotalAmount()).thenReturn("10000");
        when(order.getTotalPaidAmount()).thenReturn("10000");
        when(orders.get(eq(orderId), any())).thenReturn(order);
        webhook.process(orderId);
        assertThat(users.findById(user.getId()).orElseThrow().getPlan()).isEqualTo(Plan.PREMIUM);
        assertThat(follows.countByUserIdAndBlockedByPlanFalse(user.getId())).isEqualTo(7);
    }
}
