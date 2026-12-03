package com.project.platform.config;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

@Component
public class JwtUtil {
    private static final long EXPIRATION = 1 * 24 * 60 * 60 * 1000L; // 1天

    private final SecretKey key;

    public JwtUtil(@org.springframework.beans.factory.annotation.Value("${CAMPUS_JWT_SECRET:}") String secret,
                   @org.springframework.beans.factory.annotation.Value("${CAMPUS_JWT_KEY_FILE:.runtime/auth/jwt.key}") String file) throws java.io.IOException {
        if (!secret.isBlank()) {
            if (secret.getBytes(java.nio.charset.StandardCharsets.UTF_8).length < 32) throw new IllegalArgumentException("登录签名密钥至少32字节");
            key = Keys.hmacShaKeyFor(secret.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        } else {
            var path = java.nio.file.Path.of(file).toAbsolutePath(); java.nio.file.Files.createDirectories(path.getParent());
            if (!java.nio.file.Files.exists(path)) {
                byte[] bytes = new byte[32]; new java.security.SecureRandom().nextBytes(bytes);
                try { java.nio.file.Files.writeString(path, java.util.Base64.getEncoder().encodeToString(bytes), java.nio.file.StandardOpenOption.CREATE_NEW); }
                catch (java.nio.file.FileAlreadyExistsException ignored) { }
            }
            key = Keys.hmacShaKeyFor(java.util.Base64.getDecoder().decode(java.nio.file.Files.readString(path).trim()));
        }
    }

    // 生成Token
    public String generateToken(Integer adminId, String username) {
        return generateToken(adminId, username, "USER");
    }

    public String generateToken(Integer adminId, String username, String role) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("adminId", adminId);
        claims.put("username", username);
        claims.put("role", role);

        return Jwts.builder()
                .setClaims(claims)
                .setIssuedAt(new Date())
                .setExpiration(new Date(System.currentTimeMillis() + EXPIRATION))
                .signWith(key)
                .compact();
    }

    // 解析Token
    public Claims parseToken(String token) {
        try {
            return Jwts.parserBuilder()
                    .setSigningKey(key)
                    .build()
                    .parseClaimsJws(token)
                    .getBody();
        } catch (Exception e) {
            return null;
        }
    }
}
