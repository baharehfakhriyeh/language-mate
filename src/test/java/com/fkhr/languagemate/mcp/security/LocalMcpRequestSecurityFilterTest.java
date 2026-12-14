package com.fkhr.languagemate.mcp.security;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class LocalMcpRequestSecurityFilterTest {

    private final LocalMcpRequestSecurityFilter filter = new LocalMcpRequestSecurityFilter();

    @Test
    void givenLoopbackHostAndNoOrigin_whenFiltering_thenAllowsNativeMcpClient() throws Exception {
        MockHttpServletRequest request = request("127.0.0.1:8080", null);
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(200);
        verify(chain).doFilter(request, response);
    }

    @Test
    void givenLoopbackHostAndOrigin_whenFiltering_thenAllowsLocalBrowserClient() throws Exception {
        MockHttpServletRequest request = request("localhost:8080", "http://localhost:8080");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(200);
        verify(chain).doFilter(request, response);
    }

    @Test
    void givenNonLoopbackHost_whenFiltering_thenRejectsRequest() throws Exception {
        MockHttpServletRequest request = request("attacker.example:8080", null);
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(403);
        verifyNoInteractions(chain);
    }

    @Test
    void givenNonLoopbackOrigin_whenFiltering_thenRejectsRequest() throws Exception {
        MockHttpServletRequest request = request("127.0.0.1:8080", "http://attacker.example");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(403);
        verifyNoInteractions(chain);
    }

    @Test
    void givenActuatorReadinessPathWithoutLoopbackHost_whenFiltering_thenAllowsHealthProbe() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/actuator/health/readiness");
        request.setServletPath("/actuator/health/readiness");
        request.setServerPort(9091);
        FilterChain chain = mock(FilterChain.class);
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(200);
        verify(chain).doFilter(request, response);
    }

    @Test
    void givenNonHealthActuatorPathWithoutLoopbackHost_whenFiltering_thenRejectsRequest() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/actuator/env");
        FilterChain chain = mock(FilterChain.class);
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(403);
        verifyNoInteractions(chain);
    }

    private MockHttpServletRequest request(String host, String origin) {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/mcp");
        request.setServerName("127.0.0.1");
        request.setServerPort(8080);
        request.addHeader("Host", host);
        if (origin != null) {
            request.addHeader("Origin", origin);
        }
        return request;
    }
}
