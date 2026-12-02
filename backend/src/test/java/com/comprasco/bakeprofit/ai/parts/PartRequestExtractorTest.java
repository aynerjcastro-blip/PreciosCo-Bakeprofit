package com.comprasco.bakeprofit.ai.parts;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.ObjectMapper;

class PartRequestExtractorTest {

    private static PartRequest parse(String json) throws Exception {
        return PartRequestExtractor.parse(new ObjectMapper().readTree(json));
    }

    @Test
    void normalizesTermsAndKeepsTheVehicle() throws Exception {
        PartRequest request = parse("""
                {"isPartsRequest": true, "part": "pastillas de freno",
                 "searchTerms": ["Pastilla Freno Delantera", "pastilla freno", "pastilla freno", "x", "y"],
                 "make": "Chevrolet", "model": "Spark GT", "year": 2015, "reference": ""}""");

        assertThat(request.searchTerms()).containsExactly("pastilla freno delantera", "pastilla freno", "x");
        assertThat(request.vehicle()).isEqualTo("Chevrolet Spark GT 2015");
        assertThat(request.hasPart()).isTrue();
        assertThat(request.hasReference()).isFalse();
    }

    @Test
    void anImpossibleYearIsDropped() throws Exception {
        PartRequest request = parse("""
                {"isPartsRequest": true, "part": "filtro", "searchTerms": ["filtro"],
                 "make": "", "model": "", "year": 3015, "reference": "PE01-14-302A"}""");

        assertThat(request.year()).isZero();
        assertThat(request.hasVehicle()).isFalse();
        assertThat(request.reference()).isEqualTo("PE01-14-302A");
    }

    @Test
    void missingFieldsAreEmpty() throws Exception {
        PartRequest request = parse("{}");

        assertThat(request.partsRequest()).isFalse();
        assertThat(request.hasPart()).isFalse();
        assertThat(request.vehicle()).isEmpty();
    }
}
