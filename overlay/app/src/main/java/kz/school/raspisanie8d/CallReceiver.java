package kz.school.raspisanie8d;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import org.json.JSONObject;

/** Кнопка «Отклонить» в уведомлении о звонке. */
public class CallReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        final Context app = c.getApplicationContext();
        final String id = i.getStringExtra("cid");
        Notifs.cancelCall(app);
        if (id == null || id.isEmpty()) return;
        final PendingResult pr = goAsync();
        new Thread(() -> {
            try {
                Gate.clubPost(app, "call/end", new JSONObject().put("id", id).toString());
            } catch (Exception ignored) {
                // нет сети — звонок сам закончится по таймеру
            }
            pr.finish();
        }, "call-decline").start();
    }
}
