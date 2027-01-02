package dev.ironlog.identity;

import jakarta.servlet.http.HttpServletRequest;
import java.time.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

// Em memória: suficiente para uma instância. Reiniciar o servidor zera os contadores.
@Component
class LoginAttempts {
    private static final int MAX = 5;
    private static final Duration WINDOW = Duration.ofMinutes(15);
    private record Window(Instant start, int count) {}
    private final Map<String, Window> windows = new ConcurrentHashMap<>();

    static String key(HttpServletRequest req) {
        var email = Objects.toString(req.getParameter("username"), "");
        return req.getRemoteAddr() + "|" + email.strip().toLowerCase(Locale.ROOT);
    }

    boolean tryAcquire(String key) { return tryAcquire(key, MAX); }

    boolean tryAcquire(String key, int max) {
        var now = Instant.now();
        if (windows.size() > 10_000) windows.values().removeIf(w -> w.start().plus(WINDOW).isBefore(now));
        return windows.compute(key, (k, w) ->
            w == null || w.start().plus(WINDOW).isBefore(now)
                ? new Window(now, 1) : new Window(w.start(), w.count() + 1)
        ).count() <= max;
    }

    void reset(String key) { windows.remove(key); }
}
