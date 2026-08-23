package com.gnilc.fission.market.entity.enums;

import com.fasterxml.jackson.annotation.JsonValue;

import lombok.Getter;

@Getter
public enum ProductOrderStatus {
    IN_PROGRESS("IN_PROGRESS"),
    EXPIRED("EXPIRED");

    @JsonValue
    private final String value;

    ProductOrderStatus(String value) {
        this.value = value;
    }
}
