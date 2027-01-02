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
        var uri = req.getRequestURI();
        var method = req.getMethod();
        var ip = req.getRemoteAddr();
        var who = req.getUserPrincipal() != null ? req.getUserPrincipal().getName() : ip;
        boolean limited =
            ("POST".equals(method) && uri.endsWith("/api/auth/login") && !attempts.tryAcquire(LoginAttempts.key(req)))
            || ("POST".equals(method) && uri.endsWith("/api/auth/register") && !attempts.tryAcquire("register|" + ip, 60))
            || ("POST".equals(method) && uri.endsWith("/api/auth/password/reset") && !attempts.tryAcquire("reset-token|" + ip, 10))
            || ("GET".equals(method) && uri.endsWith("/api/account/export") && !attempts.tryAcquire("export|" + who, 20))
            || (uri.startsWith("/api/") && !"GET".equals(method) && !uri.contains("/api/auth/")
                && !attempts.tryAcquire("write|" + who, 300));
        if (limited) {
            log.warn("ratelimit.blocked path={}", uri);
            res.setStatus(429);
            res.setHeader("Retry-After", "900");
            return;
        }
        chain.doFilter(req, res);
    }
}
