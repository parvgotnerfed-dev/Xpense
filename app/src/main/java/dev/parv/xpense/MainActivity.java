package dev.parv.xpense;

import android.app.*;
import android.content.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.graphics.*;
import androidx.activity.OnBackPressedCallback;
import androidx.biometric.*;
import androidx.core.content.ContextCompat;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import java.time.*;
import java.util.*;
import java.util.function.*;
import static dev.parv.xpense.Book.*;
import static dev.parv.xpense.Rules.*;

public final class MainActivity extends Ui {
    static final String[] NAV={"Insights","Budgets","Add Xpense","Pet","History"};
    final Home home=new Home(this);
    final Reports reports=new Reports(this);
    final Tools tools=new Tools(this);
    final Options options=new Options(this);
    String pageName=NAV[2];
    boolean open,active,busy,authenticating,loadFailed;
    LocalDate rendered;
    Runnable authorized;
    BiometricPrompt biometric;
    final Runnable redraw=()->{if(active && open)render(true);};
    final Runnable calendarTick=new Runnable(){
        public void run(){
            if(!active)return;
            if(open&&!LocalDate.now().equals(rendered)){render(true);Reminders.run(getApplicationContext(),()->{});}
            Ledger.main.postDelayed(this,30000);
        }
    };
    protected void onCreate(Bundle saved){
        super.onCreate(saved);
        open=!db.locked();
        biometric=new BiometricPrompt(this,ContextCompat.getMainExecutor(this),new BiometricPrompt.AuthenticationCallback(){
            public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult result){
                authenticating=false;Runnable r=authorized;authorized=null;
                if(r!=null && active)r.run();
            }
            public void onAuthenticationError(int code,CharSequence message){
                authenticating=false;authorized=null;
                if(active)toast(message.toString());
            }
        });
        getOnBackPressedDispatcher().addCallback(this,new OnBackPressedCallback(true){
            public void handleOnBackPressed(){
                if(open&&!pageName.equals(NAV[2]))go(NAV[2]);else finish();
            }
        });
        destination(getIntent());
        render(false);
        Ledger.io.execute(()->{
            try{db.current();}catch(Exception e){loadFailed=true;}
            Ledger.main.post(()->{if(!isDestroyed()&&!isFinishing())render(false);});
        });
    }
    void destination(Intent intent){
        String action=intent.getAction();
        if("dev.parv.xpense.History".equals(action))pageName="History";
        else if("dev.parv.xpense.Subscriptions".equals(action)&&db.enabled("Subscriptions"))pageName="Subscriptions";
        else pageName=NAV[2];
    }
    protected void onNewIntent(Intent i){
        super.onNewIntent(i);setIntent(i);dismissAll();destination(i);render(false);
    }
    protected void onStart(){
        super.onStart();active=true;db.changed=redraw;
        render(true);Reminders.run(getApplicationContext(),()->{});
        Ledger.main.postDelayed(calendarTick,30000);
    }
    protected void onResume(){
        super.onResume();
        if(open){if(pageName.equals("Permissions"))render(false);options.resumeFile();}
    }
    protected void onStop(){
        active=false;if(db.changed==redraw)db.changed=null;Ledger.main.removeCallbacks(calendarTick);
        if(db.locked()){
            open=false;dismissAll();render(false);
        }
        super.onStop();
    }
    protected void onActivityResult(int code,int status,Intent data){
        super.onActivityResult(code,status,data);
        if(status==RESULT_OK&&data!=null&&data.getData()!=null&&"content".equals(data.getData().getScheme())&&(code==402||code==403)){
            options.uri=data.getData();options.importing=code==403;
            if(active&&open)options.resumeFile();
        }
    }
    public void onRequestPermissionsResult(int request,String[] permissions,int[] results){
        super.onRequestPermissionsResult(request,permissions,results);
        if(request==123){
            if(active && open)render(true);
            Reminders.run(getApplicationContext(),()->{});
        }
    }
    void auth(String title,Runnable success){
        int types=BiometricManager.Authenticators.BIOMETRIC_WEAK|BiometricManager.Authenticators.DEVICE_CREDENTIAL;
        if(authenticating)return;
        if(BiometricManager.from(this).canAuthenticate(types)!=BiometricManager.BIOMETRIC_SUCCESS){
            toast("Set up your device screen lock or biometrics, then try again.");return;
        }
        authorized=success;authenticating=true;
        try{biometric.authenticate(new BiometricPrompt.PromptInfo.Builder().setTitle(title).setAllowedAuthenticators(types).build());}
        catch(RuntimeException ex){authenticating=false;authorized=null;toast("Authentication unavailable. Try again.");}
    }
    void unlock(){
        auth("Unlock Xpense",()->{open=true;render(false);options.resumeFile();});
    }
    void go(String name){pageName=name;render(false);}
    void save(Consumer<Book> change,String message){ save(change,message,()->{}); }
    void save(Consumer<Book> change,String message,Runnable after){
        if(busy){toast("Finishing your previous change…");return;}
        busy=true;
        Ledger.io.execute(()->{
            try{
                db.edit(change);
                Ledger.main.post(()->{
                    busy=false;if(isDestroyed())return;
                    after.run();render(true);
                    if(active&&open)toast(message);
                });
                try{Reminders.reconcile(db.context);}catch(Exception ignored){}
            }catch(Exception ex){
                Ledger.main.post(()->{busy=false;if(active&&open)toast(ex instanceof IllegalArgumentException?
                        ex.getMessage():"Couldn’t save. Your existing entries are safe.");});
            }
        });
    }
    void render(boolean preserve){
        int offset=preserve&&scroller!=null?scroller.getScrollY():0;
        root.removeAllViews();book=db.snapshot;rendered=LocalDate.now();
        if(!open || book==null){
            LinearLayout box=col();box.setGravity(Gravity.CENTER);pad(box,28,16);
            root.addView(box,lp(FILL,FILL));
            box.addView(icon(19,accent,56),lp(dp(56),dp(56)));space(box,20);
            add(box,center("Xpense",32,ink,true));space(box,24);
            if(!open)primary(box,"Unlock Xpense",this::unlock);
            else if(loadFailed)detail(box,"Couldn’t open the ledger. Nothing was reset. Keep the app installed and check your storage.");
            else box.addView(new ProgressBar(this));
            return;
        }
        boolean secondary=!Arrays.asList(NAV).contains(pageName);
        LinearLayout top=row();pad(top,8,2);
        top.addView(action(secondary?15:13,secondary?"Back to Add Xpense":"Menu",()->{
            if(secondary)go(NAV[2]);else menu();
        }),lp(dp(48),dp(48)));
        TextView heading=center(pageName,20,ink,true);flex(top,heading);
        if(pageName.equals(NAV[2])){
            Art.Bean bean=new Art.Bean(this,book.hot(rendered)||book.missed(rendered));
            bean.setOnClickListener(v->go("Pet"));top.addView(bean,lp(dp(46),dp(43)));
        }else gap(top,48);
        add(root,top);
        scroller=new ScrollView(this);scroller.setVerticalScrollBarEnabled(false);
        body=col();pad(body,18,4);scroller.addView(body);
        root.addView(scroller,new LinearLayout.LayoutParams(FILL,0,1));
        switch(pageName){
            case "Add Xpense" -> home.draw();
            case "Categories" -> home.categories();
            case "History" -> reports.history();
            case "Budgets" -> reports.budgets();
            case "Insights" -> reports.insights();
            case "Pet" -> reports.pet();
            case "Travel mode","Split bill","Calculator","Loan log","Subscriptions" -> tools.draw();
            default -> options.draw();
        }
        space(body,6);
        dock();
        if(offset>0) { ScrollView view=scroller;view.post(()->view.scrollTo(0,offset)); }
    }
    void dock(){
        LinearLayout dock=row();dock.setBackground(round(surface,34));dock.setElevation(dp(5));pad(dock,4,6);
        LinearLayout.LayoutParams p=lp(FILL,WRAP);p.setMargins(dp(12),dp(5),dp(12),dp(10));root.addView(dock,p);
        for(int i=0;i<5;i++){
            String name=NAV[i];boolean selected=name.equals(pageName);
            LinearLayout item=col();item.setGravity(Gravity.CENTER);item.setMinimumHeight(dp(54));
            item.setContentDescription(name);item.setSelected(selected);
            tap(item,0,24,()->go(name));
            int color=selected?accent:muted;
            ImageView image=icon(i+8,i==2&&selected?onAccent:color,22);
            if(i==2){
                pad(image,10,10);image.setBackground(round(selected?accent:soft,24));
                if(!selected)image.setImageDrawable(new Art(10,accent));
                item.addView(image,lp(dp(50),dp(50)));
            }else{
                if(selected)image.setBackground(round(soft,14));
                pad(image,10,3);item.addView(image,lp(dp(46),dp(28)));
                if(scale()<=1.45f&&width()>=320){
                    TextView t=center(name,11,color,true);t.setSingleLine(true);
                    t.setAutoSizeTextTypeUniformWithConfiguration(8,12,1,android.util.TypedValue.COMPLEX_UNIT_SP);
                    item.addView(t,lp(FILL,dp(19)));
                }
            }
            flex(dock,item);
        }
    }
    void menu(){
        BottomSheetDialog d=new BottomSheetDialog(this);
        LinearLayout list=col();pad(list,20,20);list.setBackground(round(amoled?Color.BLACK:surface,28));
        label(list,"Xpense");
        int[] icons={23,25,20,22,24,21};
        for(int i=0;i<TOOLS.length;i++){
            String name=TOOLS[i];if(!db.enabled(name))continue;
            LinearLayout line=row();pad(line,10,5);line.setMinimumHeight(dp(56));
            line.addView(icon(icons[i],accent,24),lp(dp(24),dp(24)));gap(line,16);
            flex(line,text(i==4?"Subscriptions and free trials":name,17,ink,true));
            line.addView(icon(18,muted,20),lp(dp(20),dp(20)));
            tap(line,0,16,()->{d.dismiss();go(name);});add(list,line);
        }
        ScrollView s=new ScrollView(this);s.addView(list);d.setContentView(s);show(d);
    }
}
