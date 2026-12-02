package com.depositcock.settings;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 설정 읽기·쓰기. 값이 없으면 SettingKey 의 처음 값 */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class Settings {

    public static final int MIN_SYNC_SECONDS = 30;
    public static final int MAX_SYNC_SECONDS = 3600;
    public static final int MIN_CALL_SECONDS = 1;
    public static final int MAX_CALL_SECONDS = 60;

    private final AppSettingRepository repository;
    private final Clock clock;

    public String get(SettingKey key) {
        return repository.findById(key.getKey()).map(AppSetting::getValue).orElse(key.getDefaultValue());
    }

    @Transactional
    public void set(SettingKey key, String value) {
        LocalDateTime now = LocalDateTime.now(clock);
        if (value == null) {
            repository.deleteById(key.getKey());
            return;
        }
        repository.findById(key.getKey()).ifPresentOrElse(s -> s.change(value, now),
                () -> repository.save(new AppSetting(key.getKey(), value, now)));
    }

    public Optional<String> bandToken() {
        String token = get(SettingKey.BAND_TOKEN);
        return token == null || token.isBlank() ? Optional.empty() : Optional.of(token);
    }

    public boolean bool(SettingKey key) {
        return Boolean.parseBoolean(get(key));
    }

    public int number(SettingKey key, int min, int max) {
        try {
            int value = Integer.parseInt(get(key));
            return Math.max(min, Math.min(max, value));
        } catch (NumberFormatException e) {
            return Integer.parseInt(key.getDefaultValue());
        }
    }

    public int syncIntervalSeconds() {
        return number(SettingKey.SYNC_INTERVAL_SECONDS, MIN_SYNC_SECONDS, MAX_SYNC_SECONDS);
    }

    public int callIntervalSeconds() {
        return number(SettingKey.CALL_INTERVAL_SECONDS, MIN_CALL_SECONDS, MAX_CALL_SECONDS);
    }

    /** 화면 표시용: 앞 4자·뒤 4자만 ("ZQAA…3xYz") */
    public static String mask(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        return token.length() <= 10 ? "…" : token.substring(0, 4) + "…" + token.substring(token.length() - 4);
    }
}
