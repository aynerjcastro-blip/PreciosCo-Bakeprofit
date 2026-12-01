package com.comprasco.bakeprofit.ai.parts;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import com.comprasco.bakeprofit.ai.dto.AiChatRequest;
import com.comprasco.bakeprofit.ai.dto.AiMessage;
import com.comprasco.bakeprofit.ai.dto.AiPartsResponse;
import com.comprasco.bakeprofit.ai.exception.AiInvalidRequestException;
import com.comprasco.bakeprofit.ai.parts.PartProductFinder.PartOption;
import com.comprasco.bakeprofit.ai.parts.PartProductFinder.StoreOffer;
import com.comprasco.bakeprofit.ai.prompt.SectionPrompt;
import com.comprasco.bakeprofit.ai.service.AiChatService.PreparedChat;
import com.comprasco.bakeprofit.ai.service.AiQuotaService;
import com.comprasco.bakeprofit.ai.service.AiRequestMessages;
import com.comprasco.bakeprofit.auth.entity.User;

/**
 * Asistente de repuestos para automóviles: el usuario describe la pieza y su vehículo (o da una
 * referencia) y recibe las piezas del catálogo con el precio de cada tienda.
 *
 * <ol>
 * <li>Reserva 1 consulta de la cuota normal.</li>
 * <li>Gemini extrae la pieza, los términos de búsqueda, el vehículo y la referencia en JSON.</li>
 * <li>Si no se entiende la pieza ni hay referencia, se pregunta SIN llamar otra vez a Gemini y la
 * consulta se devuelve.</li>
 * <li>El backend busca y ordena las piezas ({@link PartProductFinder}).</li>
 * <li>Se arma el prompt de redacción; el stream lo hace
 * {@link com.comprasco.bakeprofit.ai.service.AiChatService#stream}, que agrega el aviso de
 * compatibilidad al final.</li>
 * </ol>
 */
@Service
public class PartsAdvisorService {

    static final String NOT_PARTS_MESSAGE = "Este asistente busca repuestos para automóviles. Cuéntame qué "
            + "pieza necesitas y para qué carro, o escribe la referencia del fabricante.";

    private final AiQuotaService quotaService;
    private final PartRequestExtractor extractor;
    private final PartProductFinder finder;
    private final AiRequestMessages requestMessages;

    public PartsAdvisorService(AiQuotaService quotaService, PartRequestExtractor extractor,
            PartProductFinder finder, AiRequestMessages requestMessages) {
        this.quotaService = quotaService;
        this.extractor = extractor;
        this.finder = finder;
        this.requestMessages = requestMessages;
    }

    /**
     * @throws AiInvalidRequestException si el mensaje no es sobre repuestos de automóvil
     * @throws com.comprasco.bakeprofit.ai.exception.AiQuotaExceededException si no hay cuota
     */
    public PreparedChat prepare(AiChatRequest request, User user) throws IOException, InterruptedException {
        List<AiMessage> messages = requestMessages.forPlan(request, user.getPlan());
        int used = quotaService.consume(user); // primero: la extracción ya consume Gemini
        Runnable refund = () -> quotaService.refund(user);
        int limit = quotaService.limitFor(user);
        String plan = user.getPlan().name();
        try {
            PartRequest part = extractor.extract(messages);

            if (!part.partsRequest()) {
                throw new AiInvalidRequestException(NOT_PARTS_MESSAGE);
            }

            if (!part.hasPart() && !part.hasReference()) {
                refund.run(); // preguntar no se cobra
                AiPartsResponse done = new AiPartsResponse(Math.max(0, used - 1), limit, plan,
                        PartsSection.DISCLAIMER, null, blankToNull(part.vehicle()), null, List.of());
                return new PreparedChat(null, messages, done, () -> {
                }, PartsSection.DISCLAIMER, PartsSection.ASK_PART);
            }

            List<PartOption> options = finder.find(part);
            String systemPrompt = SectionPrompt.buildParts(requestText(part), optionsText(options));
            AiPartsResponse done = new AiPartsResponse(used, limit, plan, PartsSection.DISCLAIMER,
                    blankToNull(part.part()), blankToNull(part.vehicle()), blankToNull(part.reference()),
                    options.stream().map(PartsAdvisorService::toDto).toList());
            return new PreparedChat(systemPrompt, messages, done, refund, PartsSection.DISCLAIMER);
        } catch (Exception e) {
            refund.run();
            throw e;
        }
    }

    // ── Texto para el prompt ──────────────────────────────

    static String requestText(PartRequest part) {
        return "- Pieza: " + (part.part().isBlank() ? "no indicó" : part.part()) + "\n"
                + "- Vehículo: " + (part.hasVehicle() ? part.vehicle() : "no indicó") + "\n"
                + "- Referencia: " + (part.hasReference() ? part.reference() : "no indicó");
    }

    static String optionsText(List<PartOption> options) {
        if (options.isEmpty()) {
            return "NO SE ENCONTRARON PIEZAS EN EL CATÁLOGO\n";
        }
        StringBuilder sb = new StringBuilder();
        int i = 1;
        for (PartOption o : options) {
            sb.append(i++).append(". ").append(o.name());
            if (o.brand() != null) {
                sb.append(" | Marca: ").append(o.brand());
            }
            if (o.reference() != null) {
                sb.append(" | Referencia: ").append(o.reference());
            }
            sb.append(" | Coincide con tu referencia: ").append(o.referenceMatch() ? "sí" : "no");
            sb.append(" | El nombre menciona tu vehículo: ").append(o.vehicleMatch() ? "sí" : "no");
            sb.append(" | Precios: ").append(o.offers().stream()
                    .map(PartsAdvisorService::priceText)
                    .collect(Collectors.joining(", ")));
            sb.append('\n');
        }
        return sb.toString();
    }

    private static String priceText(StoreOffer offer) {
        String price = offer.store() + " $" + plain(offer.price());
        return offer.url() == null ? price : "[" + price + "](" + offer.url() + ")";
    }

    private static String plain(BigDecimal value) {
        return value.stripTrailingZeros().toPlainString();
    }

    private static String blankToNull(String text) {
        return text == null || text.isBlank() ? null : text;
    }

    // ── DTO del evento done ───────────────────────────────

    private static AiPartsResponse.Option toDto(PartOption o) {
        return new AiPartsResponse.Option(o.productId(), o.name(), o.brand(), o.reference(), o.referenceMatch(),
                o.vehicleMatch(), o.offers().stream()
                        .map(offer -> new AiPartsResponse.Offer(offer.store(), offer.price(), offer.url()))
                        .toList());
    }
}
