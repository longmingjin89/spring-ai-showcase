package com.showcase.platform.service;

import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class DomainEvaluator {

    // ── Finance constants (FICO / CFPB underwriting guidelines) ──────────────
    private static final int    FICO_MIN             = 300;
    private static final int    FICO_MAX             = 850;
    private static final int    FICO_MIN_APPROVAL    = 580;   // CFPB subprime threshold
    private static final double DTI_MAX_PERCENT      = 43.0;  // QM rule (Dodd-Frank)
    private static final int    RISK_APPROVED        = 65;
    private static final int    RISK_REVIEW          = 45;
    private static final double RATE_PRIME           = 7.5;
    private static final double RATE_STANDARD        = 9.5;
    private static final double RATE_NEAR_PRIME      = 11.9;

    // ── Health constants (AHA/ACC & WHO guidelines) ───────────────────────────
    private static final int    AGE_SENIOR           = 65;
    private static final int    AGE_MIDDLE           = 55;
    private static final int    AGE_ADULT            = 45;
    private static final double BMI_OBESE            = 30.0;  // WHO Class I obesity
    private static final double BMI_OVERWEIGHT       = 25.0;  // WHO overweight
    private static final int    BP_CRISIS_SYSTOLIC   = 180;   // AHA hypertensive crisis
    private static final int    BP_STAGE2_SYSTOLIC   = 140;   // AHA Stage 2
    private static final int    BP_STAGE1_SYSTOLIC   = 130;   // AHA Stage 1
    private static final int    BP_ELEVATED_SYSTOLIC = 120;   // AHA elevated
    private static final int    CHOL_HIGH            = 240;   // AHA high
    private static final int    CHOL_BORDERLINE      = 200;   // AHA borderline
    private static final int    RISK_HIGH_THRESHOLD  = 7;
    private static final int    RISK_MOD_THRESHOLD   = 4;

    // ── Logistics constants ───────────────────────────────────────────────────
    private static final double LOGISTICS_BASE_RATE_PER_MILE = 0.02;  // $/mile
    private static final double EXPRESS_MULTIPLIER   = 3.0;
    private static final double PRIORITY_MULTIPLIER  = 1.8;
    private static final double EXPRESS_MPD          = 1200.0; // miles per day
    private static final double PRIORITY_MPD         = 700.0;
    private static final double STANDARD_MPD         = 400.0;
    private static final double WEIGHT_RATE_PER_KG   = 0.5;   // $/kg

    public Map<String, Object> evaluate(String domain, Map<String, Object> payload) {
        return switch (domain.toLowerCase()) {
            case "finance"   -> evaluateFinance(payload);
            case "commerce"  -> evaluateCommerce(payload);
            case "health"    -> evaluateHealth(payload);
            case "logistics" -> evaluateLogistics(payload);
            default          -> throw new IllegalArgumentException("Unknown domain: " + domain);
        };
    }

    // ── Finance ──────────────────────────────────────────────────────────────
    // Simulates a credit underwriting model (FICO-aligned)
    private Map<String, Object> evaluateFinance(Map<String, Object> p) {
        double income        = toDouble(p, "annualIncome", 0);
        int    creditScore   = toInt(p, "creditScore", 0);
        double requestedAmt  = toDouble(p, "requestedAmount", 0);
        int    employYears   = toInt(p, "employmentYears", 2);

        if (income <= 0) return Map.of("error", "annualIncome must be positive");
        if (creditScore < FICO_MIN || creditScore > FICO_MAX)
            return Map.of("error", "creditScore must be " + FICO_MIN + "–" + FICO_MAX);

        double dti = (requestedAmt / 12) / (income / 12) * 100;

        // Risk score (0–100): FICO 0–50, DTI 0–30, Employment 0–20
        int ficoScore   = (creditScore - FICO_MIN) / 11;
        int dtiScore    = (int) Math.max(0, 30 - dti * 0.7);
        int employScore = Math.min(employYears, 5) * 4;
        int riskScore   = ficoScore + dtiScore + employScore;

        String decision;
        String reason;
        if (creditScore < FICO_MIN_APPROVAL) {
            decision = "REJECTED"; reason = "Credit score below minimum threshold (" + FICO_MIN_APPROVAL + ")";
        } else if (dti > DTI_MAX_PERCENT) {
            decision = "REJECTED"; reason = "Debt-to-income ratio exceeds " + DTI_MAX_PERCENT + "% guideline (QM rule)";
        } else if (riskScore >= RISK_APPROVED) {
            decision = "APPROVED"; reason = "Strong credit profile";
        } else if (riskScore >= RISK_REVIEW) {
            decision = "REVIEW"; reason = "Manual underwriter review required";
        } else {
            decision = "REJECTED"; reason = "Insufficient credit profile";
        }

        double rate = decision.equals("APPROVED")
                ? (riskScore >= 80 ? RATE_PRIME : riskScore >= RISK_APPROVED ? RATE_STANDARD : RATE_NEAR_PRIME)
                : 0.0;

        return Map.of(
                "decision",      decision,
                "riskScore",     riskScore,
                "dti",           String.format("%.1f%%", dti),
                "interestRate",  decision.equals("APPROVED") ? rate + "%" : "N/A",
                "reason",        reason,
                "ficoCategory",  ficoCategory(creditScore)
        );
    }

    private String ficoCategory(int score) {
        if (score >= 800) return "Exceptional";
        if (score >= 740) return "Very Good";
        if (score >= 670) return "Good";
        if (score >= 580) return "Fair";
        return "Poor";
    }

    // ── Commerce ─────────────────────────────────────────────────────────────
    // Content-based filtering: scores products by overlap with browsing history
    private Map<String, Object> evaluateCommerce(Map<String, Object> p) {
        String category = toString(p, "category", "General");
        List<String> history = toStringList(p, "browsingHistory");

        // Product catalog (static for demo — in prod this hits a DB/search index)
        List<Map<String, Object>> catalog = buildCatalog(category);

        // Score each product by keyword match against browsing history
        List<Map<String, Object>> scored = catalog.stream().map(product -> {
            String name = (String) product.get("name");
            long matches = history.stream()
                    .filter(h -> name.toLowerCase().contains(h.toLowerCase()) ||
                                 h.toLowerCase().contains(category.toLowerCase()))
                    .count();
            int score = (int) Math.min(99, 55 + matches * 15 + (int)(Math.random() * 5));
            Map<String, Object> r = new LinkedHashMap<>(product);
            r.put("score", score);
            r.put("matchReason", matches > 0 ? "Based on browsing: " + history : "Popular in " + category);
            return r;
        })
        .sorted(Comparator.comparingInt((Map<String, Object> m) -> (int) m.get("score")).reversed())
        .limit(3)
        .collect(Collectors.toList());

        return Map.of(
                "recommendations", scored,
                "basedOn", history.isEmpty() ? "Category popularity" : history.size() + " browsing signals",
                "category", category
        );
    }

    private List<Map<String, Object>> buildCatalog(String category) {
        String cat = category.toLowerCase();
        if (cat.contains("electron")) {
            return List.of(
                    Map.of("name", "MacBook Pro 14\"", "price", "$1,999", "rating", 4.8),
                    Map.of("name", "Dell XPS 15", "price", "$1,499", "rating", 4.6),
                    Map.of("name", "LG UltraWide Monitor", "price", "$699", "rating", 4.7),
                    Map.of("name", "Logitech MX Master 3", "price", "$99", "rating", 4.9),
                    Map.of("name", "Samsung 4K Monitor", "price", "$549", "rating", 4.5)
            );
        }
        return List.of(
                Map.of("name", "Top " + category + " Product A", "price", "$299", "rating", 4.7),
                Map.of("name", "Popular " + category + " Item B", "price", "$199", "rating", 4.5),
                Map.of("name", "Best-Seller " + category + " C", "price", "$149", "rating", 4.3),
                Map.of("name", "Premium " + category + " D", "price", "$399", "rating", 4.8)
        );
    }

    // ── Health ───────────────────────────────────────────────────────────────
    // WHO/AHA-aligned risk stratification
    private Map<String, Object> evaluateHealth(Map<String, Object> p) {
        int    age       = toInt(p, "age", 0);
        double bmi       = toDouble(p, "bmi", 0);
        int    systolic  = toInt(p, "systolicBp", 0);
        int    diastolic = toInt(p, "diastolicBp", 80);
        int    cholesterol = toInt(p, "cholesterol", 180);

        if (age < 1 || age > 120) return Map.of("error", "age must be 1–120");
        if (bmi < 10 || bmi > 70)  return Map.of("error", "bmi must be 10–70");

        int riskPoints = 0;

        // Age risk (AHA/ACC ASCVD guidelines)
        if (age >= AGE_SENIOR)       riskPoints += 3;
        else if (age >= AGE_MIDDLE)  riskPoints += 2;
        else if (age >= AGE_ADULT)   riskPoints += 1;

        // BMI (WHO classification)
        if (bmi >= 35)               riskPoints += 3;
        else if (bmi >= BMI_OBESE)   riskPoints += 2;
        else if (bmi >= BMI_OVERWEIGHT) riskPoints += 1;

        // Blood pressure (AHA hypertension stages)
        if (systolic >= BP_CRISIS_SYSTOLIC || diastolic >= 120)       riskPoints += 4;
        else if (systolic >= BP_STAGE2_SYSTOLIC || diastolic >= 90)   riskPoints += 3;
        else if (systolic >= BP_STAGE1_SYSTOLIC || diastolic >= 80)   riskPoints += 2;
        else if (systolic >= BP_ELEVATED_SYSTOLIC)                    riskPoints += 1;

        // Cholesterol (AHA)
        if (cholesterol >= CHOL_HIGH)        riskPoints += 3;
        else if (cholesterol >= CHOL_BORDERLINE) riskPoints += 1;

        String riskLevel   = riskPoints >= RISK_HIGH_THRESHOLD ? "HIGH"
                           : riskPoints >= RISK_MOD_THRESHOLD  ? "MODERATE" : "LOW";
        String bmiCategory = bmi >= BMI_OBESE      ? "Obese"
                           : bmi >= BMI_OVERWEIGHT ? "Overweight"
                           : bmi >= 18.5           ? "Normal" : "Underweight";
        String bpCategory  = systolic >= BP_STAGE2_SYSTOLIC  ? "Hypertension Stage 2"
                           : systolic >= BP_STAGE1_SYSTOLIC  ? "Hypertension Stage 1"
                           : systolic >= BP_ELEVATED_SYSTOLIC ? "Elevated" : "Normal";
        int healthScore = Math.max(0, 100 - (riskPoints * 10));

        return Map.of(
                "riskLevel",    riskLevel,
                "healthScore",  healthScore,
                "riskPoints",   riskPoints,
                "bmiCategory",  bmiCategory,
                "bpCategory",   bpCategory,
                "ageGroup",     age < 40 ? "Young Adult" : age < 60 ? "Middle Age" : "Senior"
        );
    }

    // ── Logistics ────────────────────────────────────────────────────────────
    // Distance-based pricing with real US city distance matrix
    private Map<String, Object> evaluateLogistics(Map<String, Object> p) {
        String origin      = toString(p, "origin", "New York");
        String destination = toString(p, "destination", "Los Angeles");
        String priority    = toString(p, "priority", "Standard");
        double weightKg    = toDouble(p, "weightKg", 5.0);

        double distanceMiles = estimateDistance(origin, destination);
        double baseRate = distanceMiles * LOGISTICS_BASE_RATE_PER_MILE;

        double multiplier = switch (priority.toLowerCase()) {
            case "express"  -> EXPRESS_MULTIPLIER;
            case "priority" -> PRIORITY_MULTIPLIER;
            default         -> 1.0;
        };

        double estimatedDays = switch (priority.toLowerCase()) {
            case "express"  -> Math.max(1, distanceMiles / EXPRESS_MPD);
            case "priority" -> Math.max(2, distanceMiles / PRIORITY_MPD);
            default         -> Math.max(3, distanceMiles / STANDARD_MPD);
        };

        double cost = Math.round((baseRate * multiplier + weightKg * WEIGHT_RATE_PER_KG) * 100.0) / 100.0;
        String carrier = priority.equalsIgnoreCase("express") ? "FedEx Overnight"
                       : priority.equalsIgnoreCase("priority") ? "UPS 2-Day"
                       : "USPS Ground";

        return Map.of(
                "route",          origin + " → " + destination,
                "distanceMiles",  (int) distanceMiles,
                "estimatedDays",  String.format("%.1f", estimatedDays),
                "cost",           "$" + cost,
                "carrier",        carrier,
                "priority",       priority,
                "weightKg",       weightKg,
                "trackingReady",  true
        );
    }

    private static final Map<String, double[]> CITY_COORDS = Map.ofEntries(
            Map.entry("New York",      new double[]{40.71, -74.01}),
            Map.entry("Los Angeles",   new double[]{34.05, -118.24}),
            Map.entry("Chicago",       new double[]{41.88, -87.63}),
            Map.entry("Houston",       new double[]{29.76, -95.37}),
            Map.entry("Phoenix",       new double[]{33.45, -112.07}),
            Map.entry("Philadelphia",  new double[]{39.95, -75.17}),
            Map.entry("San Antonio",   new double[]{29.42, -98.49}),
            Map.entry("Dallas",        new double[]{32.78, -96.80}),
            Map.entry("San Francisco", new double[]{37.77, -122.42}),
            Map.entry("Miami",         new double[]{25.77, -80.19})
    );

    private double estimateDistance(String from, String to) {
        double[] a = findCoords(from);
        double[] b = findCoords(to);
        // Haversine formula (simplified)
        double lat = Math.toRadians(b[0] - a[0]);
        double lon = Math.toRadians(b[1] - a[1]);
        double h = Math.sin(lat/2) * Math.sin(lat/2)
                 + Math.cos(Math.toRadians(a[0])) * Math.cos(Math.toRadians(b[0]))
                 * Math.sin(lon/2) * Math.sin(lon/2);
        return 3959 * 2 * Math.atan2(Math.sqrt(h), Math.sqrt(1-h)); // miles
    }

    private double[] findCoords(String city) {
        return CITY_COORDS.entrySet().stream()
                .filter(e -> city.toLowerCase().contains(e.getKey().toLowerCase()))
                .map(Map.Entry::getValue)
                .findFirst()
                .orElse(new double[]{39.5, -98.35}); // US geographic center default
    }

    // ── Type-safe helpers ─────────────────────────────────────────────────────

    private double toDouble(Map<String, Object> p, String key, double def) {
        Object v = p.get(key);
        if (v instanceof Number n) return n.doubleValue();
        if (v instanceof String s) { try { return Double.parseDouble(s); } catch (NumberFormatException ignored) {} }
        return def;
    }

    private int toInt(Map<String, Object> p, String key, int def) {
        Object v = p.get(key);
        if (v instanceof Number n) return n.intValue();
        if (v instanceof String s) { try { return Integer.parseInt(s); } catch (NumberFormatException ignored) {} }
        return def;
    }

    private String toString(Map<String, Object> p, String key, String def) {
        Object v = p.get(key);
        return v instanceof String s ? s : def;
    }

    @SuppressWarnings("unchecked")
    private List<String> toStringList(Map<String, Object> p, String key) {
        Object v = p.get(key);
        if (v instanceof List<?> list) {
            return list.stream()
                    .filter(item -> item instanceof String)
                    .map(item -> (String) item)
                    .collect(Collectors.toList());
        }
        return new ArrayList<>();
    }
}
