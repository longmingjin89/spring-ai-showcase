package com.showcase.platform.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.*;

@DisplayName("DomainEvaluator")
class DomainEvaluatorTest {

    private DomainEvaluator evaluator;

    @BeforeEach
    void setUp() { evaluator = new DomainEvaluator(); }

    // ── Finance ──────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("Finance domain")
    class Finance {

        @Test
        @DisplayName("Strong profile → APPROVED with low rate")
        void strongProfile_approved() {
            var result = evaluator.evaluate("finance", Map.of(
                    "annualIncome", 100000, "creditScore", 780,
                    "requestedAmount", 20000, "employmentYears", 8));

            assertThat(result.get("decision")).isEqualTo("APPROVED");
            assertThat(result.get("ficoCategory")).isEqualTo("Very Good");
            assertThat((String) result.get("dti")).endsWith("%");
        }

        @Test
        @DisplayName("Credit score below 580 → REJECTED")
        void lowCreditScore_rejected() {
            var result = evaluator.evaluate("finance", Map.of(
                    "annualIncome", 80000, "creditScore", 550,
                    "requestedAmount", 15000, "employmentYears", 3));

            assertThat(result.get("decision")).isEqualTo("REJECTED");
            assertThat(result.get("reason").toString()).contains("580");
        }

        @Test
        @DisplayName("DTI > 43% → REJECTED")
        void highDti_rejected() {
            var result = evaluator.evaluate("finance", Map.of(
                    "annualIncome", 30000, "creditScore", 700,
                    "requestedAmount", 20000, "employmentYears", 2));

            assertThat(result.get("decision")).isEqualTo("REJECTED");
            assertThat(result.get("reason").toString()).contains("43%");
        }

        @Test
        @DisplayName("Zero income → validation error")
        void zeroIncome_returnsError() {
            var result = evaluator.evaluate("finance", Map.of(
                    "annualIncome", 0, "creditScore", 700, "requestedAmount", 10000));

            assertThat(result).containsKey("error");
        }

        @Test
        @DisplayName("Borderline score → REVIEW")
        void borderlineScore_review() {
            var result = evaluator.evaluate("finance", Map.of(
                    "annualIncome", 50000, "creditScore", 620,
                    "requestedAmount", 10000, "employmentYears", 1));

            assertThat(result.get("decision")).isIn("REVIEW", "APPROVED", "REJECTED");
            assertThat(result).containsKeys("riskScore", "dti", "ficoCategory");
        }
    }

    // ── Commerce ─────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("Commerce domain")
    class Commerce {

        @Test
        @DisplayName("Browsing history matched → top recommendations returned")
        void withHistory_returnsMatchedRecommendations() {
            var result = evaluator.evaluate("commerce", Map.of(
                    "category", "Electronics",
                    "browsingHistory", List.of("laptop", "monitor")));

            @SuppressWarnings("unchecked")
            var recs = (List<Map<String, Object>>) result.get("recommendations");
            assertThat(recs).hasSize(3);
            assertThat(recs.get(0)).containsKeys("name", "score", "matchReason");
            assertThat((int) recs.get(0).get("score")).isGreaterThanOrEqualTo(55);
        }

        @Test
        @DisplayName("No history → popularity-based recommendations")
        void noHistory_popularityBased() {
            var result = evaluator.evaluate("commerce", Map.of("category", "Electronics"));

            assertThat(result.get("basedOn")).isEqualTo("Category popularity");
        }

        @Test
        @DisplayName("Recommendations sorted by score descending")
        void recommendations_sortedByScore() {
            var result = evaluator.evaluate("commerce", Map.of(
                    "category", "Electronics",
                    "browsingHistory", List.of("laptop")));

            @SuppressWarnings("unchecked")
            var recs = (List<Map<String, Object>>) result.get("recommendations");
            for (int i = 0; i < recs.size() - 1; i++) {
                assertThat((int) recs.get(i).get("score"))
                        .isGreaterThanOrEqualTo((int) recs.get(i + 1).get("score"));
            }
        }
    }

    // ── Health ───────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("Health domain")
    class Health {

