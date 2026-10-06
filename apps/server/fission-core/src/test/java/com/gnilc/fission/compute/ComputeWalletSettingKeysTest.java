package com.gnilc.fission.compute;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.assertj.core.api.Assertions.*;
class ComputeWalletSettingKeysTest {
    @Test
    void computeWalletTiersCanonicalizeMoneyAndRatesWithoutRequiringRateProgression() {
        var key = ComputeWalletSettingKeys.EARNING_TIERS;
        assertThat(key.format(key.parse("""
                [{"minimumBalance":"200000","dailyEarningRate":"1.5"},{"minimumBalance":"0","dailyEarningRate":"2"}]
                """)))
                .isEqualTo("[{\"minimumBalance\":\"0.00\",\"dailyEarningRate\":\"2.00\"},{\"minimumBalance\":\"200000.00\",\"dailyEarningRate\":\"1.50\"}]");
        assertThat(key.parse("[]")).isEmpty();
    }

    @Test
    void computeWalletTiersRejectAmbiguousThresholdsAndInvalidFinancialInputs() {
        var key = ComputeWalletSettingKeys.EARNING_TIERS;
        for (String value : List.of(
                "null", "{}", "[null]",
                "[{\"minimumBalance\":\"0\",\"dailyEarningRate\":\"1\"},{\"minimumBalance\":\"0.00\",\"dailyEarningRate\":\"2\"}]",
                "[{\"minimumBalance\":\"-1\",\"dailyEarningRate\":\"1\"}]",
                "[{\"minimumBalance\":\"0.001\",\"dailyEarningRate\":\"1\"}]",
                "[{\"minimumBalance\":\"0\",\"dailyEarningRate\":\"100\"}]",
                "[{\"minimumBalance\":\"0\",\"dailyEarningRate\":\"1.001\"}]")) {
            assertThatIllegalArgumentException().as(value).isThrownBy(() -> key.parse(value));
        }
    }

}
