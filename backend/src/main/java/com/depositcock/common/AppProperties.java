package com.depositcock.common;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * application.yml 의 app.* 설정.
 *
 * @param port             판매자 PC 에서 화면을 여는 포트
 * @param dataDir          DB·로그를 두는 데이터 폴더 (AppPaths 가 정함)
 * @param desktop          설치 앱으로 켰는지 (브라우저 자동 열기, 메뉴 막대 아이콘)
 * @param schedulerEnabled 새 댓글 자동 가져오기·확인 댓글 보내기 스케줄러를 돌릴지 (테스트에서는 끔)
 */
@ConfigurationProperties(prefix = "app")
public record AppProperties(
        String zone,
        int port,
        String dataDir,
        boolean desktop,
        boolean schedulerEnabled,
        Band band
) {
    public record Band(String baseUrl) {
    }
}
