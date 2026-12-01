package com.comprasco.bakeprofit.integration;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.OffsetDateTime;
import org.springframework.transaction.PlatformTransactionManager;
import com.comprasco.bakeprofit.subscription.repository.SubscriptionRepository;
import com.comprasco.bakeprofit.subscription.service.PremiumExpirationJob;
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
    "app.mercadopago.access-token=integration-fixture", "app.notifications.initial-delay=PT24H",
    "app.premium.price=10000", "app.premium.currency=COP", "app.premium.expiration.initial-delay=PT24H",
    "app.premium.success-url=https://example.test/ok", "app.premium.failure-url=https://example.test/fail",
    "app.premium.pending-url=https://example.test/pending"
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

    @Autowired private SubscriptionRepository subscriptions;
    @Autowired private PlatformTransactionManager transactions;
    private static final Clock EXPIRATION_CLOCK = Clock.fixed(Instant.parse("2000-06-15T12:00:00Z"), ZoneOffset.UTC);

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
            .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("PLAN_LIMIT_REACHED"))
            .andExpect(jsonPath("$.quotaType").doesNotExist());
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

    private Long subscription(Long userId, OffsetDateTime end) {
        return jdbc.queryForObject("""
            INSERT INTO subscriptions(user_id,plan,status,started_at,ends_at)
            VALUES (?,'PREMIUM','ACTIVE',?,?) RETURNING id
            """, Long.class, userId, end.minusMonths(1), end);
    }

    private String statusOf(Long id) {
        return jdbc.queryForObject("SELECT status FROM subscriptions WHERE id=?", String.class, id);
    }

    private PremiumExpirationJob expirationJob(FollowPlanService followPlans) {
        return new PremiumExpirationJob(EXPIRATION_CLOCK, subscriptions, users, followPlans, transactions);
    }

    @Test
    void expirationReconcilesSevenFollowsAndPermitsNewCheckout() throws Exception {
        var ids = sevenFollows();
        Long id = subscription(user.getId(), OffsetDateTime.now(EXPIRATION_CLOCK));
        expirationJob(plans).run();
        assertThat(statusOf(id)).isEqualTo("EXPIRED");
        assertThat(users.findById(user.getId()).orElseThrow().getPlan()).isEqualTo(Plan.FREE);
        assertThat(jdbc.queryForList("SELECT id FROM follows WHERE user_id=? AND blocked_by_plan ORDER BY id",
            Long.class, user.getId())).containsExactly(ids.get(1), ids.get(2));

        Order checkout = mock(Order.class);
        when(checkout.getId()).thenReturn("ORD" + UUID.randomUUID());
        when(checkout.getCheckoutUrl()).thenReturn("https://example.test/checkout");
        when(checkout.getCurrency()).thenReturn("COP");
        when(orders.create(any(), any())).thenReturn(checkout);
        mvc.perform(post("/api/subscriptions/checkout")
                .header("Authorization", "Bearer " + jwt.generateToken(user.getEmail(), "USER")))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.checkoutUrl").value("https://example.test/checkout"));
    }

    @Test
    void currentSubscriptionKeepsPremiumAndAllSevenFollows() {
        sevenFollows();
        Long id = subscription(user.getId(), OffsetDateTime.now(EXPIRATION_CLOCK).plusSeconds(1));
        expirationJob(plans).run();
        assertThat(statusOf(id)).isEqualTo("ACTIVE");
        assertThat(users.findById(user.getId()).orElseThrow().getPlan()).isEqualTo(Plan.PREMIUM);
        assertThat(follows.countByUserIdAndBlockedByPlanFalse(user.getId())).isEqualTo(7);
    }

    @Test
    void reconciliationFailureRollsBackOnlyThatSubscription() {
        sevenFollows();
        OffsetDateTime past = OffsetDateTime.now(EXPIRATION_CLOCK).minusDays(1);
        Long failing = subscription(user.getId(), past);
        Long other = jdbc.queryForObject("""
            INSERT INTO users(name,email,password,role,active,auth_provider,registration_date,plan)
            VALUES ('HT-25',?,'fixture','USER',true,'LOCAL',now(),'PREMIUM') RETURNING id
            """, Long.class, UUID.randomUUID() + "@example.test");
        try {
            Long healthy = subscription(other, past);
            FollowPlanService controlled = mock(FollowPlanService.class);
            doThrow(new IllegalStateException("Fallo de prueba")).when(controlled)
                .reconcileFollowLimitForPlan(user.getId(), Plan.FREE);
            doAnswer(call -> { plans.reconcileFollowLimitForPlan(other, Plan.FREE); return null; })
                .when(controlled).reconcileFollowLimitForPlan(other, Plan.FREE);
            expirationJob(controlled).run();
            assertThat(statusOf(failing)).isEqualTo("ACTIVE");
            assertThat(users.findById(user.getId()).orElseThrow().getPlan()).isEqualTo(Plan.PREMIUM);
            assertThat(statusOf(healthy)).isEqualTo("EXPIRED");
            assertThat(users.findById(other).orElseThrow().getPlan()).isEqualTo(Plan.FREE);
        } finally {
            jdbc.update("DELETE FROM subscriptions WHERE user_id=?", other);
            jdbc.update("DELETE FROM users WHERE id=?", other);
        }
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
