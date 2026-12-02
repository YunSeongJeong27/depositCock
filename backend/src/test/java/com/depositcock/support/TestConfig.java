package com.depositcock.support;

import com.depositcock.app.LocalOnlyFilter;
import org.springframework.boot.test.autoconfigure.web.servlet.MockMvcBuilderCustomizer;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/** 테스트: 밴드 API 를 가짜로, 모든 MockMvc 요청에 입금콕 화면처럼 전용 헤더를 붙인다 (LocalOnlyFilter 통과용) */
@TestConfiguration
public class TestConfig {

    @Bean
    @Primary
    FakeBandApi fakeBandApi() {
        return new FakeBandApi();
    }

    @Bean
    MockMvcBuilderCustomizer localHeaderByDefault() {
        return builder -> builder.defaultRequest(get("/").header(LocalOnlyFilter.HEADER, LocalOnlyFilter.HEADER_VALUE));
    }
}
