package com.ruoyi.web.core.config;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import com.ruoyi.feiying.operations.BusinessAvailability;
import com.ruoyi.feiying.operations.OperationsStore;

/** Public routes follow the same operator switches for all clients, including old builds. */
@Configuration
public class PublicBusinessFeatureConfig implements WebMvcConfigurer {
    private final OperationsStore store;
    public PublicBusinessFeatureConfig(OperationsStore store) { this.store = store; }
    @Override public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new HandlerInterceptor() {
            @Override public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
                BusinessAvailability.requirePublicAccess(store,
                    request.getRequestURI().substring(request.getContextPath().length()), request.getMethod());
                return true;
            }
        }).addPathPatterns("/app/**");
    }
}
