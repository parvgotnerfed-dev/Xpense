package dev.parv.xpense;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.text.InputType;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import static dev.parv.xpense.Ui.*;
import static dev.parv.xpense.Rules.*;

final class Options {
    final MainActivity a;
    Uri uri;
    boolean importing;
    Options(MainActivity a){this.a=a;}
    void draw(){
        switch(a.pageName){
            case "Permissions" -> permissions();
            case "Data transfer" -> transfer();
            case "Privacy policy","Terms of service" -> document();
            default -> settings();
        }
    }
    void settings(){
        LinearLayout box=a.card(a.body);
        a.label(box,"Features");
        for(int i=0;i<5;i++){
            String key=TOOLS[i];
            a.toggle(box,i==4?"Subscriptions and free trials":key,a.db.enabled(key),value->{
                a.prefs.edit().putBoolean(key,value).apply();
                if(key.equals("Subscriptions"))Reminders.run(a.getApplicationContext(),()->{});
            });
        }
        a.detail(box,"Turning a tool off hides it and pauses its reminders. Its data stays here.");
        LinearLayout style=a.card(a.body);a.label(style,"Appearance");
        choice(style,"Theme","theme",new String[]{"Follow system","Light","Dark","AMOLED"});
        choice(style,"Accent","accent",new String[]{"Material You","Iris","Lagoon","Rose","Cobalt"});
        a.btn(style,"Change app icon",this::icon);
        LinearLayout privacy=a.card(a.body);a.label(privacy,"Privacy and data");
        a.btn(privacy,a.db.locked()?"Turn off app lock":"Enable app lock",()->{
            boolean enable=!a.db.locked();
            a.auth(enable?"Enable Xpense lock":"Disable Xpense lock",()->{
                a.prefs.edit().putBoolean("lock",enable).apply();a.secure();
                a.getSystemService(NotificationManager.class).cancelAll();
                a.render(true);
                Reminders.run(a.getApplicationContext(),()->{});
            });
        });
        a.detail(privacy,"Use a biometric or your device credential each time you return. Hide the recent-app preview and reminder contents.");
        a.btn(privacy,"Permissions and auto-capture",()->a.go("Permissions"));
        a.btn(privacy,"Data transfer",()->a.go("Data transfer"));
        LinearLayout other=a.card(a.body);
        for(String dest:new String[]{"Budgets","Categories","Privacy policy","Terms of service"})a.btn(other,dest,()->a.go(dest));
        a.detail(other,"Xpense 1.0.0  ·  GPL-3.0-or-later");
    }
    void choice(LinearLayout box,String label,String key,String[] items){
        Map<String,String> map=new LinkedHashMap<>();
        for(int i=0;i<items.length;i++)map.put(""+i,items[i]);
        Ui.Choice c=a.new Choice(box,label,map,""+a.prefs.getInt(key,0));
        c.after=s->{a.prefs.edit().putInt(key,Integer.parseInt(s)).apply();a.recreate();};
    }
    void icon(){
        Ui.Form f=a.new Form("Launcher icon");
        a.detail(f.box,"Disguised icons change the launcher label only. Android Settings still identifies Xpense. Some launchers need a restart.");
        String[] names={"Xpense · Bloom","Xpense · Midnight","Xpense · Bean","Notes","Weather","Tools"};
        int[] icons={R.drawable.bloom,R.drawable.luna,R.drawable.bean,R.drawable.notes,R.drawable.weather,R.drawable.tools};
        for(int i=0;i<6;i++){
            if(i==3)a.label(f.box,"Disguised");
            int index=i;
            LinearLayout row=a.row();ImageView img=new ImageView(a);img.setImageResource(icons[i]);
            row.addView(img,a.lp(a.dp(44),a.dp(44)));a.gap(row,12);a.flex(row,a.text(names[i],16,a.ink,true));
            if(a.prefs.getInt("icon",0)==i)row.addView(a.icon(16,a.accent,24),a.lp(a.dp(24),a.dp(24)));
            a.pad(row,6,8);a.tap(row,0,16,()->{
                PackageManager pm=a.getPackageManager();
                try{
                    pm.setComponentEnabledSetting(new ComponentName(a,a.getPackageName()+".Icon"+index),
                        PackageManager.COMPONENT_ENABLED_STATE_ENABLED,PackageManager.DONT_KILL_APP);
                    for(int j=0;j<6;j++)if(j!=index)pm.setComponentEnabledSetting(new ComponentName(a,a.getPackageName()+".Icon"+j),
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED,PackageManager.DONT_KILL_APP);
                    a.prefs.edit().putInt("icon",index).apply();a.toast("Launcher updated");f.dialog.dismiss();
                }catch(RuntimeException ex){a.toast("Launcher could not apply this icon.");}
            });a.add(f.box,row);
        }
        f.open();
    }
    void system(Intent i){
        try{a.startActivity(i);}catch(RuntimeException ex){a.toast("Open this option manually in Android Settings.");}
    }
    void notifyPermission(){
        if(Build.VERSION.SDK_INT>=33&&a.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)
            a.requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},123);
        else notificationSettings();
    }
    void notificationSettings(){
        system(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,a.getPackageName()));
    }
    void permissions(){
        LinearLayout n=a.card(a.body);
        a.label(n,"Reminders   ·   "+(Reminders.allowed(a)?"Allowed":"Off"));
        a.detail(n,"Bills, payment reviews and a one-week check-in for non-essential purchases. Daily checks aim for 9 am local time.");
        if(!Reminders.allowed(a))a.btn(n,"Request notifications",this::notifyPermission);
        a.btn(n,"Notification settings",this::notificationSettings);
        boolean enabled=a.db.enabled("capture"),access=Reminders.access(a);
        LinearLayout capture=a.card(a.body);
        a.label(capture,"Payment auto-capture");
        a.detail(capture,"Android grants broad notification access. Xpense filters supported UPI apps, your default SMS app and the bank apps you choose. Parsing happens here. It never reads your SMS inbox or saves full notification text.");
        a.detail(capture,"Clear debits go to History. Uncertain amounts and possible duplicates wait there for your decision. Always check entries against your statement.");
        a.btn(capture,enabled?"Turn off auto-capture":"Enable auto-capture",()->{
            a.prefs.edit().putBoolean("capture",!enabled).putLong("since",System.currentTimeMillis()).apply();
            a.render(true);
            if(!enabled&&!access)system(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
            else if(!enabled)Reminders.run(a.getApplicationContext(),()->{});
            else a.toast("Parsing off. You can also revoke Android access.");
        });
        a.detail(capture,"Android access   ·   "+(access?"Granted":"Not granted")+
                "\nListener   ·   "+(!enabled?"Off":Listener.live?"Connected":"Waiting for Android"));
        a.btn(capture,"Notification access",()->system(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        if(enabled)a.btn(capture,"Choose additional bank apps",this::sources);
        LinearLayout health=a.card(a.body);a.label(health,"Background health");
        long last=a.prefs.getLong("health",0);
        boolean restricted=a.getSystemService(ActivityManager.class).isBackgroundRestricted();
        a.detail(health,"Last check   ·   "+(last==0?"Waiting":Instant.ofEpochMilli(last).atZone(ZoneId.systemDefault()).toLocalDateTime().withNano(0).toString().replace('T',' '))+
            "\nBattery restrictions   ·   "+(restricted?"Restricted":"No system restriction reported"));
        if(a.prefs.getBoolean("alarmError",false)||a.prefs.getBoolean("jobError",false))a.detail(health,"Android declined a background check. Review app battery settings.");
        if(a.prefs.getBoolean("captureError",false))a.detail(health,"An alert could not be saved. Reconcile History with your statements.");
        a.detail(health,"Android may delay reminders or hide alert text. Force-stop, deep sleep and manufacturer battery controls can block capture. Reopen Xpense after a force-stop. Allow background activity and auto-start if your phone offers them. Dismissed alerts may be unrecoverable.");
        a.btn(health,"Open app and battery settings",()->system(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+a.getPackageName()))));
        a.btn(health,"Run checks now",()->{
            a.prefs.edit().remove("alarmError").remove("jobError").apply();
            Reminders.run(a.getApplicationContext(),()->a.runOnUiThread(()->{if(a.active&&a.open)a.render(true);}));
        });
    }
    void sources(){
        Set<String> selected=new HashSet<>(a.prefs.getStringSet("sources",Collections.emptySet()));
        Map<String,String> available=new TreeMap<>();
        PackageManager pm=a.getPackageManager();
        for(ResolveInfo r:pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0)){
            String pkg=r.activityInfo.packageName;
            if(!pkg.equals(a.getPackageName()))available.put(r.loadLabel(pm)+"\n"+pkg,pkg);
        }
        String[] values=available.values().toArray(new String[0]);boolean[] checked=new boolean[values.length];
        for(int i=0;i<values.length;i++)checked[i]=selected.contains(values[i]);
        a.show(new com.google.android.material.dialog.MaterialAlertDialogBuilder(a)
            .setTitle("Trust only payment and bank apps")
            .setMultiChoiceItems(available.keySet().toArray(new String[0]),checked,(d,i,on)->{
                if(on)selected.add(values[i]);else selected.remove(values[i]);})
            .setNegativeButton("Cancel",null).setPositiveButton("Save",(d,i)->a.prefs.edit().putStringSet("sources",selected).apply()).create());
    }
    void transfer(){
        LinearLayout box=a.card(a.body);a.label(box,"Encrypted backup");
        a.detail(box,"Transfer your ledger, categories, saved rates, check-ins, pending alerts, bills and loans. Device settings and permissions stay on this phone. Only someone with your passphrase can restore a backup.");
        a.primary(box,"Export encrypted copy",()->pick(false));a.btn(box,"Import backup",()->pick(true));
        a.detail(box,"A verified import replaces the ledger. The previous ledger stays on this device until the next import or until you clear it.");
        a.btn(box,"Undo last import",()->a.confirm("Swap with the previous ledger?","This swaps your current data with the copy saved before import.","Swap",()->{
            Ledger.io.execute(()->{
                try{a.db.restorePrevious();finished("Previous ledger restored");}
                catch(Exception e){finished("No readable previous ledger. Nothing changed.");}
            });
        }));
        a.btn(box,"Clear previous copy",()->a.confirm("Remove the rollback copy?","This leaves your active data unchanged.","Remove",()->
            Ledger.io.execute(()->{
                try{a.db.getWritableDatabase().delete("previous",null,null);finished("Previous copy removed");}
                catch(Exception e){finished("Could not remove the previous copy.");}
            })));
    }
    void pick(boolean restore){
        Intent i=new Intent(restore?Intent.ACTION_OPEN_DOCUMENT:Intent.ACTION_CREATE_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE).setType(restore?"*/*":"application/octet-stream");
        if(!restore)i.putExtra(Intent.EXTRA_TITLE,"Xpense-"+LocalDate.now()+".xpn");
        try{a.startActivityForResult(i,restore?403:402);}
        catch(ActivityNotFoundException ex){a.toast("No file picker available.");}
    }
    void resumeFile(){
        if(uri==null||!a.open||!a.active)return;
        Uri file=uri;uri=null;boolean restore=importing;
        Ui.Form f=a.new Form(restore?"Import and replace ledger":"Encrypt backup");
        a.detail(f.box,restore?"Your current ledger will be kept as a rollback copy. A wrong password or invalid backup changes nothing.":
                "Use at least 10 characters. There is no password recovery. Keep a second copy in a safe place.");
        EditText first=secret(f.box,"Passphrase"),second=restore?null:secret(f.box,"Repeat passphrase");
        f.open(restore?"Import":"Encrypt",()->{
            char[] password=chars(first);
            require(restore||password.length>=10,"Use at least 10 characters.");
            if(!restore){char[] other=chars(second);boolean equal=Arrays.equals(password,other);Arrays.fill(other,'\0');require(equal,"Passphrases do not match.");}
            first.setText("");if(second!=null)second.setText("");
            a.toast(restore?"Verifying backup…":"Encrypting copy…");
            Ledger.io.execute(()->{
                try{
                    ContentResolver resolver=a.getContentResolver();
                    if(restore){
                        byte[] fileBytes=Vault.read(resolver.openInputStream(file),Vault.MAX);
                        Book staged=Vault.open(fileBytes,password);
                        a.db.commit(staged,true);finished("Backup restored");
                    }else{
                        byte[] encrypted=Vault.seal(a.db.current(),password);
                        try(OutputStream out=resolver.openOutputStream(file,"wt")){out.write(encrypted);out.flush();}
                        finished("Encrypted backup written");
                    }
                }catch(Exception e){finished(restore?"Wrong passphrase, unreadable file or invalid backup. Nothing changed.":"Export failed. Check storage and try again.");}
                finally{Arrays.fill(password,'\0');}
            });
        });
    }
    EditText secret(LinearLayout box,String hint){
        EditText v=a.field(box,hint,"",false);
        v.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);return v;
    }
    char[] chars(EditText e){char[] p=new char[e.length()];e.getText().getChars(0,p.length,p,0);return p;}
    void finished(String msg){
        a.runOnUiThread(()->{if(a.active&&a.open)a.toast(msg);});
        Reminders.run(a.getApplicationContext(),()->{});
    }
    void document(){
        try{
            String doc=a.pageName.startsWith("Privacy")?"PRIVACY.md":"TERMS.md";
            String text=new String(Vault.read(a.getAssets().open(doc),65536),StandardCharsets.UTF_8);
            for(String part:text.split("\n\n")){
                if(part.startsWith("# "))continue;
                if(part.startsWith("## "))a.label(a.body,part.substring(3).trim());
                else a.detail(a.body,part.trim());
            }
        }catch(IOException ex){a.detail(a.body,"Document could not be opened.");}
    }
}
