package io.github.ryanputraa.pantau.status;

import java.util.Locale;

/** A small two-part SVG badge in the style READMEs already use. */
public final class Badge {

    public static final String GREEN = "#2ea043";
    public static final String YELLOW = "#bf8700";
    public static final String RED = "#cf222e";
    public static final String GREY = "#6e7781";

    private Badge() {}

    public static String svg(String label, String value, String color) {
        int labelWidth = textWidth(label) + 12;
        int valueWidth = textWidth(value) + 12;
        int total = labelWidth + valueWidth;
        String l = escape(label);
        String v = escape(value);
        return """
                <svg xmlns="http://www.w3.org/2000/svg" width="%1$d" height="20" role="img" aria-label="%2$s: %3$s">\
                <title>%2$s: %3$s</title>\
                <linearGradient id="s" x2="0" y2="100%%"><stop offset="0" stop-color="#bbb" stop-opacity=".1"/>\
                <stop offset="1" stop-opacity=".1"/></linearGradient>\
                <clipPath id="r"><rect width="%1$d" height="20" rx="3" fill="#fff"/></clipPath>\
                <g clip-path="url(#r)"><rect width="%4$d" height="20" fill="#555"/>\
                <rect x="%4$d" width="%5$d" height="20" fill="%6$s"/>\
                <rect width="%1$d" height="20" fill="url(#s)"/></g>\
                <g fill="#fff" text-anchor="middle" font-family="Verdana,Geneva,DejaVu Sans,sans-serif" font-size="11">\
                <text x="%7$d" y="14">%2$s</text><text x="%8$d" y="14">%3$s</text></g></svg>"""
                .formatted(total, l, v, labelWidth, valueWidth, color, labelWidth / 2, labelWidth + valueWidth / 2);
    }

    /** Rough width of Verdana 11px text; close enough that the badge never clips. */
    static int textWidth(String text) {
        double width = 0;
        for (char c : text.toCharArray()) {
            if ("il.:|!'".indexOf(c) >= 0) {
                width += 3.5;
            } else if ("mwMW%".indexOf(c) >= 0) {
                width += 10;
            } else if (Character.isUpperCase(c) || Character.isDigit(c)) {
                width += 7.5;
            } else {
                width += 6.5;
            }
        }
        return (int) Math.ceil(width);
    }

    static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    public static String uptimeColor(double uptime) {
        if (uptime >= 0.999) {
            return GREEN;
        }
        return uptime >= 0.99 ? YELLOW : RED;
    }

    /** 0.99987 → "99.98%"; truncates rather than rounds so 99.999% never shows as 100%. */
    public static String percent(double uptime) {
        if (uptime >= 1.0) {
            return "100%";
        }
        // The small nudge stops binary rounding from turning 0.29 into 28.99%; the cap keeps anything short of
        // 100% from showing as 100.00%.
        long hundredths = Math.min(9_999, (long) Math.floor(uptime * 10_000 + 1e-9));
        return String.format(Locale.ROOT, "%d.%02d%%", hundredths / 100, hundredths % 100);
    }
}
