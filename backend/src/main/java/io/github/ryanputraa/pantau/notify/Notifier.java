package io.github.ryanputraa.pantau.notify;

/** Hears about monitors going down and coming back. */
public interface Notifier {

    void notify(Alert alert);
}
