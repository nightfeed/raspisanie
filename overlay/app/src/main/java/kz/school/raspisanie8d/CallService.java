package kz.school.raspisanie8d;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;

/** Держит звонок живым, когда приложение свёрнуто (иначе Android отключит микрофон). */
public class CallService extends Service {
    private static final String CH = "call_live";
    private static final int ID = 4402;

    static void start(Context c, String nick) {
        try {
            c.getApplicationContext().startForegroundService(new Intent(c, CallService.class).putExtra("nick", nick == null ? "" : nick));
        } catch (Exception ignored) {
            // нельзя запустить из фона — звонок идёт, пока приложение открыто
        }
    }

    static void stop(Context c) {
        try {
            c.getApplicationContext().stopService(new Intent(c, CallService.class));
        } catch (Exception ignored) {
            // не запущена
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String nick = intent == null ? "" : intent.getStringExtra("nick");
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (nm != null && nm.getNotificationChannel(CH) == null) {
            NotificationChannel ch = new NotificationChannel(CH, "Идёт звонок", NotificationManager.IMPORTANCE_LOW);
            ch.setDescription("Показывается, пока идёт звонок");
            nm.createNotificationChannel(ch);
        }
        Intent open = new Intent(this, MainActivity.class).putExtra("open", "calling")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent pi = PendingIntent.getActivity(this, 14, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification n = new Notification.Builder(this, CH)
                .setSmallIcon(R.drawable.ic_chat)
                .setColor(0xFF2FBF71)
                .setContentTitle("Идёт звонок")
                .setContentText(nick == null || nick.isEmpty() ? "Голосовой звонок" : nick)
                .setOngoing(true)
                .setCategory(Notification.CATEGORY_CALL)
                .setContentIntent(pi)
                .build();
        try {
            if (Build.VERSION.SDK_INT >= 29) startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE);
            else startForeground(ID, n);
        } catch (Exception e) {
            // нет разрешения на микрофон или запуск из фона запрещён
            stopSelf();
        }
        return START_NOT_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
