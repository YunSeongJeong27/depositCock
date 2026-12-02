package com.depositcock.settings;

import com.depositcock.band.BandApi;
import com.depositcock.band.BandModels.Profile;
import com.depositcock.reply.ReplyTemplates;
import com.depositcock.settings.SettingsDtos.ConnectResponse;
import com.depositcock.settings.SettingsDtos.RepliesRequest;
import com.depositcock.settings.SettingsDtos.SettingsResponse;
import com.depositcock.settings.SettingsDtos.SyncRequest;
import com.depositcock.settings.SettingsDtos.TokenRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 설정 화면 (2026-12-02 Q7: 프로그램 안에서 토큰 붙여넣기·연결 확인, 13-5-6) */
@RestController
@RequestMapping("/api/settings")
@RequiredArgsConstructor
public class SettingsController {

    private final Settings settings;
    private final BandApi bandApi;

    @GetMapping
    public SettingsResponse get() {
        String sampleItems = "양념게장 1.5KG 2개";
        String sampleAccount = "토스뱅크 1000-0000-0000 홍길동";
        return SettingsResponse.builder()
                .bandConnected(settings.bandToken().isPresent())
                .tokenMasked(Settings.mask(settings.get(SettingKey.BAND_TOKEN)))
                .bandUserName(settings.get(SettingKey.BAND_USER_NAME))
                .syncIntervalSeconds(settings.syncIntervalSeconds())
                .callIntervalSeconds(settings.callIntervalSeconds())
                .replyOrderEnabled(settings.bool(SettingKey.REPLY_ORDER_ENABLED))
                .replyOrderTemplate(settings.get(SettingKey.REPLY_ORDER_TEMPLATE))
                .replyCancelEnabled(settings.bool(SettingKey.REPLY_CANCEL_ENABLED))
                .replyCancelTemplate(settings.get(SettingKey.REPLY_CANCEL_TEMPLATE))
                .replyPaidEnabled(settings.bool(SettingKey.REPLY_PAID_ENABLED))
                .replyPaidTemplate(settings.get(SettingKey.REPLY_PAID_TEMPLATE))
                .replyOrderPreview(ReplyTemplates.fill(settings.get(SettingKey.REPLY_ORDER_TEMPLATE), "꼭지맘 217-1505",
                        sampleItems, "70,000원", sampleAccount, "양념게장 공구"))
                .replyCancelPreview(ReplyTemplates.fill(settings.get(SettingKey.REPLY_CANCEL_TEMPLATE), "꼭지맘 217-1505",
                        sampleItems, "70,000원", sampleAccount, "양념게장 공구"))
                .replyPaidPreview(ReplyTemplates.fill(settings.get(SettingKey.REPLY_PAID_TEMPLATE), "꼭지맘 217-1505",
                        sampleItems, "70,000원", sampleAccount, "양념게장 공구"))
                .build();
    }

    /**
     * 토큰 넣기: 사용자 정보 조회·밴드 목록 조회로 맞는 토큰인지 확인한 뒤 저장한다 (틀리면 저장하지 않음).
     * 토큰은 판매자 PC 의 데이터 폴더 DB 에만 둔다 (7장)
     */
    @PutMapping("/band-token")
    public ConnectResponse saveToken(@Valid @RequestBody TokenRequest request) {
        String token = request.token().trim();
        Profile profile = bandApi.profile(token, null);
        var bands = bandApi.bands(token);
        settings.set(SettingKey.BAND_TOKEN, token);
        settings.set(SettingKey.BAND_USER_NAME, profile.name());
        settings.set(SettingKey.BAND_USER_KEY, profile.userKey());
        return new ConnectResponse(profile.name(), bands);
    }

    @DeleteMapping("/band-token")
    public void deleteToken() {
        settings.set(SettingKey.BAND_TOKEN, null);
        settings.set(SettingKey.BAND_USER_NAME, null);
        settings.set(SettingKey.BAND_USER_KEY, null);
    }

    @PutMapping("/sync")
    public SettingsResponse saveSync(@Valid @RequestBody SyncRequest request) {
        settings.set(SettingKey.SYNC_INTERVAL_SECONDS, String.valueOf(request.syncIntervalSeconds()));
        settings.set(SettingKey.CALL_INTERVAL_SECONDS, String.valueOf(request.callIntervalSeconds()));
        return get();
    }

    @PutMapping("/replies")
    public SettingsResponse saveReplies(@Valid @RequestBody RepliesRequest request) {
        settings.set(SettingKey.REPLY_ORDER_ENABLED, String.valueOf(request.orderEnabled()));
        settings.set(SettingKey.REPLY_ORDER_TEMPLATE, request.orderTemplate().trim());
        settings.set(SettingKey.REPLY_CANCEL_ENABLED, String.valueOf(request.cancelEnabled()));
        settings.set(SettingKey.REPLY_CANCEL_TEMPLATE, request.cancelTemplate().trim());
        settings.set(SettingKey.REPLY_PAID_ENABLED, String.valueOf(request.paidEnabled()));
        settings.set(SettingKey.REPLY_PAID_TEMPLATE, request.paidTemplate().trim());
        return get();
    }
}
