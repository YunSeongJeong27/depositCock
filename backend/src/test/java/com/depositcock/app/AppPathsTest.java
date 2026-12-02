package com.depositcock.app;

import java.nio.file.Path;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AppPathsTest {

    @Test
    void dataFolderPerOs() {
        assertThat(AppPaths.desktopDataDir("Mac OS X", "/Users/yun", null))
                .isEqualTo(Path.of("/Users/yun", "Library", "Application Support", "DepositCock"));
        assertThat(AppPaths.desktopDataDir("Windows 11", "C:\\Users\\yun", "C:\\Users\\yun\\AppData\\Roaming"))
                .isEqualTo(Path.of("C:\\Users\\yun\\AppData\\Roaming", "DepositCock"));
        assertThat(AppPaths.desktopDataDir("Linux", "/home/yun", null))
                .isEqualTo(Path.of("/home/yun", ".local", "share", "DepositCock"));
    }
}
