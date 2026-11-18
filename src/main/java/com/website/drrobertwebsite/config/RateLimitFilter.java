package com.website.drrobertwebsite.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class RateLimitFilter extends OncePerRequestFilter {

    // Store request counts per IP address
    private final Map<String, RequestData> requestCounts = new ConcurrentHashMap<>();

    // Config: Max 5 requests per 1 minute (60,000 ms)
    private static final int MAX_REQUESTS_PER_MINUTE = 5;
    private static final long TIME_WINDOW_MS = 60_000;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        String path = request.getRequestURI();

        // Only apply rate limiting to the payment initiation endpoint
        if (path.startsWith("/api/v1/payment/initiate")) {
            String clientIp = getClientIp(request);

            // Clean up old entries occasionally to prevent memory leaks (simple garbage collection)
            if (requestCounts.size() > 10000) {
                requestCounts.clear();
            }

            long now = System.currentTimeMillis();
            RequestData data = requestCounts.computeIfAbsent(clientIp, k -> new RequestData(now));

            synchronized (data) {
                if (now - data.startTime > TIME_WINDOW_MS) {
                    // Reset window
                    data.startTime = now;
                    data.count = 1;
                } else {
                    data.count++;
                }

                if (data.count > MAX_REQUESTS_PER_MINUTE) {
                    response.setStatus(429); // Too Many Requests
                    response.setContentType("application/json");
                    response.getWriter().write("{\"error\": \"Too many payment attempts. Please wait a minute and try again.\"}");
                    return; // Block the request
                }
            }
        }

        filterChain.doFilter(request, response);
    }

    private String getClientIp(HttpServletRequest request) {
        String xfHeader = request.getHeader("X-Forwarded-For");
        if (xfHeader == null || xfHeader.isEmpty()) {
            return request.getRemoteAddr();
        }
        return xfHeader.split(",")[0]; // Get the original client IP behind Railway's proxy
    }

    private static class RequestData {
        long startTime;
        int count;

        RequestData(long startTime) {
            this.startTime = startTime;
            this.count = 1;
        }
    }
}