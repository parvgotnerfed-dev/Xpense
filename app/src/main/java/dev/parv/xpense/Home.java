package dev.parv.xpense;

import android.graphics.*;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.time.*;
import java.util.*;
import static dev.parv.xpense.Book.*;
import static dev.parv.xpense.Rules.*;
import static dev.parv.xpense.Ui.*;

final class Home {
    final MainActivity a;
    String amount="",selected="";
    TextView display;
    LinearLayout grid;
    Home(MainActivity a){this.a=a;}
    void draw(){
        if(a.book.category(selected)==null||a.book.category(selected).hidden())selected="";
        LinearLayout body=a.body;
        display=a.center("",48,a.ink,true);
        display.setSingleLine();display.setAutoSizeTextTypeUniformWithConfiguration(17,54,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        display.setLetterSpacing(-0.035f);
        body.addView(display,a.lp(FILL,a.dp(a.compact()?63:87)));update();
        LinearLayout head=a.row();a.flex(head,a.text("Category",16,a.ink,true));
        head.addView(a.action(14,"Edit categories",()->a.go("Categories")),a.lp(a.dp(48),a.dp(48)));
        a.add(body,head);
        HorizontalScrollView strip=new HorizontalScrollView(a);strip.setHorizontalScrollBarEnabled(false);
        strip.setFillViewport(true);
        grid=a.row();strip.addView(grid);
        a.add(body,strip);categoriesGrid();
        if(a.book.categories().size()>(a.scale()>1.45?4:a.width()<350||a.scale()>1.15?6:8))
            strip.setHorizontalScrollBarEnabled(true);
        a.space(body,a.compact()?10:18);
        LinearLayout pad=a.col();pad.setBackground(a.round(a.surface,28));a.pad(pad,6,4);
        for(int i=0;i<4;i++){
            LinearLayout line=a.row();
            for(int j=0;j<3;j++){
                String key="123456789.0⌫".substring(3*i+j,3*i+j+1);
                View v;
                if(key.equals("⌫")){
                    ImageView delete=a.icon(17,a.accent,24);a.pad(delete,0,12);
                    delete.setContentDescription("Backspace");v=delete;
                    v.setOnLongClickListener(x->{amount="";update();return true;});
                }else v=a.center(key,24,a.ink,true);
                a.tap(v,0,22,()->{
                    if(key.equals("⌫")) {if(!amount.isEmpty())amount=amount.substring(0,amount.length()-1);}
                    else if(key.equals(".")){if(!amount.contains("."))amount=(amount.isEmpty()?"0":amount)+".";}
                    else if(amount.contains(".")?amount.length()-amount.indexOf('.')<3:amount.length()<17){
                        if(amount.equals("0"))amount="";amount+=key;
                    }else {a.toast("Limit reached for this amount.");return;}
                    update();
                });
                int h=a.compact()?48:55;
                line.addView(v,new LinearLayout.LayoutParams(0,a.dp((int)Math.max(h,33*a.scale())),1));
            }
            a.add(pad,line);
        }
        a.add(body,pad);a.space(body,10);
        var add=a.button("Add",true,()->a.guard(()->{
            long value=money(amount);Category cat=a.book.category(selected);
            require(cat!=null&&!cat.hidden(),"Choose a category.");
            long time=System.currentTimeMillis();
            Expense expense=new Expense(uid(),LocalDate.now(),value,cat.id(),"",false,cat.treat(),"",time,"","","",0,"","");
            a.save(b->b.log(expense),"Added to "+cat.name(),()->{amount="";selected="";});
        }));
        add.setCornerRadius(a.dp(28));        a.add(body,add);
        // Distribute extra height on tall screens while retaining scroll on compact devices.
        a.scroller.setFillViewport(true);
        a.body.addView(new Space(a),0,new LinearLayout.LayoutParams(FILL,0,0.2f));
        a.body.addView(new Space(a),2,new LinearLayout.LayoutParams(FILL,0,0.25f));
        a.body.addView(new Space(a),6,new LinearLayout.LayoutParams(FILL,0,0.3f));
        a.body.addView(new Space(a),8,new LinearLayout.LayoutParams(FILL,0,0.25f));
    }
    void update(){
        String value=amount.isEmpty()?"0":amount;
        int dot=value.indexOf('.');String head=dot<0?value:value.substring(0,dot);
        StringBuilder s=new StringBuilder(head);
        for(int i=s.length()-3;i>0;i-=2)s.insert(i,',');
        display.setText(a.getString(R.string.amount_format,s,dot<0?"":value.substring(dot)));
        display.setTextColor(amount.isEmpty()?a.muted:a.ink);display.setContentDescription("Amount in rupees "+value);
    }
    void categoriesGrid(){
        grid.removeAllViews();
        List<Category> cats=a.book.categories();
        int columns=a.scale()>1.45?2:a.width()<350||a.scale()>1.15?3:4;
        int cell=Math.max(70,(Math.min(580,a.width())-36)/columns);
        for(int i=0;i<cats.size();i+=columns*2){
            LinearLayout group=a.col();
            for(int r=0;r<2;r++){
                LinearLayout line=a.row();
                for(int j=0;j<columns;j++){
                    int n=i+r*columns+j;
                    if(n>=cats.size()) {a.flex(line,new Space(a));continue;}
                    Category cat=cats.get(n);
                    boolean picked=cat.id().equals(selected);
                    LinearLayout tile=a.col();tile.setGravity(Gravity.CENTER);a.pad(tile,1,4);
                    int color=TINT[cat.icon()];
                    ImageView v=a.icon(picked?16:cat.icon(),picked?a.onAccent:a.night?a.mix(color,Color.WHITE,.57f):color,22);
                    v.setBackground(a.round(picked?a.accent:a.mix(a.surface,color,a.night?.22f:.12f),16));a.pad(v,9,8);
                    tile.addView(v,a.lp(a.dp(44),a.dp(a.compact()?35:40)));a.space(tile,4);
                    TextView t=a.center(cat.name(),12,picked?a.accent:a.ink,true);
                    t.setMaxLines(1);t.setEllipsize(TextUtils.TruncateAt.END);a.add(tile,t);
                    tile.setContentDescription(cat.name());tile.setSelected(picked);
                    a.tap(tile,picked?a.soft:0,20,()->{selected=cat.id();categoriesGrid();});
                    tile.setOnLongClickListener(x->{edit(cat);return true;});
                    a.flex(line,tile);
                }
                a.add(group,line);
            }
            grid.addView(group,a.lp(a.dp(cell*columns),WRAP));
        }
    }
    void categories(){
        a.primary(a.body,"Add category",()->edit(null));
        a.detail(a.body,"Hold a category on Add Xpense to edit it. Swipe sideways to see more categories.");
        for(Category c:a.book.categories()){
            LinearLayout card=a.card(a.body),line=a.row();
            line.addView(a.icon(c.icon(),a.accent,22),a.lp(a.dp(24),a.dp(24)));a.gap(line,12);
            a.flex(line,a.text(c.name(),17,a.ink,true));line.addView(a.action(14,"Edit "+c.name(),()->edit(c)));
            a.add(card,line);
            if(c.treat())a.detail(card,"Non-essential by default");
        }
    }
    void edit(Category cat){
        Ui.Form form=a.new Form(cat==null?"New category":"Edit category");
        EditText name=a.field(form.box,"Name",cat==null?"":cat.name(),false);
        int[] icon={cat==null?7:cat.icon()};
        LinearLayout icons=a.col();a.add(form.box,icons);
        Runnable draw=new Runnable(){public void run(){
            icons.removeAllViews();
            for(int r=0;r<2;r++){
                LinearLayout row=a.row();
                for(int j=0;j<4;j++){
                    int id=r*4+j;
                    ImageView pick=a.action(id,"Icon "+(id+1),()->{icon[0]=id;run();});
                    pick.setSelected(icon[0]==id);
                    if(icon[0]==id)pick.setBackground(a.round(a.soft,18));a.flex(row,pick);
                }
                a.add(icons,row);
            }
        }};draw.run();
        var treat=a.check(form.box,"Non-essential by default",cat!=null&&cat.treat());
        a.detail(form.box,"Ask “Was that worth it?” after a week. You can change this per purchase in History.");
        if(cat!=null)a.btn(form.box,"Delete category",()->a.confirm("Delete "+cat.name()+"?",
                "Old entries retain their category. You can still edit those expenses.","Delete",()->{
            if(a.book.categories().size()<=1){a.toast("Keep one category for logging.");return;}
            form.dialog.dismiss();a.save(b->b.drop(cat),"Category removed");
        }));
        form.open("Save",()->{
            String s=a.value(name);require(!s.isEmpty(),"Enter a category name.");
            for(Category c:a.book.categories())require(c.equals(cat)||!c.name().equalsIgnoreCase(s),"This category already exists.");
            Category next=new Category(cat==null?uid():cat.id(),s,icon[0],treat.isChecked(),false);
            a.save(b->b.put(next),"Category saved");
        });
    }
}
