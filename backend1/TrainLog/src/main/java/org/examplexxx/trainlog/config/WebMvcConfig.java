package org.examplexxx.trainlog.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.examplexxx.trainlog.interceptor.JwtTokenAdminInterceptor;
import org.examplexxx.trainlog.properties.JwtProperties;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    public WebMvcConfig(JwtTokenAdminInterceptor jwtTokenAdminInterceptor) {
        this.jwtTokenAdminInterceptor = jwtTokenAdminInterceptor;
    }


    private final JwtTokenAdminInterceptor jwtTokenAdminInterceptor;

    /**
     * 从 application.yml 的 cors.allowed-origins 读取（逗号分隔，Spring 自动拆成数组）
     */
    @Value("${cors.allowed-origins}")
    private String[] allowedOrigins;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(jwtTokenAdminInterceptor)
                // /admin/** 是旧的示例路径，/api/training/** 是训练接口，
                // /api/auth/me、/api/auth/profile 需要登录，登录/注册保持放行
                .addPathPatterns("/admin/**", "/api/training/**", "/api/workouts/**", "/api/ai/**", "/api/diet/**",
                        "/api/friends/**", "/api/chat/**", "/api/assistant/**", "/api/achievements/**", "/api/exercises/**", "/api/admin/**", "/api/common/**",
                        "/api/auth/me", "/api/auth/profile", "/api/auth/avatar", "/api/auth/password",
                        "/api/auth/logout", "/api/coach/**")
                .excludePathPatterns("/admin/employee/login");
    }

    /**
     * 跨域配置。之前 application.yml 配了 cors.allowed-origins 但没注册到这里，
     * 导致前端跨域请求被浏览器拦截，这里补上。
     */
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**")
                .allowedOrigins(allowedOrigins)
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .allowCredentials(true)
                .maxAge(3600);
    }

    @Bean
    public OpenAPI openAPI(JwtProperties jwtProperties) {
        return new OpenAPI()
                .components(new Components().addSecuritySchemes("loginToken", new SecurityScheme()
                        .type(SecurityScheme.Type.APIKEY)
                        .in(SecurityScheme.In.HEADER)
                        .name(jwtProperties.getAdminTokenName())
                        .description("填写登录或注册返回的 token 原文，无需添加 Bearer 前缀。")))
                .info(new Info()
                        .title("TrainLog 健身记录与教练协作平台接口文档")
                        .version("2.0")
                        .description("先获取图形验证码并登录，再点击 Authorize 填入 token。带锁的接口需要登录，管理员及教练操作还会校验角色或绑定关系。"));
    }
}
