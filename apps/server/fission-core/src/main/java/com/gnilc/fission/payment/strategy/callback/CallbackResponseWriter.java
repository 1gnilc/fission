package com.gnilc.fission.payment.strategy.callback;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** Provider Callback 的单次纯文本 ACK 写入器。 */
@Component
public final class CallbackResponseWriter {
    /** 写入前拒绝已提交响应，防止同一次 Callback 产生第二个 ACK。 */
    public void write(
            HttpServletResponse response,
            int status,
            String body) throws IOException {
        if (response.isCommitted()) {
            throw new IllegalStateException(
                    "Provider Callback response is already committed");
        }
        response.setStatus(status);
        response.setContentType("text/plain");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(body);
    }
}
