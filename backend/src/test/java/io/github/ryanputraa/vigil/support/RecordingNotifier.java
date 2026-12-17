package io.github.ryanputraa.vigil.support;

import io.github.ryanputraa.vigil.notify.Alert;
import io.github.ryanputraa.vigil.notify.Notifier;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public class RecordingNotifier implements Notifier {

    public final List<Alert> alerts = new CopyOnWriteArrayList<>();

    @Override
    public void notify(Alert alert) {
        alerts.add(alert);
    }
}
