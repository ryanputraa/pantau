package io.github.ryanputraa.pantau.monitor;

public class MonitorNotFoundException extends RuntimeException {

    public MonitorNotFoundException(Object key) {
        super("no monitor " + key);
    }
}
