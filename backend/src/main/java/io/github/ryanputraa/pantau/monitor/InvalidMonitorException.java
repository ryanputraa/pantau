package io.github.ryanputraa.pantau.monitor;

import java.util.Map;

/** A request that passed bean validation but still doesn't make a usable monitor. */
public class InvalidMonitorException extends RuntimeException {

    private final Map<String, String> fields;

    public InvalidMonitorException(String field, String message) {
        super(field + ": " + message);
        this.fields = Map.of(field, message);
    }

    public Map<String, String> fields() {
        return fields;
    }
}
