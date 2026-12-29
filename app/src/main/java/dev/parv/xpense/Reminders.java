package dev.parv.xpense;

import android.app.*;
import android.app.job.*;
import android.content.*;
import android.os.Build;
import android.service.notification.NotificationListenerService;
import java.time.*;
import java.util.*;
import static dev.parv.xpense.Book.*;

final class Reminders {
    static final String CHANNEL="checkins";
    static final int BILLS=41,REVIEW=42,CAPTURE=43;
    static PendingIntent open(Context c,int id,String screen){
        return PendingIntent.getActivity(c,id,new Intent(c,MainActivity.class)
            .setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .setAction("dev.parv.xpense."+screen),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
    }
    static boolean access(Context c){
        return c.getSystemService(NotificationManager.class).isNotificationListenerAccessGranted(new ComponentName(c,Listener.class));
    }
    static boolean allowed(Context c){
        NotificationManager n=c.getSystemService(NotificationManager.class);
        NotificationChannel ch=n.getNotificationChannel(CHANNEL);
        return n.areNotificationsEnabled() && (ch==null||ch.getImportance()!=NotificationManager.IMPORTANCE_NONE);
    }
    static void schedule(Context c){
        Ledger ledger=Ledger.get(c);
        AlarmManager alarm=c.getSystemService(AlarmManager.class);
        PendingIntent pi=PendingIntent.getBroadcast(c,1,new Intent(c,Wake.class).setAction("dev.parv.xpense.DAILY"),PendingIntent.FLAG_IMMUTABLE);
        ZonedDateTime now=ZonedDateTime.now();
        ZonedDateTime next=now.toLocalDate().atTime(9,0).atZone(now.getZone());
        if(!now.isBefore(next))next=next.plusDays(1);
        try{alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next.toInstant().toEpochMilli(),pi);}
        catch(RuntimeException ignored){ledger.settings.edit().putBoolean("alarmError",true).apply();}
        JobScheduler jobs=c.getSystemService(JobScheduler.class);
        try{
            if(jobs.getPendingJob(741)==null)jobs.schedule(new JobInfo.Builder(741,new ComponentName(c,HealthJob.class))
                    .setPersisted(true).setPeriodic(3*60*60*1000L,60*60*1000L).build());
        }catch(RuntimeException ignored){ledger.settings.edit().putBoolean("jobError",true).apply();}
        if(ledger.enabled("capture")&&!Listener.live&&access(c)){
            try{NotificationListenerService.requestRebind(new ComponentName(c,Listener.class));}
            catch(RuntimeException ignored){}
        }
    }
    static void run(Context c,Runnable done){
        Ledger.io.execute(()->{
            try{
                schedule(c);reconcile(c);
                Ledger.get(c).settings.edit().putLong("health",System.currentTimeMillis()).apply();
            }catch(Exception ignored){}finally{done.run();}
        });
    }
    static void reconcile(Context c)throws Exception{
        Ledger ledger=Ledger.get(c);
        Book b=ledger.current();
        LocalDate today=LocalDate.now();
        boolean send=LocalTime.now().getHour()>=9;
        List<String> bills=new ArrayList<>(),reviews=new ArrayList<>(),captures=new ArrayList<>();
        if(ledger.enabled("Subscriptions"))for(Bill bill:b.all(Bill.class))if(bill.dueBy(today))bills.add(bill.id()+bill.due());
        for(Expense e:b.all(Expense.class))if(e.review(today))reviews.add(e.id()+e.date());
        for(Pending p:b.all(Pending.class))captures.add(p.id());
        post(c,BILLS,bills,"Subscriptions",bills.size()+" to check off","Open your upcoming bills and trials.",send,true);
        post(c,REVIEW,reviews,"History","Was that worth it?",reviews.size()+" purchases ready for reflection.",send,false);
        post(c,CAPTURE,captures,"History","Confirm a payment",captures.size()+" awaiting review.",true,false);
    }
    static void post(Context c,int id,List<String> keys,String tab,String title,String body,boolean send,boolean daily){
        Ledger ledger=Ledger.get(c);
        NotificationManager n=c.getSystemService(NotificationManager.class);
        String key="posted"+id;
        if(keys.isEmpty()){ n.cancel(id);ledger.settings.edit().remove(key).apply();return; }
        Collections.sort(keys);
        String token=Capture.digest((daily?LocalDate.now().toString():"")+keys);
        // Updating a batch after each answer must not alert the user again.
        boolean silent=id==REVIEW && LocalDate.now().toString().equals(ledger.settings.getString("reviewDay",""));
        if(silent){if(!token.equals(ledger.settings.getString(key,"")))n.cancel(id);return;}
        if(!send||!allowed(c)||token.equals(ledger.settings.getString(key,"")))return;
        n.createNotificationChannel(new NotificationChannel(CHANNEL,"Reminders and reviews",NotificationManager.IMPORTANCE_DEFAULT));
        boolean protect=ledger.locked();
        Notification note=new Notification.Builder(c,CHANNEL)
            .setSmallIcon(R.drawable.notice).setContentTitle(protect?"Xpense":title)
            .setContentText(protect?"Unlock Xpense to check in.":body)
            .setVisibility(Notification.VISIBILITY_SECRET).setContentIntent(open(c,id,tab))
            .setAutoCancel(true).setOnlyAlertOnce(!daily).build();
        try{n.notify(id,note);
            SharedPreferences.Editor update=ledger.settings.edit().putString(key,token);
            if(id==REVIEW)update.putString("reviewDay",LocalDate.now().toString());
            update.apply();}
        catch(SecurityException ignored){}
    }
}
