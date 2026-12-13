package dev.ironlog.identity;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import org.springframework.web.filter.OncePerRequestFilter;

class LoginLimitFilter extends OncePerRequestFilter {
    private final LoginAttempts attempts;
    LoginLimitFilter(LoginAttempts attempts) { this.attempts = attempts; }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        boolean login = "POST".equals(req.getMethod()) && req.getRequestURI().endsWith("/api/auth/login");
        if (login && !attempts.tryAcquire(LoginAttempts.key(req))) {
            res.setStatus(429);
            res.setHeader("Retry-After", "900");
            return;
        }
        chain.doFilter(req, res);
    }
}
