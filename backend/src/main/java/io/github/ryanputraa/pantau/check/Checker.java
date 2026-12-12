package io.github.ryanputraa.pantau.check;

import io.github.ryanputraa.pantau.monitor.Monitor;
import io.github.ryanputraa.pantau.monitor.MonitorType;

/** Runs one kind of check. Implementations never throw; failures come back as a down outcome. */
public interface Checker {

    MonitorType type();

    CheckOutcome check(Monitor monitor);
}
