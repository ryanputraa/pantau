package io.github.ryanputraa.pantau.monitor;

public enum MonitorState {
    /** Not checked yet, or failing but not past the failure threshold since the last known state. */
    UNKNOWN,
    UP,
    DOWN,
    PAUSED
}
