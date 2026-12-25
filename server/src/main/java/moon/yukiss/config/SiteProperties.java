package moon.yukiss.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** 对外的网站地址和接口地址。 */
@Component
public class SiteProperties {
    public static final String NAME = "月下雪";

    private final String url;
    private final String apiUrl;

    public SiteProperties(@Value("${app.site.url}") String url, @Value("${app.site.api-url}") String apiUrl) {
        this.url = trimSlash(url);
        this.apiUrl = trimSlash(apiUrl);
    }

    public String page(String path) {
        return url + path;
    }

    public String api(String path) {
        return apiUrl + path;
    }

    /** 图片的完整地址；站内图片用 1200 宽的版本，适合分享预览 */
    public String image(String imageUrl) {
        if (imageUrl == null) {
            return null;
        }
        return imageUrl.startsWith("/uploads/") ? api("/uploads/1200/" + imageUrl.substring("/uploads/".length())) : imageUrl;
    }

    private static String trimSlash(String value) {
        return value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
    }
}
