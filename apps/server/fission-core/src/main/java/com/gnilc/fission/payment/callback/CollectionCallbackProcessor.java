package com.gnilc.fission.payment.callback;

public interface CollectionCallbackProcessor {
    CallbackProcessingResult process(CollectionCallback callback);
}
