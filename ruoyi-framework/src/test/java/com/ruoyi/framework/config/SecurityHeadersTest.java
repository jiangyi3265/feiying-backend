package com.ruoyi.framework.config;

import java.util.Collections;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.servlet.Filter;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.security.web.header.HeaderWriterFilter;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;
import com.ruoyi.framework.config.properties.PermitAllUrlProperties;
import com.ruoyi.framework.security.filter.JwtAuthenticationTokenFilter;
import com.ruoyi.framework.security.handle.AuthenticationEntryPointImpl;
import com.ruoyi.framework.security.handle.LogoutSuccessHandlerImpl;
import com.ruoyi.framework.web.service.TokenService;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Tests the production SecurityConfig and real servlet security filter chain.
 * This verifies the official eager-header workaround, not an exploit reproduction.
 */
class SecurityHeadersTest
{
    private AnnotationConfigWebApplicationContext context;
    private FilterChainProxy security;

    @BeforeEach
    void startContext()
    {
        context = new AnnotationConfigWebApplicationContext();
        context.setServletContext(new MockServletContext());
        context.addBeanFactoryPostProcessor(factory -> {
            // Register fully initialized external-service doubles; Spring must not
            // populate their inherited production @Value/Redis dependencies.
            factory.registerSingleton("tokenService", mock(TokenService.class));
            factory.registerSingleton("logoutSuccessHandler", mock(LogoutSuccessHandlerImpl.class));
            PermitAllUrlProperties properties = mock(PermitAllUrlProperties.class);
            when(properties.getUrls()).thenReturn(Collections.singletonList("/qa/**"));
            factory.registerSingleton("permitAllUrlProperties", properties);
        });
        context.register(SecurityConfig.class, Fixtures.class);
        context.refresh();
        security = context.getBean("springSecurityFilterChain", FilterChainProxy.class);
    }

    @AfterEach
    void closeContext()
    {
        SecurityContextHolder.clearContext();
        if (context != null) context.close();
    }

    private MockHttpServletRequest request(String path)
    {
        MockHttpServletRequest request = new MockHttpServletRequest(context.getServletContext(), "GET", path);
        request.setServletPath(path);
        return request;
    }

    private void assertProtection(HttpServletResponse response)
    {
        assertEquals("nosniff", response.getHeader("X-Content-Type-Options"));
        assertEquals("SAMEORIGIN", response.getHeader("X-Frame-Options"));
    }

    @Test
    void registersOneHeaderWriterBeforeApplicationAuthentication()
    {
        java.util.List<Filter> filters = security.getFilters("/qa/headers");
        assertEquals(1, filters.stream().filter(HeaderWriterFilter.class::isInstance).count());
        int headers = -1, authentication = -1;
        for (int i = 0; i < filters.size(); i++)
        {
            if (filters.get(i) instanceof HeaderWriterFilter) headers = i;
            if (filters.get(i) instanceof JwtAuthenticationTokenFilter) authentication = i;
        }
        assertTrue(headers >= 0 && authentication > headers);
    }

    @Test
    void writesProtectionBeforeDownstreamCommits() throws Exception
    {
        MockHttpServletResponse response = new MockHttpServletResponse();
        security.doFilter(request("/qa/headers"), response, (req, res) -> {
            assertProtection((HttpServletResponse) res);
            res.getWriter().write("committed response");
            res.flushBuffer();
        });
        assertTrue(response.isCommitted());
        assertProtection(response);
        assertEquals("committed response", response.getContentAsString());
    }

    @Test
    void writesProtectionBeforeDownstreamException()
    {
        MockHttpServletResponse response = new MockHttpServletResponse();
        ServletException failure = assertThrows(ServletException.class, () ->
            security.doFilter(request("/qa/headers"), response, (req, res) -> {
                assertProtection((HttpServletResponse) res);
                throw new ServletException("controlled downstream error");
            }));
        assertEquals("controlled downstream error", failure.getMessage());
        assertProtection(response);
    }

    @Test
    void applicationCanOverrideOneHeaderWithoutRemovingOtherProtection() throws Exception
    {
        MockHttpServletResponse response = new MockHttpServletResponse();
        security.doFilter(request("/qa/headers"), response, (req, res) -> {
            HttpServletResponse http = (HttpServletResponse) res;
            assertProtection(http);
            http.setHeader("X-Frame-Options", "DENY");
            http.setHeader("Cache-Control", "private, no-store");
            res.flushBuffer();
        });
        assertEquals("DENY", response.getHeader("X-Frame-Options"));
        assertEquals("nosniff", response.getHeader("X-Content-Type-Options"));
        assertEquals("private, no-store", response.getHeader("Cache-Control"));
    }

    @Test
    void anonymousPrivateRequestStillRejectsWithProtection() throws Exception
    {
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean reachedHandler = new AtomicBoolean();
        security.doFilter(request("/qa-private"), response, (req, res) -> reachedHandler.set(true));
        assertFalse(reachedHandler.get());
        assertEquals(401, response.getStatus());
        assertProtection(response);
        assertTrue(response.getContentAsString().contains("401"));
    }

    @Test
    void secureRequestHasHstsBeforeDownstream() throws Exception
    {
        MockHttpServletRequest request = request("/qa/headers");
        request.setSecure(true);
        MockHttpServletResponse response = new MockHttpServletResponse();
        security.doFilter(request, response, (req, res) -> {
            assertProtection((HttpServletResponse) res);
            assertNotNull(((HttpServletResponse) res).getHeader("Strict-Transport-Security"));
        });
        assertTrue(response.getHeader("Strict-Transport-Security").contains("max-age="));
    }

    @Test
    void retainsExistingDisabledCacheControlAndPublicAccess() throws Exception
    {
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean reachedHandler = new AtomicBoolean();
        security.doFilter(request("/qa/headers"), response, (req, res) -> reachedHandler.set(true));
        assertTrue(reachedHandler.get());
        assertEquals(200, response.getStatus());
        assertProtection(response);
        assertNull(response.getHeader("Cache-Control"));
        assertNull(response.getHeader("Pragma"));
        assertNull(response.getHeader("Expires"));
    }

    @Configuration
    @EnableWebSecurity
    static class Fixtures
    {
        @Bean UserDetailsService userDetailsService()
        {
            return username -> { throw new UsernameNotFoundException("not part of this header test"); };
        }
        @Bean JwtAuthenticationTokenFilter jwtAuthenticationTokenFilter() { return new JwtAuthenticationTokenFilter(); }
        @Bean AuthenticationEntryPointImpl authenticationEntryPoint() { return new AuthenticationEntryPointImpl(); }
        @Bean CorsFilter corsFilter()
        {
            UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
            source.registerCorsConfiguration("/**", new CorsConfiguration());
            return new CorsFilter(source);
        }
    }
}
