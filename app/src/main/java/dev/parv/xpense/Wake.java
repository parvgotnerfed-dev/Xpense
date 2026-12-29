package dev.parv.xpense;
import android.content.*;
public final class Wake extends BroadcastReceiver {
    public void onReceive(Context context, Intent intent) {
        String action=intent.getAction();
        if(!Intent.ACTION_BOOT_COMPLETED.equals(action) && !Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)
                && !Intent.ACTION_TIME_CHANGED.equals(action) && !Intent.ACTION_TIMEZONE_CHANGED.equals(action)
                && !Intent.ACTION_DATE_CHANGED.equals(action) && !"dev.parv.xpense.DAILY".equals(action))return;
        PendingResult result=goAsync();
        Reminders.run(context.getApplicationContext(),result::finish);
    }
}
