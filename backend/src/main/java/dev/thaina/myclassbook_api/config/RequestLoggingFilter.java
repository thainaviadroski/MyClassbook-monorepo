package dev.thaina.myclassbook_api.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Tags every API request with correlation data (requestId, clientId, sessionId) in the MDC,
 * so all log lines of a request - and all requests of the same client/session - can be
 * grouped and ordered to reconstruct the sequence of events a user performed.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestLoggingFilter extends OncePerRequestFilter {

    public static final String REQUEST_ID_HEADER = "X-Request-Id";
    public static final String CLIENT_ID_HEADER = "X-Client-Id";
    public static final String SESSION_ID_HEADER = "X-Session-Id";

    public static final String MDC_REQUEST_ID = "requestId";
    public static final String MDC_CLIENT_ID = "clientId";
    public static final String MDC_SESSION_ID = "sessionId";

    private static final Logger log = LoggerFactory.getLogger(RequestLoggingFilter.class);

    // Only accept simple ids from headers, preventing log injection (newlines, control chars)
    private static final Pattern SAFE_ID = Pattern.compile("[A-Za-z0-9._:@-]{1,100}");

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String requestId = sanitize(request.getHeader(REQUEST_ID_HEADER));
        if (requestId == null) {
            requestId = UUID.randomUUID().toString();
        }
        String clientId = sanitize(request.getHeader(CLIENT_ID_HEADER));
        if (clientId == null) {
            clientId = "ip:" + resolveClientIp(request);
        }
        String sessionId = sanitize(request.getHeader(SESSION_ID_HEADER));

        MDC.put(MDC_REQUEST_ID, requestId);
        MDC.put(MDC_CLIENT_ID, clientId);
        if (sessionId != null) {
            MDC.put(MDC_SESSION_ID, sessionId);
        }
        response.setHeader(REQUEST_ID_HEADER, requestId);

        long start = System.nanoTime();
        String method = request.getMethod();
        String path = request.getRequestURI();
        log.info("event=REQUEST_STARTED method={} path={} query={}", method, path, request.getQueryString());
        try {
            filterChain.doFilter(request, response);
        } finally {
            long durationMs = (System.nanoTime() - start) / 1_000_000;
            int status = response.getStatus();
            if (status >= 500) {
                log.error("event=REQUEST_COMPLETED method={} path={} status={} durationMs={}", method, path, status, durationMs);
            } else if (status >= 400) {
                log.warn("event=REQUEST_COMPLETED method={} path={} status={} durationMs={}", method, path, status, durationMs);
            } else {
                log.info("event=REQUEST_COMPLETED method={} path={} status={} durationMs={}", method, path, status, durationMs);
            }
            MDC.remove(MDC_REQUEST_ID);
            MDC.remove(MDC_CLIENT_ID);
            MDC.remove(MDC_SESSION_ID);
        }
    }

    private String sanitize(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String trimmed = value.trim();
        return SAFE_ID.matcher(trimmed).matches() ? trimmed : null;
    }

    private String resolveClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (StringUtils.hasText(forwarded)) {
            String first = forwarded.split(",")[0].trim();
            String safe = sanitize(first);
            if (safe != null) {
                return safe;
            }
        }
        return request.getRemoteAddr();
    }
}
