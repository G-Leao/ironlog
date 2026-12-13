package dev.ironlog.identity;

import java.util.Locale;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
class SecurityConfig {
    @Bean SecurityFilterChain chain(HttpSecurity http, LoginAttempts attempts) throws Exception {
        return http
            .csrf(c -> c.spa())
            .addFilterBefore(new LoginLimitFilter(attempts), UsernamePasswordAuthenticationFilter.class)
            .authorizeHttpRequests(a -> a
                .requestMatchers("/api/auth/**", "/error").permitAll()
                .anyRequest().authenticated())
            .exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
            .formLogin(f -> f
                .loginProcessingUrl("/api/auth/login")
                .successHandler((req, res, auth) -> {
                    attempts.reset(LoginAttempts.key(req));
                    res.setStatus(204);
                })
                .failureHandler((req, res, ex) -> res.setStatus(401)))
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
