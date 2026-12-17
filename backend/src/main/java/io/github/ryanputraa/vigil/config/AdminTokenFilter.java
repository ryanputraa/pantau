package io.github.ryanputraa.vigil.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.UrlPathHelper;

/** Requires {@code Authorization: Bearer <token>} on the admin API. The status page and badges stay public. */
@Component
public class AdminTokenFilter extends OncePerRequestFilter {

    private final AdminToken token;

    public AdminTokenFilter(AdminToken token) {
        this.token = token;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        // Match on the path the way Spring MVC will see it: decoded, without ";params" and with "//" collapsed.
        // The raw request URI would let /api/%6Donitors or /api;x/monitors reach the admin API without a token.
        String path = UrlPathHelper.defaultInstance.getPathWithinApplication(request);
        return !(path.startsWith("/api/monitors") || path.startsWith("/api/incidents") || path.equals("/api/auth"));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (!token.matches(bearerToken(request.getHeader(HttpHeaders.AUTHORIZATION)))) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.getWriter().write("{\"error\":\"missing or wrong admin token\"}");
            return;
        }
        chain.doFilter(request, response);
    }

    /** The token from an {@code Authorization: Bearer <token>} header; the scheme name is case-insensitive. */
    static String bearerToken(String header) {
        if (header == null || !header.regionMatches(true, 0, "Bearer ", 0, 7)) {
            return null;
        }
        return header.substring(7).trim();
    }
}
