package moon.yukiss.service;

import moon.yukiss.common.BusinessException;
import moon.yukiss.dto.SiteSettings;
import moon.yukiss.mapper.SiteSettingMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.Map;

/** 站点外观设置，每项存一行。 */
@Service
public class SiteSettingService {
    private final SiteSettingMapper siteSettingMapper;
    private final AuditService auditService;

    public SiteSettingService(SiteSettingMapper siteSettingMapper, AuditService auditService) {
        this.siteSettingMapper = siteSettingMapper;
        this.auditService = auditService;
    }

    public SiteSettings get() {
        Map<String, String> values = new HashMap<>();
        siteSettingMapper.list().forEach(row -> values.put(row.get("name"), row.get("value")));
        SiteSettings settings = new SiteSettings();
        settings.setTagline(values.get("tagline"));
        settings.setCoverLight(values.get("coverLight"));
        settings.setCoverDark(values.get("coverDark"));
        settings.setNotFoundImage(values.get("notFoundImage"));
        settings.setEmptyImage(values.get("emptyImage"));
        settings.setLoginImage(values.get("loginImage"));
        settings.setSnow(!"false".equals(values.get("snow")));
        return settings;
    }

    @Transactional
    public SiteSettings save(SiteSettings settings) {
        siteSettingMapper.save("tagline", blankToNull(settings.getTagline()));
        siteSettingMapper.save("coverLight", image(settings.getCoverLight()));
        siteSettingMapper.save("coverDark", image(settings.getCoverDark()));
        siteSettingMapper.save("notFoundImage", image(settings.getNotFoundImage()));
        siteSettingMapper.save("emptyImage", image(settings.getEmptyImage()));
        siteSettingMapper.save("loginImage", image(settings.getLoginImage()));
        siteSettingMapper.save("snow", String.valueOf(settings.isSnow()));
        auditService.record("site.update", "site", null, null);
        return get();
    }

    private static String image(String url) {
        String value = blankToNull(url);
        if (value != null && !UploadStorage.isManagedUrl(value)) {
            throw new BusinessException("请先上传图片");
        }
        return value;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
