package com.gnilc.novum.payment.callback;

public interface CollectionCallbackProcessor {
    CallbackProcessingResult process(CollectionCallback callback);
}
