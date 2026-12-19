package dev.ironlog.identity;

import dev.ironlog.shared.Logs;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.filter.OncePerRequestFilter;

class LoginLimitFilter extends OncePerRequestFilter {
    private static final Logger log = LoggerFactory.getLogger(LoginLimitFilter.class);
    private final LoginAttempts attempts;
    LoginLimitFilter(LoginAttempts attempts) { this.attempts = attempts; }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        boolean login = "POST".equals(req.getMethod()) && req.getRequestURI().endsWith("/api/auth/login");
        if (login && !attempts.tryAcquire(LoginAttempts.key(req))) {
            log.warn("auth.login.blocked user={}", Logs.mask(req.getParameter("username")));
            res.setStatus(429);
            res.setHeader("Retry-After", "900");
            return;
        }
        chain.doFilter(req, res);
    }
}
