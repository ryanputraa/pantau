package io.github.ryanputraa.pantau.status;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class BadgeTest {

    @Test
    void percentTruncatesSoNinesNeverRoundUpToAHundred() {
        assertThat(Badge.percent(1.0)).isEqualTo("100%");
        assertThat(Badge.percent(0.99999)).isEqualTo("99.99%");
        assertThat(Badge.percent(0.98765)).isEqualTo("98.76%");
        assertThat(Badge.percent(0.5)).isEqualTo("50.00%");
        assertThat(Badge.percent(0.0)).isEqualTo("0.00%");
    }

    @Test
    void percentIsNotThrownOffByBinaryRounding() {
        // 0.29 * 10000 is 2899.9999999999995 in floating point.
        assertThat(Badge.percent(29.0 / 100)).isEqualTo("29.00%");
        assertThat(Badge.percent(0.57)).isEqualTo("57.00%");
        assertThat(Badge.percent(1 - 1e-12)).isEqualTo("99.99%");
    }

    @Test
    void colorFollowsUptime() {
        assertThat(Badge.uptimeColor(0.9995)).isEqualTo(Badge.GREEN);
        assertThat(Badge.uptimeColor(0.995)).isEqualTo(Badge.YELLOW);
        assertThat(Badge.uptimeColor(0.95)).isEqualTo(Badge.RED);
    }

    @Test
    void svgEscapesTextAndSizesBothHalves() {
        String svg = Badge.svg("a<b>", "up & running", Badge.GREEN);
        assertThat(svg).startsWith("<svg").endsWith("</svg>")
                .contains("a&lt;b&gt;", "up &amp; running", "fill=\"#2ea043\"")
                .doesNotContain("<b>");
        assertThat(Badge.textWidth("WWW")).isGreaterThan(Badge.textWidth("iii"));
    }
}
