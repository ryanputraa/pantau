package io.github.ryanputraa.pantau.monitor;

import java.util.ArrayList;
import java.util.List;

/**
 * Which HTTP status codes count as up, written as a list of codes and ranges such as {@code 200-299,301}.
 * A blank spec means 200-399.
 */
public final class StatusMatcher {

    public static final String DEFAULT = "200-399";

    private record Range(int from, int to) {}

    private final List<Range> ranges;

    private StatusMatcher(List<Range> ranges) {
        this.ranges = ranges;
    }

    public static StatusMatcher parse(String spec) {
        String text = spec == null || spec.isBlank() ? DEFAULT : spec;
        List<Range> ranges = new ArrayList<>();
        for (String part : text.split(",")) {
            String p = part.trim();
            if (p.isEmpty()) {
                throw new IllegalArgumentException("empty entry in status list: " + text);
            }
            int dash = p.indexOf('-');
            int from;
            int to;
            try {
                if (dash < 0) {
                    from = to = Integer.parseInt(p);
                } else {
                    from = Integer.parseInt(p.substring(0, dash).trim());
                    to = Integer.parseInt(p.substring(dash + 1).trim());
                }
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("not a status code or range: " + p);
            }
            if (from < 100 || to > 599 || from > to) {
                throw new IllegalArgumentException("status range out of bounds: " + p);
            }
            ranges.add(new Range(from, to));
        }
        return new StatusMatcher(List.copyOf(ranges));
    }

    public boolean matches(int status) {
        for (Range r : ranges) {
            if (status >= r.from && status <= r.to) {
                return true;
            }
        }
        return false;
    }
}
