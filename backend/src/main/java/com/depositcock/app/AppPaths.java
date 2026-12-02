package com.depositcock.app;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/**
 * 설치 앱의 데이터 폴더 (DB·로그). 판매자 PC 의 사용자 폴더 아래, 운영체제가 앱 데이터를 두는 곳 (13-5-9).
 * 맥: ~/Library/Application Support/DepositCock, Windows: %APPDATA%\DepositCock, 그 밖: ~/.local/share/DepositCock
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class AppPaths {

    public static final int DEFAULT_PORT = 17080;
    static final String FOLDER = "DepositCock";

    public static Path desktopDataDir() {
        Path dir = desktopDataDir(System.getProperty("os.name", ""), System.getProperty("user.home"), System.getenv("APPDATA"));
        try {
            Files.createDirectories(dir);
        } catch (IOException e) {
            throw new UncheckedIOException("데이터 폴더를 만들 수 없습니다: " + dir, e);
        }
        return dir;
    }

    static Path desktopDataDir(String osName, String userHome, String appData) {
        String os = osName.toLowerCase(Locale.ROOT);
        if (os.contains("mac")) {
            return Path.of(userHome, "Library", "Application Support", FOLDER);
        }
        if (os.contains("win")) {
            return appData != null && !appData.isBlank() ? Path.of(appData, FOLDER)
                    : Path.of(userHome, "AppData", "Roaming", FOLDER);
        }
        return Path.of(userHome, ".local", "share", FOLDER);
    }
}
