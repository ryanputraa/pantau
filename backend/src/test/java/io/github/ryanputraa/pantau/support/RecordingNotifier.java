package io.github.ryanputraa.pantau.support;

import io.github.ryanputraa.pantau.notify.Alert;
import io.github.ryanputraa.pantau.notify.Notifier;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public class RecordingNotifier implements Notifier {

    public final List<Alert> alerts = new CopyOnWriteArrayList<>();

    @Override
    public void notify(Alert alert) {
        alerts.add(alert);
    }
}
