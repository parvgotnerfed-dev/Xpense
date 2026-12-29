package dev.parv.xpense;
import android.appwidget.*;
import android.content.Context;
import android.widget.RemoteViews;
public final class QuickWidget extends AppWidgetProvider {
    public void onUpdate(Context c,AppWidgetManager manager,int[] ids){
        RemoteViews view=new RemoteViews(c.getPackageName(),R.layout.widget);
        view.setOnClickPendingIntent(R.id.plus,Reminders.open(c,100,"Add"));
        for(int id:ids)manager.updateAppWidget(id,view);
    }
}
