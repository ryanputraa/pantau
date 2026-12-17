package io.github.ryanputraa.vigil.notify;

/** Hears about monitors going down and coming back. */
public interface Notifier {

    void notify(Alert alert);
}
