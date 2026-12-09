package kz.school.raspisanie8d;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Icon;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.net.Uri;

/** Уведомления личных сообщений и входящих звонков. */
final class Notifs {
    private Notifs() {}

    static final String CH_DM = "dm", CH_CALL = "calls";
    static final int NOTIF_CALL = 4401;

    private static boolean ok(Context c) {
        return ChatJob.permitted(c);
    }

    /** Новое личное сообщение (приложение закрыто или свёрнуто). */
    static void dm(Context c, String pid, String nick, String text) {
        if (!ok(c)) return;
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm == null) return;
        if (nm.getNotificationChannel(CH_DM) == null) {
            NotificationChannel ch = new NotificationChannel(CH_DM, "Личные сообщения", NotificationManager.IMPORTANCE_HIGH);
            ch.setDescription("Сообщения от одноклассников один на один");
            nm.createNotificationChannel(ch);
        }
        String t = text.replace('\n', ' ');
        if (t.length() > 160) t = t.substring(0, 159) + "…";
        Intent open = new Intent(c, MainActivity.class).putExtra("open", "dm").putExtra("pid", pid).putExtra("nick", nick)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        int code = 100 + (pid.hashCode() & 0xFFFF);
        PendingIntent pi = PendingIntent.getActivity(c, code, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification n = new Notification.Builder(c, CH_DM)
                .setSmallIcon(R.drawable.ic_chat)
                .setColor(0xFFFF2D78)
                .setContentTitle(nick)
                .setContentText(t)
                .setStyle(new Notification.BigTextStyle().bigText(t))
                .setContentIntent(pi)
                .setAutoCancel(true)
                .setCategory(Notification.CATEGORY_MESSAGE)
                .build();
        nm.notify(4500 + (pid.hashCode() & 0xFFF), n);
    }

    /** Нам звонят, а приложение закрыто: уведомление с рингтоном, на экране блокировки — на весь экран. */
    static void incomingCall(Context c, String id, String pid, String nick) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm == null) return;
        if (nm.getNotificationChannel(CH_CALL) == null) {
            NotificationChannel ch = new NotificationChannel(CH_CALL, "Звонки", NotificationManager.IMPORTANCE_HIGH);
            ch.setDescription("Входящие голосовые звонки");
            Uri ring = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
            ch.setSound(ring, new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build());
            ch.enableVibration(true);
            ch.setVibrationPattern(new long[]{0, 700, 700, 700, 700});
            ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
            nm.createNotificationChannel(ch);
        }
        int fl = Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP;
        Intent open = new Intent(c, MainActivity.class).putExtra("open", "call").putExtra("cid", id).putExtra("pid", pid).putExtra("nick", nick).addFlags(fl);
        Intent answer = new Intent(c, MainActivity.class).putExtra("open", "call").putExtra("cid", id).putExtra("pid", pid).putExtra("nick", nick).putExtra("act", "answer").addFlags(fl);
        Intent decline = new Intent(c, CallReceiver.class).putExtra("cid", id);
        int imm = PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT;
        PendingIntent piOpen = PendingIntent.getActivity(c, 11, open, imm);
        PendingIntent piAnswer = PendingIntent.getActivity(c, 12, answer, imm);
        PendingIntent piDecline = PendingIntent.getBroadcast(c, 13, decline, imm);
        Icon ic = Icon.createWithResource(c, R.drawable.ic_chat);
        Notification n = new Notification.Builder(c, CH_CALL)
                .setSmallIcon(R.drawable.ic_chat)
                .setColor(0xFF2FBF71)
                .setContentTitle(nick)
                .setContentText("Входящий звонок")
                .setCategory(Notification.CATEGORY_CALL)
                .setOngoing(true)
                .setAutoCancel(true)
                .setTimeoutAfter(45_000)
                .setContentIntent(piOpen)
                .setFullScreenIntent(piOpen, true)
                .addAction(new Notification.Action.Builder(ic, "Отклонить", piDecline).build())
                .addAction(new Notification.Action.Builder(ic, "Ответить", piAnswer).build())
                .build();
        n.flags |= Notification.FLAG_INSISTENT; // рингтон повторяется, пока не ответишь
        nm.notify(NOTIF_CALL, n);
    }

    static void cancelCall(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm != null) nm.cancel(NOTIF_CALL);
    }
}
