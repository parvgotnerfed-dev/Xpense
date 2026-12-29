package dev.parv.xpense;
import android.content.*;
public final class Wake extends BroadcastReceiver {
    public void onReceive(Context context, Intent intent) {
        PendingResult result=goAsync();
        Reminders.run(context.getApplicationContext(),result::finish);
    }
}
