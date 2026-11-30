package com.comprasco.bakeprofit.ai.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import com.comprasco.bakeprofit.ai.client.GeminiClient;
import com.comprasco.bakeprofit.ai.context.CatalogContextLoader;
import com.comprasco.bakeprofit.ai.dto.AiChatRequest;
import com.comprasco.bakeprofit.ai.exception.AiMessageTooLongException;
import com.comprasco.bakeprofit.ai.facial.FacialAdvisorService;
import com.comprasco.bakeprofit.ai.facial.FacialProductFinder;
import com.comprasco.bakeprofit.ai.facial.SkinProfile;
import com.comprasco.bakeprofit.ai.facial.SkinProfileExtractor;
import com.comprasco.bakeprofit.ai.recipe.ExtractedRecipe;
import com.comprasco.bakeprofit.ai.recipe.RecipeExtractor;
import com.comprasco.bakeprofit.ai.recipe.RecipeIngredientMatcher;
import com.comprasco.bakeprofit.auth.entity.Plan;
import com.comprasco.bakeprofit.auth.entity.User;

class AiMessageLengthTest {
    enum Flow { CHAT, STREAM, QUOTE, RECIPE, FACIAL }

    private final GeminiClient gemini = mock(GeminiClient.class);
    private final RecipeExtractor recipes = mock(RecipeExtractor.class);
    private final AiQuotaService quota = mock(AiQuotaService.class);
    private final CatalogContextLoader catalog = mock(CatalogContextLoader.class);
    private final AiRequestMessages messages = new AiRequestMessages(200, 10);
    private final SkinProfileExtractor profiles = mock(SkinProfileExtractor.class);
    private final FacialAdvisorService facial = new FacialAdvisorService(quota, profiles, mock(FacialProductFinder.class), messages);
    private final AiChatService service = new AiChatService(catalog, gemini,
        quota, recipes, mock(RecipeIngredientMatcher.class), messages);
    private final User user = new User();

    private void send(Flow flow, String message, List<AiChatRequest.Turn> history) throws Exception {
        var request = new AiChatRequest("supermercados", message, history);
        when(catalog.loadForSection("supermercados")).thenReturn("Arroz");
        when(recipes.extract(any())).thenReturn(new ExtractedRecipe(true, "ajiaco", 1, List.of()));
        when(profiles.extract(any())).thenReturn(new SkinProfile(true, "seca", List.of(), null, List.of()));
        switch (flow) {
            case CHAT -> service.chat(request, user);
            case STREAM -> service.stream(service.prepareChat(request, user), chunk -> {});
            case QUOTE -> service.stream(service.prepareCotizacion(request, user), chunk -> {});
            case RECIPE -> service.stream(service.prepareReceta(request, user), chunk -> {});
            case FACIAL -> service.stream(facial.prepare(request, user), chunk -> {});
        }
    }

    @ParameterizedTest @EnumSource(Flow.class)
    void acceptsTwoHundredUnicodeCodePoints(Flow flow) throws Exception {
        user.setPlan(Plan.FREE);
        send(flow, "🍎".repeat(200), List.of());
        verifyModelCalled(flow);
    }

    @ParameterizedTest @EnumSource(Flow.class)
    void trimsOnlyOuterWhitespace(Flow flow) throws Exception {
        user.setPlan(Plan.FREE);
        send(flow, " ".repeat(5) + "a".repeat(198) + " ".repeat(5), null);
        verifyModelCalled(flow);
    }

    @ParameterizedTest @EnumSource(Flow.class)
    void rejectsOversizeMessageBeforeReservingOrCallingProvider(Flow flow) {
        user.setPlan(Plan.FREE);
        var history = List.of(new AiChatRequest.Turn("user", "a".repeat(98)),
            new AiChatRequest.Turn("assistant", "b "));
        assertThatThrownBy(() -> send(flow, "b".repeat(201), history))
            .isInstanceOf(AiMessageTooLongException.class);
        verifyNoInteractions(gemini, recipes, profiles, quota);
    }

    @ParameterizedTest @EnumSource(Flow.class)
    void premiumCanExceedFreeLimit(Flow flow) throws Exception {
        user.setPlan(Plan.PREMIUM);
        send(flow, "a".repeat(201), List.of());
        verifyModelCalled(flow);
    }

    @ParameterizedTest @EnumSource(Flow.class)
    void acceptsLongHistoryWithShortNewMessage(Flow flow) throws Exception {
        user.setPlan(Plan.FREE);
        send(flow, "hola", List.of(new AiChatRequest.Turn("assistant", "a".repeat(201))));
        verifyModelCalled(flow);
    }

    private void verifyModelCalled(Flow flow) throws Exception {
        if (flow == Flow.CHAT) {
            verify(gemini).chat(any(), any());
        } else {
            verify(gemini).chatStream(any(), any(), any());
        }
    }
}
