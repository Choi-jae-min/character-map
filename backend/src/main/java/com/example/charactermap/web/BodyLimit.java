package com.example.charactermap.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

/**
 * 요청 본문 크기 상한 (docs/load/body-limit.md). 보안 필터보다 먼저, 본문을 읽기 전에 막는다.
 * - 사진 올리기 PUT /api/snapshots/{id}/photo: 원본 바이트 그대로(raw body, multipart·base64 아님) → 2,000,000바이트.
 * - 그 밖의 API: JSON 연산 하나, 가입·로그인 등 → 64KiB. 가장 큰 정상 요청(인물 설명 2000자 연산)도 12KB 안쪽.
 * Content-Length가 상한보다 크면 본문을 읽지 않고 바로 413. Content-Length가 없거나(chunked) 거짓이면
 * 읽는 스트림이 상한을 넘는 순간 멈추고 413 (본문 전체를 메모리에 모은 뒤 재지 않는다).
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class BodyLimit extends OncePerRequestFilter {
    public static final int PHOTO_MAX = 2_000_000;
    public static final int API_MAX = 64 * 1024;
    private static final Pattern PHOTO = Pattern.compile("^/api/snapshots/[0-9]+/photo$");
    static final String EXCEEDED = BodyLimit.class.getName() + ".exceeded";

    /** 상한을 넘었다는 표시. ApiExceptionHandler가 413으로 바꾼다. */
    public static class TooLarge extends IOException {
        public TooLarge(long max) { super("요청 본문이 너무 커요 (" + max + "바이트까지)."); }
    }

    static long limitFor(HttpServletRequest req) {
        return PHOTO.matcher(req.getRequestURI()).matches() ? PHOTO_MAX : API_MAX;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        long max = limitFor(req);
        long declared = req.getContentLengthLong();
        if (declared > max) {
            reject(res, max);
            return;
        }
        Limited wrapped = new Limited(req, max);
        try {
            chain.doFilter(wrapped, res);
        } catch (ServletException | IOException | RuntimeException e) {
            // 본문을 읽다가 넘친 것이 처리되지 않고 올라온 경우 (예외 처리기를 거치지 않는 길)
            if (wrapped.exceeded && !res.isCommitted()) {
                res.reset();
                reject(res, max);
                return;
            }
            throw e;
        }
    }

    static void reject(HttpServletResponse res, long max) throws IOException {
        res.setStatus(HttpServletResponse.SC_REQUEST_ENTITY_TOO_LARGE);
        // 남은 본문을 받지 않고 연결을 닫는다 (Tomcat이 남은 본문을 끝까지 읽어 버리지 않게)
        res.setHeader("Connection", "close");
        res.setContentType("application/problem+json;charset=UTF-8");
        res.getWriter().write("{\"type\":\"about:blank\",\"title\":\"Content Too Large\",\"status\":413,"
                + "\"detail\":\"요청 본문이 너무 커요 (" + max + "바이트까지).\",\"code\":\"TOO_LARGE\"}");
        // 바로 보낸다: 서버가 남은 본문을 기다리기 전에 클라이언트가 413을 받게
        res.flushBuffer();
    }

    private static final class Limited extends HttpServletRequestWrapper {
        private final long max;
        private ServletInputStream in;
        volatile boolean exceeded;

        Limited(HttpServletRequest req, long max) {
            super(req);
            this.max = max;
        }

        @Override
        public ServletInputStream getInputStream() throws IOException {
            if (in == null) in = new Counting(super.getInputStream());
            return in;
        }

        @Override
        public BufferedReader getReader() throws IOException {
            String enc = getCharacterEncoding();
            Charset cs = enc == null ? StandardCharsets.UTF_8 : Charset.forName(enc);
            return new BufferedReader(new InputStreamReader(getInputStream(), cs));
        }

        private final class Counting extends ServletInputStream {
            private final ServletInputStream inner;
            private long count;

            Counting(ServletInputStream inner) { this.inner = inner; }

            private void add(long n) throws TooLarge {
                if (n > 0) count += n;
                if (count > max) {
                    exceeded = true;
                    setAttribute(EXCEEDED, max);
                    throw new TooLarge(max);
                }
            }

            @Override
            public int read() throws IOException {
                int b = inner.read();
                if (b >= 0) add(1);
                return b;
            }

            @Override
            public int read(byte[] buf, int off, int len) throws IOException {
                // 상한 + 1바이트까지만 읽는다: 넘친 것을 알자마자 멈춘다
                int n = inner.read(buf, off, (int) Math.min(len, Math.max(1, max - count + 1)));
                add(n);
                return n;
            }

            @Override public boolean isFinished() { return inner.isFinished(); }
            @Override public boolean isReady() { return inner.isReady(); }
            @Override public void setReadListener(ReadListener l) { inner.setReadListener(l); }
        }
    }
}
