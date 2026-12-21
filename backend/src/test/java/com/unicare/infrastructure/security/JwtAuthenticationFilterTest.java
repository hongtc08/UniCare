package com.unicare.infrastructure.security;

import com.unicare.domain.entity.User;
import com.unicare.domain.enums.Role;
import com.unicare.domain.enums.UserStatus;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;

import java.io.IOException;
import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JwtAuthenticationFilterTest {

    @Mock
    private JwtTokenProvider jwtTokenProvider;

    @Mock
    private CustomUserDetailsService userDetailsService;

    @Mock
    private FilterChain filterChain;

    private JwtAuthenticationFilter filter;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();
        filter = new JwtAuthenticationFilter(jwtTokenProvider, userDetailsService);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("Tài khoản ACTIVE với JWT hợp lệ được nạp Authentication vào SecurityContextHolder")
    void doFilterInternal_ActiveUser_SetsAuthentication() throws ServletException, IOException {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer valid-token");
        MockHttpServletResponse response = new MockHttpServletResponse();

        User activeUser = new User("24520579", "hashed", "Tăng Chấn Hồng", Role.SINH_VIEN, UserStatus.ACTIVE);
        activeUser.setId(2L);
        UserDetails userDetails = new CustomUserDetails(activeUser);

        when(jwtTokenProvider.validateToken("valid-token")).thenReturn(true);
        when(jwtTokenProvider.getUsernameFromToken("valid-token")).thenReturn("24520579");
        when(userDetailsService.loadUserByUsername("24520579")).thenReturn(userDetails);

        filter.doFilter(request, response, filterChain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNotNull();
        assertThat(SecurityContextHolder.getContext().getAuthentication().getName()).isEqualTo("24520579");
        verify(filterChain).doFilter(request, response);
    }

    @Test
    @DisplayName("Tài khoản bị LOCKED dùng JWT cũ không được nạp Authentication và xóa sạch SecurityContext cũ")
    void doFilterInternal_LockedUser_DoesNotSetAuthentication() throws ServletException, IOException {
        SecurityContextHolder.getContext().setAuthentication(
                new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                        "stale-user", null, Collections.emptyList()));

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer locked-token");
        MockHttpServletResponse response = new MockHttpServletResponse();

        User lockedUser = new User("24520579", "hashed", "Tăng Chấn Hồng", Role.SINH_VIEN, UserStatus.LOCKED);
        lockedUser.setId(2L);
        UserDetails userDetails = new CustomUserDetails(lockedUser);

        when(jwtTokenProvider.validateToken("locked-token")).thenReturn(true);
        when(jwtTokenProvider.getUsernameFromToken("locked-token")).thenReturn("24520579");
        when(userDetailsService.loadUserByUsername("24520579")).thenReturn(userDetails);

        filter.doFilter(request, response, filterChain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        verify(filterChain).doFilter(request, response);
    }

    @Test
    @DisplayName("Tài khoản bị vô hiệu hóa (isEnabled = false) không được nạp Authentication")
    void doFilterInternal_DisabledUser_DoesNotSetAuthentication() throws ServletException, IOException {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer disabled-token");
        MockHttpServletResponse response = new MockHttpServletResponse();

        UserDetails disabledDetails = org.springframework.security.core.userdetails.User.withUsername("24520579")
                .password("hashed")
                .authorities(Collections.emptyList())
                .disabled(true)
                .build();

        when(jwtTokenProvider.validateToken("disabled-token")).thenReturn(true);
        when(jwtTokenProvider.getUsernameFromToken("disabled-token")).thenReturn("24520579");
        when(userDetailsService.loadUserByUsername("24520579")).thenReturn(disabledDetails);

        filter.doFilter(request, response, filterChain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        verify(filterChain).doFilter(request, response);
    }

    @Test
    @DisplayName("Request thiếu Bearer token hoặc token không hợp lệ không nạp Authentication")
    void doFilterInternal_MissingOrInvalidToken_LeavesContextEmpty() throws ServletException, IOException {
        MockHttpServletRequest noHeaderReq = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(noHeaderReq, response, filterChain);
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        verifyNoInteractions(userDetailsService);

        MockHttpServletRequest invalidReq = new MockHttpServletRequest();
        invalidReq.addHeader("Authorization", "Bearer bad-token");
        when(jwtTokenProvider.validateToken("bad-token")).thenReturn(false);

        filter.doFilter(invalidReq, response, filterChain);
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        verifyNoInteractions(userDetailsService);

        MockHttpServletRequest nonBearerReq = new MockHttpServletRequest();
        nonBearerReq.addHeader("Authorization", "Basic dXNlcjpwYXNz");
        filter.doFilter(nonBearerReq, response, filterChain);
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        verifyNoInteractions(userDetailsService);
    }

    @Test
    @DisplayName("Lỗi trong quá trình tải UserDetails tự xóa SecurityContext và vẫn cho FilterChain đi tiếp")
    void doFilterInternal_ExceptionDuringAuth_ClearsContextAndContinues() throws ServletException, IOException {
        SecurityContextHolder.getContext().setAuthentication(
                new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                        "stale-user", null, Collections.emptyList()));

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer boom-token");
        MockHttpServletResponse response = new MockHttpServletResponse();

        when(jwtTokenProvider.validateToken("boom-token")).thenReturn(true);
        when(jwtTokenProvider.getUsernameFromToken("boom-token")).thenReturn("24520579");
        when(userDetailsService.loadUserByUsername("24520579")).thenThrow(new RuntimeException("DB unavailable"));

        filter.doFilter(request, response, filterChain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        verify(filterChain).doFilter(request, response);
    }

    @Test
    @DisplayName("CustomUserDetailsService tải tài khoản qua findAuthUserByUsername")
    void customUserDetailsService_LoadsAuthUser() {
        com.unicare.domain.repository.UserRepository repo =
                org.mockito.Mockito.mock(com.unicare.domain.repository.UserRepository.class);
        CustomUserDetailsService service = new CustomUserDetailsService(repo);
        User authUser = new User(1L, "sv01", "pwd", "Sinh Viên", Role.SINH_VIEN, UserStatus.ACTIVE);
        when(repo.findAuthUserByUsername("sv01")).thenReturn(java.util.Optional.of(authUser));
        when(repo.findAuthUserByUsername("missing")).thenReturn(java.util.Optional.empty());

        assertThat(service.loadUserByUsername("sv01").getUsername()).isEqualTo("sv01");
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> service.loadUserByUsername("missing"))
                .isInstanceOf(org.springframework.security.core.userdetails.UsernameNotFoundException.class);
    }
}
