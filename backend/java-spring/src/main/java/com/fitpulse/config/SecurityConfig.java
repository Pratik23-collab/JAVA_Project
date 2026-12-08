package com.fitpulse.config;

import com.fitpulse.security.JwtAuthenticationFilter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.util.StringUtils;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
import java.util.List;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final List<String> allowedOrigins;

    @Autowired
    public SecurityConfig(
            JwtAuthenticationFilter jwtAuthenticationFilter,
            @Value("${app.cors.allowed-origins:http://localhost:5173,http://localhost:3000,http://127.0.0.1:5173}")
            String allowedOriginsProperty) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
        this.allowedOrigins = parseTrustedOrigins(allowedOriginsProperty);
    }

    private static List<String> parseTrustedOrigins(String rawOrigins) {
        if (!StringUtils.hasText(rawOrigins)) {
            return List.of();
        }
        List<String> origins = Arrays.stream(rawOrigins.split(","))
                .map(String::trim)
                .filter(StringUtils::hasText)
                .toList();
        if (origins.stream().anyMatch(origin -> origin.contains("*"))) {
            throw new IllegalStateException("Wildcard CORS origins are not permitted when credentials are enabled");
        }
        return origins;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration authConfig) throws Exception {
        return authConfig.getAuthenticationManager();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .csrf(AbstractHttpConfigurer::disable)
                .headers(headers -> headers.frameOptions(HeadersConfigurer.FrameOptionsConfig::disable)) // Allows H2
                                                                                                         // console
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // 1. Explicitly Public Documentation, Static Assets, Health & Auth Entrypoints
                        .requestMatchers(
                                "/",
                                "/login",
                                "/register",
                                "/api/health",
                                "/actuator/health",
                                "/api/auth/login",
                                "/api/auth/register",
                                "/api/v1/auth/login",
                                "/api/v1/auth/register",
                                "/h2-console/**",
                                "/swagger-ui/**",
                                "/swagger-ui.html",
                                "/v3/api-docs/**",
                                "/css/**",
                                "/js/**",
                                "/images/**",
                                "/favicon.ico")
                        .permitAll()

                        // Public Read-Only Catalog Endpoints (exclude user-specific /challenges/my)
                        .requestMatchers(HttpMethod.GET, "/api/v1/challenges").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/content/**").permitAll()

                        // 2. Administrator-Only Routes (MVC, REST, and Native Servlet Endpoints)
                        .requestMatchers(
                                "/admin/**",
                                "/api/v1/admin/**",
                                "/servlet/admin/**",
                                "/api/servlet/admin/**",
                                "/api/v1/servlets/admin/**")
                        .hasRole("ADMIN")

                        // 3. Authenticated User / Athlete Routes (Servlet, REST, and Thymeleaf Views)
                        .requestMatchers(
                                "/servlet/workouts/**",
                                "/api/servlet/workouts/**",
                                "/api/v1/servlets/workouts/**",
                                "/servlet/goals/**",
                                "/api/servlet/goals/**",
                                "/api/v1/servlets/goals/**",
                                "/servlet/challenges/**",
                                "/api/servlet/challenges/**",
                                "/api/v1/servlets/challenges/**",
                                "/dashboard",
                                "/workouts",
                                "/analytics",
                                "/challenges",
                                "/profile",
                                "/api/v1/auth/me",
                                "/api/v1/auth/profile",
                                "/api/v1/auth/password",
                                "/api/v1/workouts/**",
                                "/api/v1/analytics/**",
                                "/api/v1/challenges/**",
                                "/api/v1/content/**")
                        .hasAnyRole("USER", "ADMIN")

                        // 4. Fallback: Require authentication for all remaining routes (including any
                        // other /servlet/** or /api/**)
                        .requestMatchers("/api/v1/**").authenticated()
                        .anyRequest().authenticated())
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(allowedOrigins);
        configuration.setAllowedMethods(Arrays.asList("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(Arrays.asList("Authorization", "Content-Type", "X-Requested-With", "Accept"));
        configuration.setAllowCredentials(true);
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}
