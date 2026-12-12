package io.github.ryanputraa.pantau.monitor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class StatusMatcherTest {

    @Test
    void blankMeansTwoHundredToThreeNinetyNine() {
        StatusMatcher m = StatusMatcher.parse(null);
        assertThat(m.matches(200)).isTrue();
        assertThat(m.matches(399)).isTrue();
        assertThat(m.matches(404)).isFalse();
        assertThat(StatusMatcher.parse("  ").matches(301)).isTrue();
    }

    @Test
    void listsAndRangesCombine() {
        StatusMatcher m = StatusMatcher.parse("200-204, 401,418");
        assertThat(m.matches(204)).isTrue();
        assertThat(m.matches(205)).isFalse();
        assertThat(m.matches(401)).isTrue();
        assertThat(m.matches(418)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "200-", "300-200", "99", "600", "200,,201"})
    void rejectsBadSpecs(String spec) {
        assertThatThrownBy(() -> StatusMatcher.parse(spec)).isInstanceOf(IllegalArgumentException.class);
    }
}
