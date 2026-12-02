package com.depositcock.settings;

import java.time.LocalDateTime;

import com.depositcock.common.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 프로그램 설정 한 줄 (키 목록은 SettingKey) */
@Entity
@Table(name = "app_setting")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AppSetting extends BaseTimeEntity {

    @Id
    @Column(name = "setting_key")
    private String key;

    @Column(name = "setting_value", nullable = false)
    private String value;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    AppSetting(String key, String value, LocalDateTime now) {
        this.key = key;
        this.value = value;
        this.updatedAt = now;
    }

    void change(String value, LocalDateTime now) {
        this.value = value;
        this.updatedAt = now;
    }
}
