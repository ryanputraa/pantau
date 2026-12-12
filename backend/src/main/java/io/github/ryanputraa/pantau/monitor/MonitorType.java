package io.github.ryanputraa.pantau.monitor;

public enum MonitorType {
    /** GET a URL; up when the status matches and, if set, the body contains the keyword. */
    HTTP,
    /** Open a TCP connection to host:port. */
    TCP
}
