package com.project.platform.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

class JwtRoleTest {
    @TempDir Path folder;
    @Test void defaultUserAndExplicitAdminRolesRemainDistinctAndKeyPersistsAcrossRestarts() throws Exception {
        String file = folder.resolve("jwt.key").toString(); var first = new JwtUtil("", file);
        String user = first.generateToken(1, "same"); String admin = first.generateToken(1, "same", "ADMIN");
        var restarted = new JwtUtil("", file);
        assertEquals("USER", restarted.parseToken(user).get("role")); assertEquals("ADMIN", restarted.parseToken(admin).get("role"));
        var unrelated = new JwtUtil("another-key-at-least-thirty-two-bytes-long", file);
        assertNull(unrelated.parseToken(admin));
    }
}
