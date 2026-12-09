package kz.school.raspisanie8d;

import android.app.Application;

/** Поднимает Firebase сразу при старте процесса — пуш может разбудить приложение, когда оно закрыто. */
public class PushApp extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        Crash.install(this);
        Push.init(this);
    }
}
