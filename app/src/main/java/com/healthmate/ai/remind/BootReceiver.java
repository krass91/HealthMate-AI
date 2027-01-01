package com.healthmate.ai.remind;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** След рестарт/обновяване/смяна на часа препланира всички напомняния. */
public class BootReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || intent.getAction() == null) return;
        String a = intent.getAction();
        if (Intent.ACTION_BOOT_COMPLETED.equals(a)
                || Intent.ACTION_MY_PACKAGE_REPLACED.equals(a)
                || Intent.ACTION_TIME_CHANGED.equals(a)
                || Intent.ACTION_TIMEZONE_CHANGED.equals(a)
                || "android.intent.action.QUICKBOOT_POWERON".equals(a)) {
            ReminderScheduler.rescheduleAll(context);
        }
    }
}
