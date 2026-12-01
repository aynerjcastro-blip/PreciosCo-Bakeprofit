package com.comprasco.bakeprofit.ai.parts;

import java.io.IOException;
import java.time.Year;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Component;

import com.comprasco.bakeprofit.ai.client.GeminiClient;
import com.comprasco.bakeprofit.ai.dto.AiMessage;
import com.comprasco.bakeprofit.ai.prompt.SectionPrompt;
import com.comprasco.bakeprofit.ai.text.SearchText;
import com.fasterxml.jackson.databind.JsonNode;

/**
 * Primer paso del asistente de repuestos: Gemini lee la conversación y devuelve en JSON la
 * pieza, los términos para buscarla, el vehículo y la referencia, si el usuario la dio.
 */
@Component
public class PartRequestExtractor {

    static final int MAX_SEARCH_TERMS = 3;
    private static final int MAX_TEXT_LENGTH = 60;
    /** Años razonables de un automóvil: fuera de este rango el año se descarta. */
    private static final int MIN_YEAR = 1950;

    private static final Map<String, Object> SCHEMA = Map.of(
            "type", "OBJECT",
            "properties", Map.of(
                    "isPartsRequest", Map.of("type", "BOOLEAN"),
                    "part", Map.of("type", "STRING"),
                    "searchTerms", Map.of("type", "ARRAY", "items", Map.of("type", "STRING")),
                    "make", Map.of("type", "STRING"),
                    "model", Map.of("type", "STRING"),
                    "year", Map.of("type", "INTEGER"),
                    "reference", Map.of("type", "STRING")),
            "required", List.of("isPartsRequest", "part", "searchTerms", "make", "model", "year", "reference"));

    private final GeminiClient geminiClient;

    public PartRequestExtractor(GeminiClient geminiClient) {
        this.geminiClient = geminiClient;
    }

    public PartRequest extract(List<AiMessage> messages) throws IOException, InterruptedException {
        return parse(geminiClient.generateJson(SectionPrompt.PARTS_EXTRACTION, messages, SCHEMA));
    }

    /** Convierte y sanea: textos recortados, términos sin repetir y año fuera de rango = 0. */
    static PartRequest parse(JsonNode json) {
        boolean parts = json.path("isPartsRequest").asBoolean(false);

        Set<String> terms = new LinkedHashSet<>();
        for (JsonNode t : json.path("searchTerms")) {
            String term = SearchText.normalize(t.asText(""));
            if (!term.isEmpty() && term.length() <= MAX_TEXT_LENGTH) {
                terms.add(term);
            }
            if (terms.size() == MAX_SEARCH_TERMS) {
                break;
            }
        }

        int year = json.path("year").asInt(0);
        if (year < MIN_YEAR || year > Year.now().getValue() + 1) {
            year = 0;
        }

        return new PartRequest(parts, text(json, "part"), List.copyOf(terms), text(json, "make"),
                text(json, "model"), year, text(json, "reference"));
    }

    private static String text(JsonNode json, String field) {
        String value = json.path(field).asText("").strip();
        return value.length() > MAX_TEXT_LENGTH ? value.substring(0, MAX_TEXT_LENGTH) : value;
    }
}
