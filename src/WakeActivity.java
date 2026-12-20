package io.github.seojunpark2.recentcloser;

import android.app.Activity;
import android.os.Bundle;

public final class WakeActivity extends Activity {
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        Closer service = Closer.connected;
        if (service == null || !service.registerWakeActivity(this, getIntent().getIntExtra("generation", -1))) {
            finishAndRemoveTask();
            return;
        }
        setShowWhenLocked(true);
        setTurnScreenOn(true);
    }
}
