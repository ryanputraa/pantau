package io.github.ryanputraa.pantau.monitor;

public class CheckAlreadyRunningException extends RuntimeException {

    public CheckAlreadyRunningException() {
        super("a check for this monitor is already running");
    }
}
