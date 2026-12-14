package com.fkhr.languagemate.mcp.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;
import java.util.Set;

/** Restricts the local MCP endpoint to loopback Host and browser Origin values. */
@Component
public class LocalMcpRequestSecurityFilter extends OncePerRequestFilter {

    private static final Set<String> LOOPBACK_HOSTS = Set.of("localhost", "127.0.0.1");
    private static final Set<String> ACTUATOR_HEALTH_PATHS = Set.of(
            "/actuator/health",
            "/actuator/health/liveness",
            "/actuator/health/readiness");

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return ACTUATOR_HEALTH_PATHS.contains(request.getServletPath());
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        if (!isLoopbackHost(request) || !isAllowedOrigin(request)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "MCP endpoint accepts local requests only.");
            return;
        }
        filterChain.doFilter(request, response);
    }

    private boolean isLoopbackHost(HttpServletRequest request) {
        String hostHeader = request.getHeader("Host");
        if (hostHeader == null || hostHeader.isBlank()) {
            return false;
        }
        try {
            URI host = new URI("http://" + hostHeader);
            return host.getHost() != null
                    && LOOPBACK_HOSTS.contains(host.getHost().toLowerCase(Locale.ROOT))
                    && (host.getPort() == -1 || host.getPort() == request.getServerPort())
                    && host.getRawPath().isEmpty()
                    && host.getRawQuery() == null
                    && host.getRawFragment() == null
                    && host.getUserInfo() == null;
        } catch (URISyntaxException | NullPointerException invalidHost) {
            return false;
        }
    }

    private boolean isAllowedOrigin(HttpServletRequest request) {
        String originHeader = request.getHeader("Origin");
        if (originHeader == null) {
            return true;
        }
        try {
            URI origin = new URI(originHeader);
            return "http".equalsIgnoreCase(origin.getScheme())
                    && LOOPBACK_HOSTS.contains(origin.getHost().toLowerCase(Locale.ROOT))
                    && origin.getPort() == request.getServerPort()
                    && origin.getRawPath().isEmpty()
                    && origin.getRawQuery() == null
                    && origin.getRawFragment() == null
                    && origin.getUserInfo() == null;
        } catch (URISyntaxException | NullPointerException invalidOrigin) {
            return false;
        }
    }
}
