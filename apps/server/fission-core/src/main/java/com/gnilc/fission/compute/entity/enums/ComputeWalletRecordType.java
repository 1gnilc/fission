package com.gnilc.fission.compute.entity.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

public enum ComputeWalletRecordType {
    TRANSFER_IN("TRANSFER_IN"), TRANSFER_OUT("TRANSFER_OUT"), EARNING("EARNING");
    @EnumValue @JsonValue
    private final String value;
    ComputeWalletRecordType(String value) { this.value = value; }
    @JsonCreator
    public static ComputeWalletRecordType fromValue(String value) {
        if (value == null) return null;
        for (var type : values()) if (type.value.equals(value)) return type;
        throw new IllegalArgumentException("Unsupported Compute Wallet record type");
    }
}
