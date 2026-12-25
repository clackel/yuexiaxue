package moon.yukiss.interceptors;

import moon.yukiss.common.BusinessException;
import moon.yukiss.mapper.UserMapper;
import moon.yukiss.service.ApiKeyService;
import moon.yukiss.service.RateLimiter;
import moon.yukiss.utils.CurrentUser;
import moon.yukiss.utils.JwtUtils;
import moon.yukiss.utils.ThreadLocalUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.Date;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class LoginInterceptorTest {
    private static final long ISSUED_AT = 1_790_000_000L;

    private JwtUtils jwtUtils;
    private UserMapper userMapper;
    private ApiKeyService apiKeyService;
    private LoginInterceptor interceptor;

    @BeforeEach
    void setUp() {
        jwtUtils = mock(JwtUtils.class);
        userMapper = mock(UserMapper.class);
        apiKeyService = mock(ApiKeyService.class);
        when(apiKeyService.authenticate(anyString())).thenReturn(null);
        interceptor = new LoginInterceptor(jwtUtils, userMapper, apiKeyService, new RateLimiter());
    }

    @AfterEach
    void tearDown() {
        ThreadLocalUtil.remove();
    }

    @Test
    void anonymousVisitorCanReadPublicArticleList() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/articles/page");
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertTrue(interceptor.preHandle(request, response, new Object()));
        assertNull(ThreadLocalUtil.get());
    }

    @Test
    void validOptionalTokenProvidesCurrentUserOnPublicRead() throws Exception {
        MockHttpServletRequest request = requestWithToken("GET", "/articles/12", "valid-token");
        MockHttpServletResponse response = new MockHttpServletResponse();
        givenToken("valid-token", 7, true);

        assertTrue(interceptor.preHandle(request, response, new Object()));
        assertEquals(7, ThreadLocalUtil.get().get("id"));
    }

    @Test
    void anonymousVisitorCanReadPublicUserProfile() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/users/12");
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertTrue(interceptor.preHandle(request, response, new Object()));
        assertNull(ThreadLocalUtil.get());
    }

    @Test
    void privateMineEndpointRejectsMissingTokenWithJsonBody() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/articles/mine");
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertEquals("登录状态无效，请重新登录", assertRejected(401, request, response));
    }

    @Test
    void activeTokenIsAcceptedOnPrivateEndpoint() throws Exception {
        MockHttpServletRequest request = requestWithToken("GET", "/user/me", "valid-token");
        MockHttpServletResponse response = new MockHttpServletResponse();
        givenToken("valid-token", 7, true);

        assertTrue(interceptor.preHandle(request, response, new Object()));
        assertEquals(7, ThreadLocalUtil.get().get("id"));
        verify(userMapper).isTokenActive(7, ISSUED_AT);
    }

    @Test
    void revokedTokenIsRejectedOnPrivateEndpoint() throws Exception {
        // 改密码或注销后，数据库校验不通过
        MockHttpServletRequest request = requestWithToken("POST", "/articles", "revoked-token");
        MockHttpServletResponse response = new MockHttpServletResponse();
        givenToken("revoked-token", 7, false);

        assertRejected(401, request, response);
        assertNull(ThreadLocalUtil.get());
    }

    @Test
    void revokedTokenFallsBackToAnonymousOnPublicRead() throws Exception {
        MockHttpServletRequest request = requestWithToken("GET", "/articles/12", "revoked-token");
        MockHttpServletResponse response = new MockHttpServletResponse();
        givenToken("revoked-token", 7, false);

        assertTrue(interceptor.preHandle(request, response, new Object()));
        assertNull(ThreadLocalUtil.get());
    }

    @Test
    void legacyTokenWithoutIssuedAtIsRejected() throws Exception {
        MockHttpServletRequest request = requestWithToken("GET", "/user/me", "legacy-token");
        MockHttpServletResponse response = new MockHttpServletResponse();
        when(jwtUtils.parse("legacy-token")).thenReturn(new JwtUtils.ParsedToken(Map.of("id", 7), new Date()));

        assertRejected(401, request, response);
        verify(userMapper, never()).isTokenActive(anyInt(), anyLong());
    }

    @Test
    void malformedTokenIsRejectedWithoutDatabaseLookup() throws Exception {
        MockHttpServletRequest request = requestWithToken("GET", "/user/me", "garbage");
        MockHttpServletResponse response = new MockHttpServletResponse();
        when(jwtUtils.parse("garbage")).thenThrow(new IllegalArgumentException("bad token"));

        assertRejected(401, request, response);
        verify(userMapper, never()).isTokenActive(anyInt(), anyLong());
    }

    @Test
    void tokenPastItsFirstDayIsRenewed() {
        MockHttpServletRequest request = requestWithToken("GET", "/user/me", "valid-token");
        MockHttpServletResponse response = new MockHttpServletResponse();
        givenToken("valid-token", 7, true);
        when(jwtUtils.shouldRenew(any())).thenReturn(true);
        when(jwtUtils.genToken(any(), anyLong())).thenReturn("renewed-token");

        assertTrue(interceptor.preHandle(request, response, new Object()));

        assertEquals("renewed-token", response.getHeader(LoginInterceptor.RENEWED_TOKEN_HEADER));
    }

    @Test
    void apiKeyCanOnlyReachListedEndpointsWithTheRightScope() {
        givenApiKey("yxx_draft-only", Set.of("read", "draft"));

        assertTrue(interceptor.preHandle(keyRequest("GET", "/articles/mine"), new MockHttpServletResponse(), new Object()));
        assertTrue(interceptor.preHandle(keyRequest("PUT", "/articles/12"), new MockHttpServletResponse(), new Object()));
        // 没勾选的权限
        assertRejected(403, keyRequest("DELETE", "/articles/12"), new MockHttpServletResponse());
        assertRejected(403, keyRequest("POST", "/upload"), new MockHttpServletResponse());
        // 任何密钥都不能碰的接口
        for (String path : new String[]{"/user/change-password", "/admin/users", "/like", "/users/3/follow"}) {
            assertRejected(403, keyRequest("POST", path), new MockHttpServletResponse());
        }
        assertRejected(403, keyRequest("DELETE", "/user/delete"), new MockHttpServletResponse());
    }

    @Test
    void mcpAcceptsOnlyApiKeys() {
        givenToken("valid-token", 7, true);
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertRejected(401, requestWithToken("POST", "/mcp", "valid-token"), response);
        assertEquals("Bearer", response.getHeader("WWW-Authenticate"));
        assertRejected(401, requestWithToken("POST", "/mcp", "Bearer yxx_revoked"), new MockHttpServletResponse());

        givenApiKey("yxx_draft-only", Set.of("read"));
        assertTrue(interceptor.preHandle(keyRequest("POST", "/mcp"), new MockHttpServletResponse(), new Object()));
        assertEquals(3, CurrentUser.apiKeyIdOrNull());
    }

    private String assertRejected(int status, MockHttpServletRequest request, MockHttpServletResponse response) {
        BusinessException rejected = assertThrows(BusinessException.class,
                () -> interceptor.preHandle(request, response, new Object()));
        assertEquals(status, rejected.getStatus().value());
        return rejected.getMessage();
    }

    private MockHttpServletRequest keyRequest(String method, String uri) {
        return requestWithToken(method, uri, "Bearer yxx_draft-only");
    }

    private void givenApiKey(String secret, Set<String> scopes) {
        when(apiKeyService.authenticate(secret)).thenReturn(Map.of(
                "id", 9, "username", "robot", CurrentUser.API_KEY_ID, 3, CurrentUser.SCOPES, scopes));
    }

    private MockHttpServletRequest requestWithToken(String method, String uri, String token) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, uri);
        request.addHeader("Authorization", token);
        return request;
    }

    private void givenToken(String token, int userId, boolean active) {
        when(jwtUtils.parse(token)).thenReturn(new JwtUtils.ParsedToken(
                Map.of("id", userId, JwtUtils.ISSUED_AT_CLAIM, ISSUED_AT), new Date()));
        when(userMapper.isTokenActive(userId, ISSUED_AT)).thenReturn(active);
    }
}
