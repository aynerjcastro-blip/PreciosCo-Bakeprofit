package com.comprasco.bakeprofit.ai.parts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.comprasco.bakeprofit.ai.client.GeminiClient;
import com.comprasco.bakeprofit.ai.context.CatalogContextLoader;
import com.comprasco.bakeprofit.ai.dto.AiChatRequest;
import com.comprasco.bakeprofit.ai.dto.AiPartsResponse;
import com.comprasco.bakeprofit.ai.exception.AiInvalidRequestException;
import com.comprasco.bakeprofit.ai.parts.PartProductFinder.PartOption;
import com.comprasco.bakeprofit.ai.parts.PartProductFinder.StoreOffer;
import com.comprasco.bakeprofit.ai.recipe.RecipeExtractor;
import com.comprasco.bakeprofit.ai.recipe.RecipeIngredientMatcher;
import com.comprasco.bakeprofit.ai.service.AiChatService;
import com.comprasco.bakeprofit.ai.service.AiChatService.PreparedChat;
import com.comprasco.bakeprofit.ai.service.AiQuotaService;
import com.comprasco.bakeprofit.ai.service.AiRequestMessages;
import com.comprasco.bakeprofit.auth.entity.Plan;
import com.comprasco.bakeprofit.auth.entity.User;

/** Asistente de repuestos con la IA simulada: qué llega al modelo, la tarjeta, el aviso y la cuota. */
class PartsAdvisorServiceTest {

    private final AiQuotaService quota = mock(AiQuotaService.class);
    private final PartRequestExtractor extractor = mock(PartRequestExtractor.class);
    private final PartProductFinder finder = mock(PartProductFinder.class);
    private final GeminiClient gemini = mock(GeminiClient.class);

    private PartsAdvisorService advisor;
    private AiChatService chat;
    private User user;

    @BeforeEach
    void setUp() {
        var messages = new AiRequestMessages(200, 10);
        advisor = new PartsAdvisorService(quota, extractor, finder, messages);
        chat = new AiChatService(mock(CatalogContextLoader.class), gemini, quota,
                mock(RecipeExtractor.class), mock(RecipeIngredientMatcher.class), messages);
        user = new User();
        user.setId(3L);
        user.setPlan(Plan.FREE);
        when(quota.consume(user)).thenReturn(8);
        when(quota.limitFor(user)).thenReturn(20);
    }

    @Test
    void searchSendsTheFoundPartsWithEveryStorePrice_andEndsWithTheCompatibilityNotice() throws Exception {
        PartRequest part = new PartRequest(true, "pastillas de freno delanteras",
                List.of("pastilla freno delantera", "pastilla freno"), "Chevrolet", "Spark GT", 2015, "");
        when(extractor.extract(anyList())).thenReturn(part);
        when(finder.find(part)).thenReturn(List.of(new PartOption(1L, "Pastilla freno delantera Spark GT",
                "BOSCH", "0 986 494 525", false, true, List.of(
                        new StoreOffer("Autoplanet", new BigDecimal("85000"), "https://a.example/1"),
                        new StoreOffer("Zona Repuestera", new BigDecimal("99000"), null)))));
        List<String> chunks = new ArrayList<>();
        modelAnswers("La más barata está en Autoplanet.");

        PreparedChat prepared = advisor.prepare(request("Pastillas de freno para Spark GT 2015"), user);
        AiPartsResponse done = (AiPartsResponse) chat.stream(prepared, chunks::add);

        assertThat(prepared.systemPrompt())
                .contains("Pieza: pastillas de freno delanteras", "Vehículo: Chevrolet Spark GT 2015")
                .contains("[Autoplanet $85000](https://a.example/1)", "Zona Repuestera $99000")
                .contains("El nombre menciona tu vehículo: sí", "Referencia: 0 986 494 525")
                .contains("Nunca afirmes que una pieza es compatible");
        assertThat(chunks.getLast()).isEqualTo("\n\n" + PartsSection.DISCLAIMER);
        assertThat(done.disclaimer()).isEqualTo(PartsSection.DISCLAIMER);
        assertThat(done.vehicle()).isEqualTo("Chevrolet Spark GT 2015");
        assertThat(done.reference()).isNull();
        assertThat(done.options()).singleElement()
                .satisfies(o -> assertThat(o.offers()).extracting(AiPartsResponse.Offer::store)
                        .containsExactly("Autoplanet", "Zona Repuestera"));
        verify(quota, never()).refund(user);
    }

    @Test
    void noPartsFound_isToldToTheModel() throws Exception {
        PartRequest part = new PartRequest(true, "bujía", List.of("bujia"), "", "", 0, "");
        when(extractor.extract(anyList())).thenReturn(part);
        when(finder.find(part)).thenReturn(List.of());
        modelAnswers("No encontré bujías.");

        PreparedChat prepared = advisor.prepare(request("bujías"), user);

        assertThat(prepared.systemPrompt()).contains("NO SE ENCONTRARON PIEZAS EN EL CATÁLOGO", "Vehículo: no indicó");
    }

    @Test
    void unknownPart_asksWithoutCallingTheModelAgain_andDoesNotCharge() throws Exception {
        when(extractor.extract(anyList())).thenReturn(
                new PartRequest(true, "", List.of(), "Renault", "Logan", 0, ""));
        List<String> chunks = new ArrayList<>();

        PreparedChat prepared = advisor.prepare(request("Algo para mi Logan"), user);
        AiPartsResponse done = (AiPartsResponse) chat.stream(prepared, chunks::add);

        assertThat(String.join("", chunks)).startsWith(PartsSection.ASK_PART).endsWith(PartsSection.DISCLAIMER);
        verify(quota).refund(user);
        verify(gemini, never()).chatStream(anyString(), anyList(), any());
        verify(finder, never()).find(any());
        assertThat(done.queriesUsed()).isEqualTo(7);
        assertThat(done.vehicle()).isEqualTo("Renault Logan");
    }

    @Test
    void aReferenceAloneIsEnoughToSearch() throws Exception {
        PartRequest part = new PartRequest(true, "", List.of(), "", "", 0, "0986494525");
        when(extractor.extract(anyList())).thenReturn(part);
        when(finder.find(part)).thenReturn(List.of());

        PreparedChat prepared = advisor.prepare(request("0986494525"), user);

        assertThat(prepared.systemPrompt()).contains("Referencia: 0986494525");
        verify(finder).find(part);
    }

    @Test
    void notAPartsRequest_isRejected_andRefunded() throws Exception {
        when(extractor.extract(anyList())).thenReturn(new PartRequest(false, "", List.of(), "", "", 0, ""));

        assertThatThrownBy(() -> advisor.prepare(request("¿Cuánto cuesta el arroz?"), user))
                .isInstanceOf(AiInvalidRequestException.class)
                .hasMessage(PartsAdvisorService.NOT_PARTS_MESSAGE);
        verify(quota).refund(user);
    }

    @SuppressWarnings("unchecked")
    private void modelAnswers(String text) throws Exception {
        doAnswer(inv -> {
            ((Consumer<String>) inv.getArgument(2)).accept(text);
            return null;
        }).when(gemini).chatStream(anyString(), anyList(), any());
    }

    private static AiChatRequest request(String message) {
        return new AiChatRequest(PartsSection.SLUG, message, List.of());
    }
}
