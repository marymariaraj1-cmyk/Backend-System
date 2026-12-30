package com.billing.config;

import com.billing.interceptor.GroupAccessInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final GroupAccessInterceptor groupAccessInterceptor;

    public WebConfig(GroupAccessInterceptor groupAccessInterceptor) {
        this.groupAccessInterceptor = groupAccessInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(groupAccessInterceptor)
                .addPathPatterns("/api/**")
                .excludePathPatterns(
                        "/api/auth/login",
                        "/api/auth/logout",
                        "/api/i18n/**"
                );
    }
}
