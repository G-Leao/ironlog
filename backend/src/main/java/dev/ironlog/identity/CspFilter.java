package dev.ironlog.identity;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.web.filter.OncePerRequestFilter;

/** Política de conteúdo por tipo de resposta: a API não carrega nada, a página só carrega o que é dela. */
class CspFilter extends OncePerRequestFilter {
    private static final String API = "default-src 'none'; frame-ancestors 'none'";
    private static final String PAGE = "default-src 'self'; script-src 'self'; style-src 'self' https://fonts.googleapis.com; "
        + "style-src-attr 'unsafe-inline'; font-src https://fonts.gstatic.com; img-src 'self' data:; connect-src 'self'; "
        + "frame-ancestors 'none'; base-uri 'self'; form-action 'self'";

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        boolean api = req.getRequestURI().startsWith("/api/");
        res.setHeader("Content-Security-Policy", api ? API : PAGE);
        res.setHeader("Permissions-Policy", "camera=(), microphone=(), geolocation=()");
        // Dados da conta nunca ficam em cache compartilhado ou do navegador.
        if (api) res.setHeader("Cache-Control", "no-store");
        chain.doFilter(req, res);
    }
}
