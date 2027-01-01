package com.healthmate.ai;

import android.app.Activity;
import android.app.Application;
import android.os.Bundle;

import com.healthmate.ai.remind.NotificationHelper;

/** Стартира каналите за известия и заключва приложението при излизане на заден план. */
public class App extends Application {

    private int started = 0;

    @Override
    public void onCreate() {
        super.onCreate();
        NotificationHelper.createChannels(this);

        registerActivityLifecycleCallbacks(new ActivityLifecycleCallbacks() {
            @Override
            public void onActivityCreated(Activity activity, Bundle savedInstanceState) {
            }

            @Override
            public void onActivityStarted(Activity activity) {
                started++;
            }

            @Override
            public void onActivityResumed(Activity activity) {
            }

            @Override
            public void onActivityPaused(Activity activity) {
            }

            @Override
            public void onActivityStopped(Activity activity) {
                started--;
                if (started <= 0 && Prefs.hasPin(activity)) {
                    Prefs.setLocked(activity, true);
                }
            }

            @Override
            public void onActivitySaveInstanceState(Activity activity, Bundle outState) {
            }

            @Override
            public void onActivityDestroyed(Activity activity) {
            }
        });
    }
}
