package io.github.ryanputraa.vigil.check;

import io.github.ryanputraa.vigil.monitor.Monitor;
import io.github.ryanputraa.vigil.monitor.MonitorType;

/** Runs one kind of check. Implementations never throw; failures come back as a down outcome. */
public interface Checker {

    MonitorType type();

    CheckOutcome check(Monitor monitor);
}
