package io.github.ryanputraa.vigil.monitor;

public class CheckAlreadyRunningException extends RuntimeException {

    public CheckAlreadyRunningException() {
        super("a check for this monitor is already running");
    }
}
