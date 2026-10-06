package com.gnilc.fission.compute;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gnilc.fission.compute.entity.ComputeWalletEarningTier;
import com.gnilc.fission.setting.SettingKey;
import com.gnilc.fission.utils.DecimalRules;
import com.gnilc.fission.utils.FinancialAmountRules;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.regex.Pattern;
@Configuration(proxyBeanMethods = false)
public class ComputeWalletSettingKeys {
    private static final ObjectMapper JSON = new ObjectMapper().enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
    private static final Pattern DECIMAL = Pattern.compile("(?:0|[1-9][0-9]*)(?:\\.[0-9]{1,2}0*)?");
    public static final SettingKey<List<ComputeWalletEarningTier>> EARNING_TIERS = new SettingKey<>(
            "COMPUTE_WALLET_EARNING_TIERS", ComputeWalletSettingKeys::parseComputeWalletTiers,
            ComputeWalletSettingKeys::formatComputeWalletTiers, Set.of("COMPUTE_WALLET_EARNING_RATE"));
    @Bean public SettingKey<List<ComputeWalletEarningTier>> computeWalletEarningTiers() { return EARNING_TIERS; }
    private static List<ComputeWalletEarningTier> parseComputeWalletTiers(String value) {
        if (value == null) throw new IllegalArgumentException("Compute Wallet tiers are required");
        try {
            return canonicalComputeWalletTiers(JSON.readValue(value, new TypeReference<>() {}));
        } catch (JsonProcessingException exception) {
            throw new IllegalArgumentException("Invalid Compute Wallet tiers", exception);
        }
    }

    private static String formatComputeWalletTiers(List<ComputeWalletEarningTier> tiers) {
        try {
            return JSON.writeValueAsString(canonicalComputeWalletTiers(tiers));
        } catch (JsonProcessingException exception) {
            throw new IllegalArgumentException("Invalid Compute Wallet tiers", exception);
        }
    }

    private static List<ComputeWalletEarningTier> canonicalComputeWalletTiers(List<ComputeWalletEarningTier> tiers) {
        if (tiers == null) throw new IllegalArgumentException("Compute Wallet tiers are required");
        Set<BigDecimal> thresholds = new TreeSet<>();
        List<ComputeWalletEarningTier> result = new ArrayList<>();
        for (ComputeWalletEarningTier tier : tiers) {
            if (tier == null) throw new IllegalArgumentException("Invalid Compute Wallet tier");
            BigDecimal minimum = parseAmount(tier.getMinimumBalance());
            BigDecimal rate = parsePercentage(tier.getDailyEarningRate());
            if (!thresholds.add(minimum)) throw new IllegalArgumentException("Duplicate Compute Wallet threshold");
            result.add(new ComputeWalletEarningTier(formatAmount(minimum), formatPercentage(rate)));
        }
        result.sort(Comparator.comparing(tier -> new BigDecimal(tier.getMinimumBalance())));
        return List.copyOf(result);
    }


    private static BigDecimal parseAmount(String value) {
        if (value == null || !DECIMAL.matcher(value).matches()) throw new IllegalArgumentException("Invalid Compute Wallet threshold");
        BigDecimal amount = new BigDecimal(value);
        if (!FinancialAmountRules.hasAtMostStorageScale(amount) || !DecimalRules.hasAtMostTwoDecimalPlaces(amount)) throw new IllegalArgumentException("Invalid Compute Wallet threshold");
        return amount.setScale(2, RoundingMode.UNNECESSARY);
    }
    private static String formatAmount(BigDecimal value) { return value.toPlainString(); }
    private static BigDecimal parsePercentage(String value) {
        if (value == null || !DECIMAL.matcher(value).matches()) throw new IllegalArgumentException("Invalid Compute Wallet percentage");
        BigDecimal rate = new BigDecimal(value);
        if (rate.compareTo(new BigDecimal("100")) >= 0 || !DecimalRules.hasAtMostTwoDecimalPlaces(rate)) throw new IllegalArgumentException("Invalid Compute Wallet percentage");
        return rate.setScale(2, RoundingMode.UNNECESSARY);
    }
    private static String formatPercentage(BigDecimal value) { return value.toPlainString(); }
}
