package com.depositcock.band;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class BandTextTest {

    @Test
    void removesBandTags() {
        // 가이드 응답 예시 그대로 (8-2·8-4·8-10)
        assertThat(BandText.plain("Cotents <band:refer user_no=\"\">Jordan</band:refer>   <band:hashtag>#food</band:hashtag>"))
                .isEqualTo("Cotents Jordan   #food");
        assertThat(BandText.plain("This is Cotents.\n To be continue... <band:attachment type=\"photo\" id=\"3452\" />"))
                .isEqualTo("This is Cotents.\n To be continue...");
        assertThat(BandText.plain("1번 &lt;2개&gt;")).isEqualTo("1번 <2개>");
        assertThat(BandText.firstLine("\n\n🦀 게장 공구\n1번", 100)).isEqualTo("🦀 게장 공구");
    }
}
