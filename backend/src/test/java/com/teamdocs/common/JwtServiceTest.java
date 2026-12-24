package com.teamdocs.common;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JwtServiceTest {

    private static final String SECRET = "0123456789abcdef0123456789abcdef";

    @Test
    void createsAndParsesToken() {
        JwtService jwtService = new JwtService(SECRET, 7);

        String token = jwtService.createToken(42L);

        assertEquals(42L, jwtService.parseUserId(token));
    }

    @Test
    void rejectsShortSecret() {
        assertThrows(IllegalStateException.class, () -> new JwtService("too-short", 7));
    }

    @Test
    void rejectsTamperedOrExpiredToken() {
        JwtService jwtService = new JwtService(SECRET, 7);
        BizException tampered = assertThrows(BizException.class, () -> jwtService.parseUserId("invalid.token.value"));
        assertEquals(401, tampered.getStatus());

        JwtService expiredService = new JwtService(SECRET, -1);
        String expiredToken = expiredService.createToken(42L);
        BizException expired = assertThrows(BizException.class, () -> jwtService.parseUserId(expiredToken));
        assertEquals(401, expired.getStatus());
    }
}