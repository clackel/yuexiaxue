package moon.yukiss.interceptors;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import moon.yukiss.config.AdminPolicy;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/** 排在 LoginInterceptor 之后，只放行管理员；不通过时抛出的异常由 GlobalExceptionHandler 转成 403。 */
@Component
public class AdminInterceptor implements HandlerInterceptor {
    private final AdminPolicy adminPolicy;

    public AdminInterceptor(AdminPolicy adminPolicy) {
        this.adminPolicy = adminPolicy;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!"OPTIONS".equalsIgnoreCase(request.getMethod())) {
            adminPolicy.requireAdmin();
        }
        return true;
    }
}
