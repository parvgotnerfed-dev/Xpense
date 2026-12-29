package dev.parv.xpense;

import android.app.*;
import android.content.*;
import android.content.res.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.text.*;
import android.view.*;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.view.*;
import androidx.core.graphics.Insets;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.android.material.color.*;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.textfield.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.*;

abstract class Ui extends AppCompatActivity {
    static final int FILL=-1,WRAP=-2,RED=0xffff334b;
    static final String[] TOOLS={"Travel mode","Split bill","Calculator","Loan log","Subscriptions","Settings"};
    static final int[] ACCENT={0xff6845c6,0xff087a75,0xffa2386c,0xff285db7};
    static final int[] LIGHT={0xffcdb6ff,0xff77d8ce,0xffffafd3,0xffa5c9ff};
    static final int[] TINT={0xffb55228,0xff2164a5,0xffa34073,0xff6b50b2,0xffb33f54,0xff996616,0xff15756c,0xff62647a};
    int page,surface,ink,muted,accent,onAccent,soft,outline;
    boolean night,amoled;
    Ledger db;
    Book book;
    SharedPreferences prefs;
    LinearLayout root,body;
    ScrollView scroller;
    final List<Dialog> dialogs=new ArrayList<>();
    final DateTimeFormatter dateFmt=DateTimeFormatter.ofPattern("d MMM uuuu",Locale.ENGLISH);
    @Override protected void onCreate(Bundle state){
        db=Ledger.get(this);prefs=db.settings;
        int theme=prefs.getInt("theme",0);
        amoled=theme==3;
        getDelegate().setLocalNightMode(theme==0?AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM:
                theme==1?AppCompatDelegate.MODE_NIGHT_NO:AppCompatDelegate.MODE_NIGHT_YES);
        DynamicColors.applyToActivityIfAvailable(this);
        super.onCreate(null);
        night=(getResources().getConfiguration().uiMode&Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES;
        int choice=prefs.getInt("accent",0);
        accent=choice==0?MaterialColors.getColor(this,com.google.android.material.R.attr.colorPrimary,night?LIGHT[0]:ACCENT[0]):
                (night?LIGHT:ACCENT)[choice-1];
        onAccent=choice==0?MaterialColors.getColor(this,com.google.android.material.R.attr.colorOnPrimary,night?0xff30165e:Color.WHITE):
                night?0xff16131d:Color.WHITE;
        int base=MaterialColors.getColor(this,com.google.android.material.R.attr.colorSurface,night?0xff141219:0xffffffff);
        page=amoled?Color.BLACK:mix(base,accent,night?.016f:.045f);
        surface=amoled?0xff101010:night?mix(base,Color.WHITE,.055f):0xffffffff;
        ink=MaterialColors.getColor(this,com.google.android.material.R.attr.colorOnSurface,night?0xfff6f3ff:0xff211f2b);
        muted=mix(ink,page,0.31f);soft=mix(surface,accent,night?.18f:.12f);outline=mix(surface,ink,.15f);
        Window w=getWindow();
        secure();
        WindowCompat.setDecorFitsSystemWindows(w,false);
        WindowInsetsControllerCompat ctrl=WindowCompat.getInsetsController(w,w.getDecorView());
        ctrl.setAppearanceLightStatusBars(!night);ctrl.setAppearanceLightNavigationBars(!night);
        w.setStatusBarColor(Color.TRANSPARENT);w.setNavigationBarColor(Color.TRANSPARENT);
        root=col();root.setBackgroundColor(page);
        ViewCompat.setOnApplyWindowInsetsListener(root,(v,i)->{
            Insets edge=i.getInsets(WindowInsetsCompat.Type.systemBars()|WindowInsetsCompat.Type.displayCutout()|WindowInsetsCompat.Type.ime());
            int side=Math.max(0,(v.getWidth()-dp(580))/2);
            v.setPadding(Math.max(side,edge.left),edge.top,Math.max(side,edge.right),edge.bottom);
            return i;
        });
        setContentView(root);
    }
    void secure(){
        if(db.locked())getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
        if(Build.VERSION.SDK_INT>=33)setRecentsScreenshotEnabled(!db.locked());
    }
    int mix(int a,int b,float ratio){return androidx.core.graphics.ColorUtils.blendARGB(a,b,ratio);}
    int dp(float v){return Math.round(v*getResources().getDisplayMetrics().density);}
    float scale(){return getResources().getConfiguration().fontScale;}
    int width(){return getResources().getConfiguration().screenWidthDp;}
    boolean compact(){return getResources().getConfiguration().screenHeightDp<750;}
    LinearLayout col(){LinearLayout c=new LinearLayout(this);c.setOrientation(LinearLayout.VERTICAL);return c;}
    LinearLayout row(){LinearLayout c=new LinearLayout(this);c.setGravity(Gravity.CENTER_VERTICAL);return c;}
    LinearLayout.LayoutParams lp(int w,int h){return new LinearLayout.LayoutParams(w,h);}
    void pad(View v,int x,int y){v.setPadding(dp(x),dp(y),dp(x),dp(y));}
    void add(LinearLayout l,View child){l.addView(child,lp(FILL,WRAP));}
    void flex(LinearLayout row,View child){row.addView(child,new LinearLayout.LayoutParams(0,WRAP,1));}
    void space(LinearLayout l,int h){l.addView(new Space(this),lp(FILL,dp(h)));}
    void gap(LinearLayout l,int w){l.addView(new Space(this),lp(dp(w),1));}
    GradientDrawable round(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
    void tap(View v,int color,int radius,Runnable r){
        v.setBackground(new RippleDrawable(ColorStateList.valueOf((accent&0xffffff)|0x30000000),round(color,radius),round(Color.WHITE,radius)));
        v.setOnClickListener(x->r.run());v.setFocusable(true);
    }
    TextView text(String s,int size,int color,boolean bold){
        TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);
        t.setTypeface(Typeface.create("sans-serif"+(bold?"-medium":""),Typeface.NORMAL));
        t.setIncludeFontPadding(false);t.setLineSpacing(dp(2),1f);t.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        return t;
    }
    TextView center(String s,int size,int color,boolean bold){
        TextView t=text(s,size,color,bold);t.setGravity(Gravity.CENTER);return t;
    }
    TextView label(LinearLayout box,String s){TextView t=text(s,15,ink,true);pad(t,0,8);add(box,t);return t;}
    TextView detail(LinearLayout box,String s){TextView t=text(s,14,muted,false);pad(t,0,5);add(box,t);return t;}
    LinearLayout card(LinearLayout parent){
        LinearLayout panel=col();pad(panel,16,12);panel.setBackground(round(surface,24));add(parent,panel);space(parent,12);return panel;
    }
    ImageView icon(int id,int color,int size){
        ImageView v=new ImageView(this);v.setImageDrawable(new Art(id,color));v.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int edge=dp(size);v.setMinimumHeight(edge);v.setMinimumWidth(edge);return v;
    }
    ImageView action(int id,String desc,Runnable run){
        ImageView image=icon(id,accent,48);pad(image,12,12);image.setContentDescription(desc);
        tap(image,0,24,run);return image;
    }
    MaterialButton button(String s,boolean primary,Runnable r){
        MaterialButton b=new MaterialButton(this);b.setAllCaps(false);b.setText(s);b.setTextSize(primary?17:14);
        b.setLetterSpacing(0);b.setCornerRadius(dp(22));b.setMinWidth(0);b.setMinimumWidth(0);
        b.setInsetTop(dp(3));b.setInsetBottom(dp(3));pad(b,12,10);b.setMinimumHeight(dp(primary?60:52));
        b.setBackgroundTintList(ColorStateList.valueOf(primary?accent:soft));b.setTextColor(primary?onAccent:accent);
        b.setOnClickListener(v->r.run());return b;
    }
    void btn(LinearLayout l,String s,Runnable r){add(l,button(s,false,r));}
    void primary(LinearLayout l,String s,Runnable r){add(l,button(s,true,r));}
    void pair(LinearLayout l,String x,Runnable a,String y,Runnable b){
        LinearLayout h=row();flex(h,button(x,false,a));gap(h,8);flex(h,button(y,false,b));add(l,h);
    }
    EditText field(LinearLayout l,String hint,String s,boolean number){
        TextInputLayout box=new TextInputLayout(this,null,com.google.android.material.R.attr.textInputOutlinedStyle);
        box.setHint(hint);box.setBoxCornerRadii(dp(16),dp(16),dp(16),dp(16));box.setBoxStrokeColor(accent);
        TextInputEditText input=new TextInputEditText(box.getContext());
        input.setInputType(number?InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL:
                InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setSingleLine(true);input.setText(s);input.setTextColor(ink);input.setTextSize(16);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(number?32:160)});
        input.setSaveEnabled(false);input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        box.addView(input,lp(FILL,WRAP));space(l,8);add(l,box);space(l,6);return input;
    }
    String value(EditText v){return v.getText().toString().trim();}
    MaterialCheckBox check(LinearLayout l,String title,boolean value){
        MaterialCheckBox c=new MaterialCheckBox(this);c.setChecked(value);c.setText(title);c.setTextColor(ink);
        c.setMinimumHeight(dp(48));c.setButtonTintList(tint());add(l,c);return c;
    }
    ColorStateList tint(){return new ColorStateList(new int[][]{{android.R.attr.state_checked},{}},new int[]{accent,muted});}
    MaterialSwitch toggle(LinearLayout l,String title,boolean value,Consumer<Boolean> consumer){
        MaterialSwitch s=new MaterialSwitch(this);s.setText(title);s.setTextColor(ink);s.setTextSize(16);
        s.setSwitchPadding(dp(10));s.setMinimumHeight(dp(56));s.setChecked(value);
        s.setOnCheckedChangeListener((v,b)->consumer.accept(b));add(l,s);return s;
    }
    void toast(String msg){Toast.makeText(this,msg,Toast.LENGTH_SHORT).show();}
    void guard(Runnable act){
        try{act.run();}catch(IllegalArgumentException|ArithmeticException e){toast(e.getMessage()==null?"Check the values.":e.getMessage());}
    }
    <T extends Dialog>T show(T d){
        if(db.locked()&&d.getWindow()!=null)d.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        dialogs.add(d);d.setOnDismissListener(v->dialogs.remove(d));d.show();
        if(amoled&&d.getWindow()!=null)d.getWindow().setBackgroundDrawable(round(0xff0d0d0d,28));
        return d;
    }
    void dismissAll(){for(Dialog d:new ArrayList<>(dialogs))d.dismiss();}
    void confirm(String title,String message,String yes,Runnable ok){
        show(new MaterialAlertDialogBuilder(this).setTitle(title).setMessage(message)
          .setNegativeButton("Cancel",null).setPositiveButton(yes,(d,i)->ok.run()).create());
    }
    class Form {
        final LinearLayout box=col();
        final androidx.appcompat.app.AlertDialog dialog;
        Form(String title){
            ScrollView scroll=new ScrollView(Ui.this);pad(box,22,12);scroll.addView(box);
            dialog=new MaterialAlertDialogBuilder(Ui.this).setTitle(title).setView(scroll)
                    .setNegativeButton("Cancel",null).create();
        }
        void open(String yes,Runnable save){
            dialog.setButton(DialogInterface.BUTTON_POSITIVE,yes,(DialogInterface.OnClickListener)null);
            show(dialog);
            dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(v->guard(()->{save.run();dialog.dismiss();}));
        }
        void open(){show(dialog);}
    }
    class Day {
        LocalDate value;
        Day(LinearLayout l,String hint,LocalDate start,boolean future){
            value=start;MaterialButton b=button(hint+"  ·  "+dateFmt.format(start),false,()->{});
            b.setOnClickListener(v->{
                DatePickerDialog d=new DatePickerDialog(Ui.this,(p,y,m,day)->{
                    value=LocalDate.of(y,m+1,day);b.setText(getString(R.string.dated_value,hint,dateFmt.format(value)));
                },value.getYear(),value.getMonthValue()-1,value.getDayOfMonth());
                d.getDatePicker().setMinDate(LocalDate.of(1900,1,1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli());
                if(!future)d.getDatePicker().setMaxDate(System.currentTimeMillis());
                show(d);
            });add(l,b);
        }
    }
    class Choice {
        String key;
        MaterialButton b;
        Consumer<String> after=k->{};
        Choice(LinearLayout box,String title,Map<String,String> choices,String initial){
            key=initial;
            List<String> keys=new ArrayList<>(choices.keySet());
            String[] names=choices.values().toArray(new String[0]);
            b=button(title+"   ·   "+choices.get(initial)+"   ▾",false,()->{
                show(new MaterialAlertDialogBuilder(Ui.this).setTitle(title)
                    .setSingleChoiceItems(names,keys.indexOf(key),(d,i)->{
                        key=keys.get(i);b.setText(getString(R.string.choice_value,title,names[i]));d.dismiss();after.accept(key);
                    }).setNegativeButton("Cancel",null).create());
            });add(box,b);
        }
    }
    LinkedHashMap<String,String> cats(boolean overall){
        LinkedHashMap<String,String> map=new LinkedHashMap<>();
        if(overall)map.put("","Overall");
        for(Book.Category c:book.categories())map.put(c.id(),c.name());
        return map;
    }
    String categoryName(String id){return id.isEmpty()?"Overall":book.category(id).name();}
}
