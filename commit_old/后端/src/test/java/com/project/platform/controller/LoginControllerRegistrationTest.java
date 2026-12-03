package com.project.platform.controller;

import com.project.platform.config.JwtUtil;
import com.project.platform.dto.LoginDTO;
import com.project.platform.entity.User;
import com.project.platform.service.UserService;
import com.project.platform.vo.LoginVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class LoginControllerRegistrationTest {
    private LoginController controller;
    private UserService users;
    private JwtUtil jwt;

    @BeforeEach void setup() {
        users = mock(UserService.class);
        jwt = mock(JwtUtil.class);
        controller = new LoginController();
        ReflectionTestUtils.setField(controller, "userService", users);
        ReflectionTestUtils.setField(controller, "jwtUtil", jwt);
    }

    private LoginDTO request(String account, String password, String nickname) {
        LoginDTO dto = new LoginDTO();
        dto.setAccount(account); dto.setPassword(password); dto.setNickname(nickname);
        return dto;
    }

    @Test void registrationSavesNicknameAndReturnsIndependentIdentity() {
        doAnswer(invocation -> { invocation.<User>getArgument(0).setId(41); return null; }).when(users).insert(any());
        when(jwt.generateToken(41, "student_a")).thenReturn("test-token-a");
        var result = controller.register(request(" student_a ", "test123456", " 同学A "));
        assertEquals("200", result.getCode());
        LoginVO profile = (LoginVO) result.getData();
        assertEquals(41, profile.getId());
        assertEquals("同学A", profile.getNickname());
        assertEquals("test-token-a", profile.getToken());
        verify(users).getByUsername("student_a");
    }

    @Test void rejectsAccountThatWouldOverflowExistingPhoneColumn() {
        assertEquals("422", controller.register(request("a".repeat(21), "test123456", "A")).getCode());
        verifyNoInteractions(users);
    }

    @Test void rejectsWeakPasswordAndOversizedNickname() {
        assertEquals("422", controller.register(request("student_a", "123", "A")).getCode());
        assertEquals("422", controller.register(request("student_a", "test123456", "a".repeat(21))).getCode());
        verifyNoInteractions(users);
    }

    @Test void duplicateAccountIsAValidationError() {
        when(users.getByUsername("student_a")).thenReturn(new User());
        assertEquals("422", controller.register(request("student_a", "test123456", "A")).getCode());
        verify(users, never()).insert(any());
    }

    @Test void wrongPasswordDoesNotMasqueradeAsExpiredSession() {
        User existing = new User(); existing.setPassword("correct-password");
        when(users.getByUsername("student_a")).thenReturn(existing);
        assertEquals("422", controller.login(request("student_a", "wrong", null)).getCode());
        verifyNoInteractions(jwt);
    }
}
