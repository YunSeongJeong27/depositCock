package com.depositcock.app;

import java.util.Map;

import com.depositcock.common.AppProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.info.BuildProperties;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/app")
@RequiredArgsConstructor
public class AppController {

    public static final String VERSION = "2.0.0";

    private final AppProperties properties;
    private final DesktopLauncher launcher;
    private final ObjectProvider<BuildProperties> buildProperties;

    /** 설치 앱이 "이미 켜져 있는지" 볼 때 쓴다 (LocalOnlyFilter 가 헤더 없이 받는 유일한 API) */
    @GetMapping("/ping")
    public Map<String, String> ping() {
        return Map.of("app", "depositcock", "version", version());
    }

    /** 설정 화면 맨 아래 정보: 버전, 데이터 폴더, 설치 앱인지 */
    @GetMapping("/info")
    public Map<String, Object> info() {
        return Map.of("version", version(), "dataDir", properties.dataDir(), "desktop", properties.desktop());
    }

    /** [입금콕 끄기] */
    @PostMapping("/shutdown")
    public void shutdown() {
        launcher.shutdown();
    }

    private String version() {
        BuildProperties build = buildProperties.getIfAvailable();
        return build == null ? VERSION : build.getVersion();
    }
}
