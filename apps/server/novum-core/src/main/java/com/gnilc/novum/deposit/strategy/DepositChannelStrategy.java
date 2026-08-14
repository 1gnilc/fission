package com.gnilc.novum.deposit.strategy;

import com.gnilc.novum.deposit.entity.bo.DepositBo;
import com.gnilc.novum.deposit.entity.bo.DepositChannelBo;
import com.gnilc.novum.deposit.entity.bo.PaymentTransactionBo;
import com.gnilc.novum.deposit.callback.CallbackWrapper;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/** Provider-specific Deposit Channel Strategy。 */
public interface DepositChannelStrategy {
    boolean supportsInitiate(DepositChannelBo channel, DepositBo deposit);

    DepositInitiateResult initiate(
            DepositChannelBo channel,
            DepositBo deposit,
            PaymentTransactionBo transaction);

    boolean supportsCallback(CallbackWrapper request);

    void callback(CallbackWrapper request, HttpServletResponse response) throws IOException;
}
