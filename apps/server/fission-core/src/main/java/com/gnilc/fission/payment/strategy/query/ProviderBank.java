package com.gnilc.fission.payment.strategy.query;

import lombok.Value;

/** One bank in the Provider's complete supported-bank list. */
@Value
public class ProviderBank {
    String bankCode;
    String name;
}
