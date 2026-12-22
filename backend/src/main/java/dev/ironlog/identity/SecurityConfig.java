package dev.ironlog.identity;

import dev.ironlog.shared.Logs;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.header.HeaderWriterFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;

@Configuration
class SecurityConfig {
    private static final Logger log = LoggerFactory.getLogger(SecurityConfig.class);

    @Bean SecurityFilterChain chain(HttpSecurity http, LoginAttempts attempts) throws Exception {
        return http
            .csrf(c -> c.spa())
            .headers(h -> h.referrerPolicy(r -> r.policy(ReferrerPolicy.NO_REFERRER)))
            .addFilterAfter(new CspFilter(), HeaderWriterFilter.class)
            .addFilterBefore(new LoginLimitFilter(attempts), UsernamePasswordAuthenticationFilter.class)
            .authorizeHttpRequests(a -> a
                .requestMatchers("/api/auth/**", "/api/health", "/error").permitAll()
                .requestMatchers("/api/**").authenticated()
                .anyRequest().permitAll())
            .exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
            .formLogin(f -> f
                .loginProcessingUrl("/api/auth/login")
                .successHandler((req, res, auth) -> {
                    attempts.reset(LoginAttempts.key(req));
                    log.info("auth.login.success user={}", Logs.mask(auth.getName()));
                    res.setStatus(204);
                })
                .failureHandler((req, res, ex) -> {
                    log.warn("auth.login.failure user={}", Logs.mask(req.getParameter("username")));
                    res.setStatus(401);
                }))
            .logout(l -> l
                .logoutUrl("/api/auth/logout")
                .logoutSuccessHandler((req, res, auth) -> res.setStatus(204)))
            .build();
    }

    @Bean UserDetailsService users(AppUserRepository repo) {
        return email -> repo.findByEmail(email.strip().toLowerCase(Locale.ROOT))
            .map(u -> User.withUsername(u.getEmail()).password(u.getPasswordHash()).roles("PLAYER").build())
            .orElseThrow(() -> new UsernameNotFoundException("Credenciais inválidas"));
    }

    @Bean PasswordEncoder encoder() { return Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8(); }
}