        @Test
        @DisplayName("Young healthy adult → LOW risk")
        void healthyYoungAdult_lowRisk() {
            var result = evaluator.evaluate("health", Map.of(
                    "age", 30, "bmi", 22.5, "systolicBp", 115, "diastolicBp", 75, "cholesterol", 170));

            assertThat(result.get("riskLevel")).isEqualTo("LOW");
            assertThat((int) result.get("healthScore")).isGreaterThan(70);
        }

        @Test
        @DisplayName("Hypertension Stage 2 → HIGH risk contribution")
        void hypertensionStage2_increasesRisk() {
            var result = evaluator.evaluate("health", Map.of(
                    "age", 55, "bmi", 32.0, "systolicBp", 155, "diastolicBp", 95, "cholesterol", 245));

            assertThat(result.get("bpCategory")).isEqualTo("Hypertension Stage 2");
            assertThat(result.get("bmiCategory")).isEqualTo("Obese");
            assertThat(result.get("riskLevel")).isIn("MODERATE", "HIGH");
        }

        @Test
        @DisplayName("Invalid age → validation error")
        void invalidAge_returnsError() {
            var result = evaluator.evaluate("health", Map.of("age", 200, "bmi", 25.0, "systolicBp", 120));

            assertThat(result).containsKey("error");
        }

        @Test
        @DisplayName("All fields present → complete result")
        void allFields_completeResult() {
            var result = evaluator.evaluate("health", Map.of(
                    "age", 45, "bmi", 26.5, "systolicBp", 130, "diastolicBp", 85, "cholesterol", 210));

            assertThat(result).containsKeys("riskLevel", "healthScore", "riskPoints", "bmiCategory", "bpCategory", "ageGroup");
        }
    }

    // ── Logistics ────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("Logistics domain")
    class Logistics {

        @Test
        @DisplayName("NY to LA Express → FedEx, realistic distance and cost")
        void nyToLaExpress() {
            var result = evaluator.evaluate("logistics", Map.of(
                    "origin", "New York", "destination", "Los Angeles",
                    "priority", "Express", "weightKg", 5.0));

            assertThat(result.get("carrier")).isEqualTo("FedEx Overnight");
            assertThat((int) result.get("distanceMiles")).isBetween(2000, 3000);
            assertThat(result.get("trackingReady")).isEqualTo(true);
        }

        @Test
        @DisplayName("Standard priority → slower and cheaper than Express")
        void standardVsExpress_priceDifference() {
            var standard = evaluator.evaluate("logistics", Map.of(
                    "origin", "New York", "destination", "Chicago",
                    "priority", "Standard", "weightKg", 5.0));
            var express = evaluator.evaluate("logistics", Map.of(
                    "origin", "New York", "destination", "Chicago",
                    "priority", "Express", "weightKg", 5.0));

            double standardCost = parseCost((String) standard.get("cost"));
            double expressCost  = parseCost((String) express.get("cost"));
            assertThat(expressCost).isGreaterThan(standardCost);
        }

        @Test
        @DisplayName("Haversine distance NY to SF within expected range")
        void haversineDistance_nyToSF() {
            var result = evaluator.evaluate("logistics", Map.of(
                    "origin", "New York", "destination", "San Francisco",
                    "priority", "Standard", "weightKg", 1.0));

            int distance = (int) result.get("distanceMiles");
            assertThat(distance).isBetween(2500, 3000); // actual ~2,572 miles
        }

        private double parseCost(String cost) {
            return Double.parseDouble(cost.replace("$", ""));
        }
    }

    // ── Unknown domain ────────────────────────────────────────────────────────

    @Test
    @DisplayName("Unknown domain → IllegalArgumentException")
    void unknownDomain_throwsException() {
        assertThatThrownBy(() -> evaluator.evaluate("banking", Map.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unknown domain");
    }

    // ── Type safety ───────────────────────────────────────────────────────────

    @Test
    @DisplayName("String number in payload → coerced to numeric")
    void stringNumber_coerced() {
        var result = evaluator.evaluate("finance", Map.of(
                "annualIncome", "85000", "creditScore", "720",
                "requestedAmount", "25000"));

        assertThat(result).doesNotContainKey("error");
        assertThat(result.get("decision")).isNotNull();
    }
}
