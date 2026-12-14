package com.siyuan.config;

import com.siyuan.web.AppInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Spring MVC 配置：注册全局拦截器并排除静态资源路径。
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final AppInterceptor appInterceptor;

    public WebConfig(AppInterceptor appInterceptor) {
        this.appInterceptor = appInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(appInterceptor)
                .addPathPatterns("/**")
                .excludePathPatterns("/style.css", "/favicon.ico", "/static/**");
    }
}
