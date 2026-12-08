package com.fitpulse.security;

import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Date;
import java.util.stream.Collectors;

@Component
public class JwtTokenProvider {

    private static final String DEFAULT_ISSUER = "fitpulse-enterprise-spring";
    private static final String DEV_FALLBACK_SECRET =
            "c3VwZXItc2VjdXJlLWZpdHB1bHNlLTIwMjYtcHJvamVjdC1rZXktbXVzdC1iZS0yNTYtYml0cyE=";

    private final SecretKey key;
    private final long jwtExpirationMs;
    private final String jwtIssuer;

    public JwtTokenProvider(String jwtSecret, long jwtExpirationMs) {
        this(jwtSecret, jwtExpirationMs, DEFAULT_ISSUER, null);
    }

    @Autowired
    public JwtTokenProvider(
            @Value("${app.jwt.secret}") String jwtSecret,
            @Value("${app.jwt.expiration-ms}") long jwtExpirationMs,
            @Value("${app.jwt.issuer:fitpulse-enterprise-spring}") String jwtIssuer,
            Environment environment) {
        if (!StringUtils.hasText(jwtSecret)) {
            throw new IllegalStateException("app.jwt.secret must be configured and non-empty");
        }

        boolean isProd = environment != null
                && Arrays.stream(environment.getActiveProfiles()).anyMatch("prod"::equalsIgnoreCase);
        if (isProd && DEV_FALLBACK_SECRET.equals(jwtSecret)) {
            throw new IllegalStateException(
                    "Production profile requires a dedicated JWT_SECRET or FITPULSE_JWT_SECRET environment variable");
        }

        byte[] keyBytes = jwtSecret.getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < 32) {
            throw new IllegalStateException("app.jwt.secret must be at least 256 bits (32 bytes)");
        }

        this.key = Keys.hmacShaKeyFor(keyBytes);
        this.jwtExpirationMs = jwtExpirationMs;
        this.jwtIssuer = StringUtils.hasText(jwtIssuer) ? jwtIssuer : DEFAULT_ISSUER;
    }

    public String generateToken(Authentication authentication) {
        UserDetails userDetails = (UserDetails) authentication.getPrincipal();
        Date now = new Date();
        Date expiryDate = new Date(now.getTime() + jwtExpirationMs);

        String roles = userDetails.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.joining(","));

        return Jwts.builder()
                .subject(userDetails.getUsername())
                .issuer(jwtIssuer)
                .claim("roles", roles)
                .issuedAt(now)
                .expiration(expiryDate)
                .signWith(key)
                .compact();
    }

    public String getUsernameFromJwt(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
        return claims.getSubject();
    }

    public boolean validateToken(String token) {
        try {
            Jwts.parser().verifyWith(key).build().parseSignedClaims(token);
            return true;
        } catch (JwtException | IllegalArgumentException e) {
            return false;
        }
    }
}
