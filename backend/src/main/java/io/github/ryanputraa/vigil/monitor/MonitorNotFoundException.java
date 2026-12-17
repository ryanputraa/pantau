package io.github.ryanputraa.vigil.monitor;

public class MonitorNotFoundException extends RuntimeException {

    public MonitorNotFoundException(Object key) {
        super("no monitor " + key);
    }
}
