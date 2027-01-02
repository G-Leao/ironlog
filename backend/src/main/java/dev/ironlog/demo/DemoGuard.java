package dev.ironlog.demo;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** A conta pública não pode ter nome, fuso ou foto alterados nem ser excluída por visitantes. */
@Configuration
@ConditionalOnProperty(name = "demo.enabled", havingValue = "true")
class DemoGuard implements WebMvcConfigurer, HandlerInterceptor {
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(this).addPathPatterns("/api/profile", "/api/profile/**", "/api/account", "/api/account/**");
    }

    @Override
    public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler) {
        var user = req.getUserPrincipal();
        if (user == null || !DemoSeeder.EMAIL.equals(user.getName()) || "GET".equals(req.getMethod())) return true;
        res.setStatus(403);
        return false;
    }
}
