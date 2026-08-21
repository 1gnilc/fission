package com.gnilc.novum.payment.callback;

public interface TransferCallbackProcessor {
    CallbackProcessingResult process(TransferCallback callback);
}
