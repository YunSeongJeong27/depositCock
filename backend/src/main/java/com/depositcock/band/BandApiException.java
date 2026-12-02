package com.depositcock.band;

import java.util.Set;

import com.depositcock.common.ApiException;
import com.depositcock.common.ErrorCode;
import lombok.Getter;

/**
 * 밴드 API 실패 (docs/v2/design.md 8-5 오류 처리, 13-5-5). 밴드 result_code 를 화면 문구(ErrorCode)로 바꾼다.
 * resultCode: 밴드가 준 result_code. 연결 실패는 -1, 응답을 못 읽음은 -2
 */
@Getter
public class BandApiException extends ApiException {

    public static final int UNREACHABLE = -1;
    public static final int UNREADABLE = -2;

    /** 토큰이 없거나 만료 (8-5 10401). 300 은 v1 때 가짜 토큰으로 받은 값 (9장, 공식 표에는 없음) */
    private static final Set<Integer> TOKEN = Set.of(10401, 300);
    private static final Set<Integer> QUOTA = Set.of(1001, 1002);
    private static final Set<Integer> BAND_ACCESS = Set.of(60102, 60200, 60203, 60204, 60401);
    private static final Set<Integer> PERMISSION = Set.of(10403, 2142, 60106, 60400);

    private final int resultCode;
    private final String bandMessage;

    private BandApiException(ErrorCode code, int resultCode, String bandMessage, Object... args) {
        super(code, args);
        this.resultCode = resultCode;
        this.bandMessage = bandMessage;
    }

    public static BandApiException of(int resultCode, String bandMessage) {
        String message = bandMessage == null ? "" : bandMessage;
        if (resultCode == UNREACHABLE) {
            return new BandApiException(ErrorCode.BAND_UNREACHABLE, resultCode, message);
        }
        if (resultCode == UNREADABLE) {
            return new BandApiException(ErrorCode.BAND_RESPONSE_UNREADABLE, resultCode, message);
        }
        if (TOKEN.contains(resultCode)) {
            return new BandApiException(ErrorCode.BAND_TOKEN_INVALID, resultCode, message);
        }
        if (resultCode == 1003) {
            return new BandApiException(ErrorCode.BAND_COOLDOWN, resultCode, message);
        }
        if (QUOTA.contains(resultCode)) {
            return new BandApiException(ErrorCode.BAND_QUOTA, resultCode, message, resultCode, message);
        }
        if (BAND_ACCESS.contains(resultCode)) {
            return new BandApiException(ErrorCode.BAND_NOT_ACCESSIBLE, resultCode, message, resultCode, message);
        }
        if (PERMISSION.contains(resultCode)) {
            return new BandApiException(ErrorCode.BAND_NO_PERMISSION, resultCode, message, resultCode, message);
        }
        if (resultCode == 3001) {
            return new BandApiException(ErrorCode.BAND_TEXT_TOO_LONG, resultCode, message);
        }
        return new BandApiException(ErrorCode.BAND_ERROR, resultCode, message, resultCode, message);
    }

    public boolean isCooldown() {
        return resultCode == 1003;
    }

    public boolean isTokenProblem() {
        return TOKEN.contains(resultCode);
    }
}
