package com.showcase.platform.controller;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Date;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Auth", description = "JWT token generation for demo")
public class AuthController {

    @Value("${jwt.secret}")
    private String secret;

    @Operation(summary = "Get a demo JWT token")
    @PostMapping("/token")
    public ResponseEntity<Map<String, String>> token(@RequestBody Map<String, String> body) {
        String user = body.getOrDefault("userId", "demo-user");
        String role = body.getOrDefault("role", "USER");
        String token = JWT.create()
                .withSubject(user)
                .withClaim("role", role)
                .withExpiresAt(new Date(System.currentTimeMillis() + 86400000))
                .sign(Algorithm.HMAC256(secret));
        return ResponseEntity.ok(Map.of("token", token, "userId", user, "role", role));
    }
}
