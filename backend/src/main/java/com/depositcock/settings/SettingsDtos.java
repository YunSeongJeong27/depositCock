package com.depositcock.settings;

import java.util.List;

import com.depositcock.band.BandModels.Band;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.NoArgsConstructor;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class SettingsDtos {

    /**
     * 설정 화면. 토큰은 앞뒤 몇 글자만 (tokenMasked).
     */
    @Builder
    public record SettingsResponse(boolean bandConnected, String tokenMasked, String bandUserName,
                                   int syncIntervalSeconds, int callIntervalSeconds,
                                   boolean replyOrderEnabled, String replyOrderTemplate,
                                   boolean replyCancelEnabled, String replyCancelTemplate,
                                   boolean replyPaidEnabled, String replyPaidTemplate,
                                   String replyOrderPreview, String replyCancelPreview, String replyPaidPreview) {
    }

    public record TokenRequest(@NotBlank(message = "TOKEN_REQUIRED") @Size(max = 2000, message = "TOKEN_TOO_LONG") String token) {
    }

    /** 토큰을 넣고 연결 확인한 결과: 판매자 이름 + 권한을 준 밴드 목록 */
    public record ConnectResponse(String userName, List<Band> bands) {
    }

    public record SyncRequest(
            @Min(value = Settings.MIN_SYNC_SECONDS, message = "SYNC_INTERVAL_RANGE")
            @Max(value = Settings.MAX_SYNC_SECONDS, message = "SYNC_INTERVAL_RANGE") int syncIntervalSeconds,
            @Min(value = Settings.MIN_CALL_SECONDS, message = "CALL_INTERVAL_RANGE")
            @Max(value = Settings.MAX_CALL_SECONDS, message = "CALL_INTERVAL_RANGE") int callIntervalSeconds) {
    }

    public record RepliesRequest(
            boolean orderEnabled,
            @NotBlank(message = "TEMPLATE_REQUIRED") @Size(max = 1000, message = "TEMPLATE_TOO_LONG") String orderTemplate,
            boolean cancelEnabled,
            @NotBlank(message = "TEMPLATE_REQUIRED") @Size(max = 1000, message = "TEMPLATE_TOO_LONG") String cancelTemplate,
            boolean paidEnabled,
            @NotBlank(message = "TEMPLATE_REQUIRED") @Size(max = 1000, message = "TEMPLATE_TOO_LONG") String paidTemplate) {
    }
}
