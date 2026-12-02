package com.depositcock;

import java.nio.file.Path;
import java.util.TimeZone;

import com.depositcock.app.AppPaths;
import com.depositcock.app.DesktopLauncher;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 입금콕 v2. 판매자 PC 에서 켜면 그 PC 안(127.0.0.1)에서만 열리는 화면을 띄운다 (docs/v2/design.md 13-5-9).
 * 설치 앱은 -Ddepositcock.desktop=true 로 켠다: 데이터 폴더를 운영체제의 앱 데이터 폴더로 정하고, 이미 켜져 있으면
 * 브라우저만 열고 끝낸다. 개발 실행(./mvnw spring-boot:run)은 backend/data 를 쓴다.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling
public class DepositcockApplication {

    static {
        // 한국 시각 기준 (밴드 댓글 시각·입금 시각·화면 표시). 판매자 PC 의 시간대 설정과 상관없이 맞춘다
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Seoul"));
    }

    public static void main(String[] args) {
        boolean desktop = Boolean.getBoolean("depositcock.desktop");
        if (desktop) {
            int port = Integer.getInteger("depositcock.port", AppPaths.DEFAULT_PORT);
            if (!DesktopLauncher.prepare(port)) {
                return; // 이미 켜져 있어 브라우저만 열었거나, 포트를 다른 프로그램이 쓰고 있어 안내하고 끝냄
            }
            Path dataDir = AppPaths.desktopDataDir();
            System.setProperty("app.data-dir", dataDir.toString());
            System.setProperty("app.desktop", "true");
            System.setProperty("app.port", String.valueOf(port));
            System.setProperty("spring.profiles.active", "desktop");
        }
        SpringApplication application = new SpringApplication(DepositcockApplication.class);
        // 설치 앱은 메뉴 막대 아이콘(AWT)을 쓰므로 headless 를 끈다
        application.setHeadless(!desktop);
        application.run(args);
    }
}
