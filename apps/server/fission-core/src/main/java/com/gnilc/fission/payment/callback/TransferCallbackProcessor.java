package com.gnilc.fission.payment.callback;

public interface TransferCallbackProcessor {
    CallbackProcessingResult process(TransferCallback callback);
}
