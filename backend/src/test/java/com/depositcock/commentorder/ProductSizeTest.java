package com.depositcock.commentorder;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class ProductSizeTest {

    @ParameterizedTest(name = "{0} → {1} {2}")
    @CsvSource({"1.5KG,1500,WEIGHT", "500g,500,WEIGHT", "1키로,1000,WEIGHT", "2 킬로,2000,WEIGHT", "1L,1000,VOLUME",
            "750ml,750,VOLUME", "1.8리터,1800,VOLUME"})
    void parse(String text, String amount, ProductSize.Kind kind) {
        ProductSize size = ProductSize.parse(text);
        assertThat(size).as(text).isNotNull();
        assertThat(size.amount()).isEqualByComparingTo(new BigDecimal(amount));
        assertThat(size.kind()).isEqualTo(kind);
    }

    @ParameterizedTest
    @CsvSource({"abc", "1.5KG 2팩", "0kg", "'  '"})
    void notASize(String text) {
        assertThat(ProductSize.parse(text)).as(text).isNull();
    }

    @Test
    void multiples() {
        ProductSize threeKilo = ProductSize.parse("3kg");
        assertThat(threeKilo.multipleOf(ProductSize.parse("1.5KG"))).isEqualTo(2);
        assertThat(threeKilo.multipleOf(ProductSize.parse("2KG"))).isNull();
        assertThat(threeKilo.multipleOf(ProductSize.parse("1L"))).isNull();
        assertThat(threeKilo.sameAs(ProductSize.parse("3000g"))).isTrue();
    }
}
