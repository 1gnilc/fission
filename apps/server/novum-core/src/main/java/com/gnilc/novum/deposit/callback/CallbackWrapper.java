package com.gnilc.novum.deposit.callback;

import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;

/** 可重复读取且有界的 Provider callback 请求。 */
public class CallbackWrapper extends HttpServletRequestWrapper {
    public static final int MAX_BODY_BYTES = 64 * 1024;

    private final byte[] cachedBody;
    private final boolean truncated;

    public CallbackWrapper(HttpServletRequest request) throws IOException {
        super(request);
        ByteArrayOutputStream output = new ByteArrayOutputStream(MAX_BODY_BYTES + 1);
        byte[] buffer = new byte[4096];
        ServletInputStream requestInput = request.getInputStream();
        while (output.size() <= MAX_BODY_BYTES) {
            int remaining = MAX_BODY_BYTES + 1 - output.size();
            int read = requestInput.read(buffer, 0, Math.min(buffer.length, remaining));
            if (read == -1) {
                break;
            }
            output.write(buffer, 0, read);
        }
        byte[] body = output.toByteArray();
        this.truncated = body.length > MAX_BODY_BYTES;
        this.cachedBody = truncated
                ? java.util.Arrays.copyOf(body, MAX_BODY_BYTES)
                : body;
    }

    public byte[] getCachedBody() {
        return cachedBody.clone();
    }

    public boolean isTruncated() {
        return truncated;
    }

    @Override
    public ServletInputStream getInputStream() {
        ByteArrayInputStream input = new ByteArrayInputStream(cachedBody);
        return new ServletInputStream() {
            @Override
            public boolean isFinished() {
                return input.available() == 0;
            }

            @Override
            public boolean isReady() {
                return true;
            }

            @Override
            public void setReadListener(ReadListener readListener) {
                if (readListener == null) {
                    throw new IllegalArgumentException("ReadListener is required");
                }
            }

            @Override
            public int read() {
                return input.read();
            }
        };
    }

    @Override
    public BufferedReader getReader() {
        String encoding = getCharacterEncoding();
        Charset charset = encoding == null
                ? StandardCharsets.UTF_8 : Charset.forName(encoding);
        return new BufferedReader(new InputStreamReader(getInputStream(), charset));
    }
}
