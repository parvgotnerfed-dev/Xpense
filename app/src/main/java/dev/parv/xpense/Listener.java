package dev.parv.xpense;

import android.app.Notification;
import android.content.*;
import android.os.Bundle;
import android.provider.Telephony;
import android.service.notification.*;
import java.time.ZoneId;
import java.util.*;
import static dev.parv.xpense.Capture.*;

public final class Listener extends NotificationListenerService {
    static volatile boolean live;
    public void onListenerConnected(){
        live=true;
        Ledger l=Ledger.get(this);
        if(!l.enabled("capture"))return;
        l.settings.edit().putLong("connected",System.currentTimeMillis()).apply();
        try{
            StatusBarNotification[] active=getActiveNotifications();
            if(active!=null)for(StatusBarNotification n:active)onNotificationPosted(n);
        }catch(RuntimeException ignored){}
    }
    public void onListenerDisconnected(){
        live=false;
        if(Ledger.get(this).enabled("capture"))try{requestRebind(new ComponentName(this,Listener.class));}
        catch(RuntimeException ignored){}
    }
    public void onDestroy(){live=false;super.onDestroy();}
    public void onNotificationPosted(StatusBarNotification status){
        Ledger ledger=Ledger.get(this);
        if(status==null||!ledger.enabled("capture")||status.getPostTime()<ledger.settings.getLong("since",Long.MAX_VALUE))return;
        String pkg=status.getPackageName();
        Notification n=status.getNotification();
        if(n==null || n.extras==null || (n.flags&Notification.FLAG_GROUP_SUMMARY)!=0 || pkg.equals(getPackageName()))return;
        boolean approved=ledger.settings.getStringSet("sources",Collections.emptySet()).contains(pkg);
        boolean sms=pkg.equals(Telephony.Sms.getDefaultSmsPackage(this));
        Bundle extras=n.extras;
        CharSequence title=extras.getCharSequence(Notification.EXTRA_TITLE,"");
        CharSequence text=extras.getCharSequence(Notification.EXTRA_BIG_TEXT);
        if(text==null||text.length()==0)text=extras.getCharSequence(Notification.EXTRA_TEXT,"");
        if(text.length()+title.length()>2500)return;
        String sender=title.toString(),content=text.toString();
        long time=status.getPostTime();ZoneId zone=ZoneId.systemDefault();
        Ledger.io.execute(()->{
            if(!ledger.enabled("capture"))return;
            Alert a=parse(pkg,sender,content,time,sms,approved);
            if(a==null)return;
            try {
                Book b=new Book(ledger.current());
                Decision result=ingest(b,a,zone);
                if(result==Decision.IGNORE)return;
                ledger.commit(b,false);
                Reminders.reconcile(ledger.context);
            }catch(Exception e){ledger.settings.edit().putBoolean("captureError",true).apply();}
        });
    }
}
