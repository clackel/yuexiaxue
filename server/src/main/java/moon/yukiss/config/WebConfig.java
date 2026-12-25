package moon.yukiss.config;

import moon.yukiss.interceptors.AdminInterceptor;
import moon.yukiss.interceptors.LoginInterceptor;
import moon.yukiss.service.UploadStorage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.CacheControl;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Path;
import java.time.Duration;
import java.util.Arrays;

@Configuration
public class WebConfig implements WebMvcConfigurer {
    private final LoginInterceptor loginInterceptor;
    private final AdminInterceptor adminInterceptor;
    private final UploadStorage uploadStorage;
    private final String[] allowedOrigins;

    public WebConfig(
            LoginInterceptor loginInterceptor,
            AdminInterceptor adminInterceptor,
            UploadStorage uploadStorage,
            @Value("${app.cors.allowed-origins}") String allowedOrigins
    ) {
        this.loginInterceptor = loginInterceptor;
        this.adminInterceptor = adminInterceptor;
        this.uploadStorage = uploadStorage;
        this.allowedOrigins = Arrays.stream(allowedOrigins.split(","))
                .map(String::trim)
                .filter(value -> !value.isBlank())
                .toArray(String[]::new);
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**")
                .allowedOrigins(allowedOrigins)
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .exposedHeaders(LoginInterceptor.RENEWED_TOKEN_HEADER);
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(loginInterceptor)
                .addPathPatterns("/**")
                .excludePathPatterns(
                        "/user/login",
                        "/user/register",
                        "/user/reset-password",
                        "/site",
                        "/uploads/**",
                        "/upload/link/*",
                        "/pages/**",
                        "/feed.xml",
                        "/sitemap.xml",
                        "/robots.txt",
                        "/error"
                );
        registry.addInterceptor(adminInterceptor).addPathPatterns("/admin/**");
    }

    /** 文件名是随机生成的，内容不会变，可以长期缓存；没有小图时返回原图 */
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        CacheControl forever = CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable();
        String originals = location(uploadStorage.directory());
        for (int width : UploadStorage.WIDTHS) {
            registry.addResourceHandler("/uploads/" + width + "/**")
                    .addResourceLocations(location(uploadStorage.directory().resolve(String.valueOf(width))), originals)
                    .setCacheControl(forever);
        }
        registry.addResourceHandler("/uploads/**").addResourceLocations(originals).setCacheControl(forever);
    }

    /** 目录还不存在时 toUri() 不带结尾的斜杠，Spring 会把它当成文件 */
    private static String location(Path directory) {
        String uri = directory.toUri().toString();
        return uri.endsWith("/") ? uri : uri + "/";
    }
}
