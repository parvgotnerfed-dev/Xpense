package dev.parv.xpense;

import android.graphics.*;
import android.view.*;
import android.widget.*;
import java.math.*;
import java.time.*;
import java.time.format.*;
import java.util.*;
import static dev.parv.xpense.Book.*;
import static dev.parv.xpense.Rules.*;
import static dev.parv.xpense.Ui.*;

final class Reports {
    final MainActivity a;
    YearMonth month=YearMonth.now();
    YearMonth budgetMonth=month;
    int maxRows=50;
    final DateTimeFormatter monthFmt=DateTimeFormatter.ofPattern("MMMM uuuu",Locale.ENGLISH);
    Reports(MainActivity a){this.a=a;}
    void history(){
        LinearLayout l=a.body;
        LocalDate today=LocalDate.now();
        List<Pending> pending=a.book.all(Pending.class);
        if(!pending.isEmpty())a.label(l,"Needs your decision  ·  "+pending.size());
        for(Pending p:pending){
            LinearLayout box=a.card(l);
            a.label(box,rs(p.amount())+"   ·   "+p.reason());
            a.detail(box,p.source()+"\n"+a.dateFmt.format(p.date())+"  ·  "+Instant.ofEpochMilli(p.timestamp()).atZone(ZoneId.systemDefault()).toLocalTime().withNano(0));
            a.pair(box,"Review",()->edit(null,p),"Dismiss",()->a.confirm("Dismiss alert?","No new expense will be added.","Dismiss",
                ()->a.save(b->{b.remove(p.id());Capture.remember(b,p.hash(),p.timestamp(),p.ref(),p.amount());},"Dismissed")));
        }
        List<Expense> entries=a.book.all(Expense.class);
        entries.sort(Comparator.comparing(Expense::date).thenComparingLong(Expense::timestamp).reversed());
        List<Expense> due=new ArrayList<>();for(Expense e:entries)if(e.review(today))due.add(e);
        if(!due.isEmpty()){
            LinearLayout box=a.card(l);a.label(box,"Was that worth it?");
            a.detail(box,due.size()+" to review. Your answers never change Bean’s mood.");
            Expense e=due.get(0);a.label(box,summary(e));a.detail(box,a.dateFmt.format(e.date())+"  "+e.note());
            LinearLayout line=a.row();
            for(String answer:new String[]{"Yes","No","Skip"}){
                a.flex(line,a.button(answer,false,()->a.save(b->b.put(e.answer(answer)),"Review saved")));a.gap(line,4);
            }
            a.add(box,line);
        }
        a.label(l,"Expenses  ·  "+entries.size());
        if(entries.isEmpty())a.detail(l,"Tap + to log your first purchase.");
        LocalDate prev=null;int n=0;
        for(Expense e:entries){
            if(n++==maxRows){a.btn(l,"Show more",()->{maxRows+=50;a.render(true);});break;}
            if(!e.date().equals(prev)){prev=e.date();a.detail(l,a.dateFmt.format(prev));}
            LinearLayout card=a.card(l);LinearLayout row=a.row();
            row.addView(a.icon(a.book.category(e.category()).icon(),a.accent,22),a.lp(a.dp(24),a.dp(24)));a.gap(row,12);
            a.flex(row,a.text(summary(e),16,a.ink,true));row.addView(a.action(14,"Edit expense",()->edit(e,null)));
            a.add(card,row);
            if(!e.note().isEmpty())a.detail(card,e.note());
            if(!e.iso().isEmpty())a.detail(card,foreign(e));
            if(e.planned())a.detail(card,"Planned recurring bill");
            if(e.treat())a.detail(card,e.answer().isEmpty()?"Non-essential  ·  Review "+a.dateFmt.format(e.date().plusWeeks(1)):
                    "Worth it?  "+e.answer());
            a.tap(card,a.surface,24,()->edit(e,null));
        }
        List<Zero> zero=a.book.all(Zero.class);
        if(!zero.isEmpty()){
            a.label(l,"No-spend check-ins");zero.sort(Comparator.comparing(Zero::date).reversed());
            for(Zero z:zero)a.btn(l,a.dateFmt.format(z.date())+"   ·   Undo",()->a.confirm("Remove check-in?",
                    "This day will no longer count towards your streak.","Remove",()->a.save(b->b.remove(z.id()),"Check-in removed")));
        }
    }
    String summary(Expense e){return rs(e.amount())+"   ·   "+a.categoryName(e.category());}
    String foreign(Expense e){
        return e.iso()+" "+BigDecimal.valueOf(e.original(),digits(e.iso())).toPlainString()+"  ×  "+e.price()+" INR  ·  "+e.quoted();
    }
    void edit(Expense old,Pending pending){
        boolean incoming=old==null;
        boolean foreign=!incoming&&!old.iso().isEmpty();
        Ui.Form f=a.new Form(incoming?"Confirm expense":"Edit expense");
        if(incoming)a.detail(f.box,"Only add this if it is a separate payment.");
        if(foreign)a.detail(f.box,foreign(old));
        EditText amount=a.field(f.box,foreign?"Amount in "+old.iso():"Amount in ₹",foreign?
                BigDecimal.valueOf(old.original(),digits(old.iso())).toPlainString():decimal(incoming?pending.amount():old.amount()),true);
        EditText rate=foreign?a.field(f.box,"INR per "+old.iso(),old.price(),true):null;
        var cats=a.cats(false);
        String id=incoming?cats.keySet().iterator().next():old.category();
        if(!cats.containsKey(id))cats.put(id,a.categoryName(id)+" (deleted)");
        Ui.Choice category=a.new Choice(f.box,"Category",cats,id);
        Ui.Day date=a.new Day(f.box,"Date",incoming?pending.date():old.date(),false);
        EditText note=a.field(f.box,"Note",incoming?"":old.note(),false);
        var planned=a.check(f.box,"Planned recurring bill",!incoming&&old.planned());
        var treat=a.check(f.box,"Non-essential",incoming?a.book.category(id).treat():old.treat());
        category.after=k->treat.setChecked(a.book.category(k).treat());
        if(!incoming)a.btn(f.box,"Delete expense",()->a.confirm("Delete this expense?",summary(old),"Delete",()->{
            f.dialog.dismiss();
            a.save(b->{b.remove(old.id());Capture.remember(b,old.hash(),old.timestamp(),old.ref(),old.amount());},"Expense deleted");
        }));
        f.open(incoming?"Add":"Save",()->{
            long original=foreign?minor(a.value(amount),digits(old.iso())):0;
            String price=foreign?a.value(rate):"";
            long value=foreign?inr(original,old.iso(),price):money(a.value(amount));
            String answer=!incoming&&old.date().equals(date.value)&&value==old.amount()&&old.treat()==treat.isChecked()?old.answer():"";
            Expense next=new Expense(incoming?uid():old.id(),date.value,value,category.key,a.value(note),planned.isChecked(),
                    treat.isChecked(),answer,incoming?pending.timestamp():old.timestamp(),incoming?pending.hash():old.hash(),
                    incoming?pending.ref():old.ref(),foreign?old.iso():"",original,price,
                    foreign?(price.equals(old.price())?old.quoted():"Manual"):"");
            a.save(b->{if(incoming)b.remove(pending.id());b.log(next);},"Expense saved");
        });
    }
    void monthBar(boolean budgets){
        YearMonth m=budgets?budgetMonth:month;
        LinearLayout bar=a.row();
        bar.addView(a.action(15,"Previous month",()->switchMonth(budgets,m.minusMonths(1))));
        TextView title=a.center(monthFmt.format(m),18,a.ink,true);a.flex(bar,title);
        a.tap(title,0,16,()->switchMonth(budgets,YearMonth.now()));
        bar.addView(a.action(18,"Next month",()->switchMonth(budgets,m.plusMonths(1))));
        a.add(a.body,bar);a.space(a.body,8);
    }
    void switchMonth(boolean budget,YearMonth m){
        if(m.getYear()<1900||m.getYear()>9999)return;
        if(budget)budgetMonth=m;else month=m;a.render(false);
    }
    void bar(LinearLayout where,int percent,int color){
        LinearLayout track=a.row();track.setBackground(a.round(a.outline,8));
        View part=new View(a);part.setBackground(a.round(color,8));
        track.setWeightSum(100);track.addView(part,new LinearLayout.LayoutParams(0,FILL,Math.min(100,percent)));
        where.addView(track,a.lp(FILL,a.dp(10)));
    }
    void budgets(){
        monthBar(true);LinearLayout l=a.body;
        List<Pace> limits=a.book.pace(budgetMonth,LocalDate.now());
        if(limits.isEmpty()){
            LinearLayout empty=a.card(l);a.label(empty,"Set your monthly limits");
            a.detail(empty,"Start with an overall budget or pick one category.");
        }
        for(Pace p:limits){
            Limit limit=p.limit();LinearLayout box=a.card(l);
            LinearLayout row=a.row();a.flex(row,a.text(a.categoryName(limit.category()),18,a.ink,true));
            row.addView(a.action(14,"Edit budget",()->limit(limit)));a.add(box,row);
            a.label(box,rs(p.spent())+" of "+rs(limit.amount()));
            int percentage=percent(p.spent(),BigInteger.valueOf(limit.amount()));
            bar(box,percentage,p.red()?RED:a.accent);a.space(box,6);
            a.detail(box,(percentage==99999?"99,999+":percentage)+"% used  ·  "+rs(BigInteger.valueOf(limit.amount()).subtract(p.spent()))+" left");
            if(p.red())a.label(box,"!  Slow down · "+(p.spent().compareTo(BigInteger.valueOf(limit.amount()))>0?"over budget":"ahead of pace"));
            if(p.planned().signum()>0)a.detail(box,rs(p.planned())+" planned, excluded from pace.");
        }
        a.primary(l,"Set budget",()->limit(null));
        var previous=a.book.pace(budgetMonth.minusMonths(1),LocalDate.now());
        if(!previous.isEmpty())a.btn(l,"Copy missing limits from last month",()->{
            YearMonth target=budgetMonth;
            a.save(b->{for(Pace p:previous){
                String cat=p.limit().category(),id=limitKey(target,cat);
                if(!b.rows.containsKey(id)&&(cat.isEmpty()||!b.category(cat).hidden()))b.put(new Limit(id,target,cat,p.limit().amount()));
            }},"Monthly limits copied");
        });
        a.detail(l,"A red bar means you’re over your limit, or your unplanned spending is more than 20 percentage points ahead of the month. Planned bills still count toward your total.");
    }
    void limit(Limit old){
        Ui.Form f=a.new Form(monthFmt.format(budgetMonth));
        Ui.Choice c=old==null?a.new Choice(f.box,"Budget for",a.cats(true),""):null;
        if(old!=null)a.label(f.box,a.categoryName(old.category()));
        EditText cap=a.field(f.box,"Monthly limit in ₹",old==null?"":decimal(old.amount()),true);
        if(old!=null)a.btn(f.box,"Remove budget",()->a.confirm("Remove budget?","Your expenses stay in History.","Remove",()->{
            f.dialog.dismiss();a.save(b->b.remove(old.id()),"Budget removed");
        }));
        f.open("Save",()->{
            String cat=old==null?c.key:old.category(),id=limitKey(budgetMonth,cat);
            require(old!=null||!a.book.rows.containsKey(id),"Edit the existing limit with its pencil.");
            Limit next=new Limit(id,budgetMonth,cat,money(a.value(cap)));
            a.save(b->b.put(next),"Budget saved");
        });
    }
    void insights(){
        monthBar(false);LocalDate today=LocalDate.now();
        List<Expense> list=a.book.month(month);
        BigInteger sum=total(list);
        LinearLayout hero=a.card(a.body);a.detail(hero,"Total spent");a.add(hero,a.text(rs(sum),32,a.ink,true));
        a.detail(hero,list.size()+(list.size()==1?" purchase   ·   ":" purchases   ·   ")+a.book.streak(today)+" day logging streak");
        Map<String,BigInteger> groups=new LinkedHashMap<>();
        Map<LocalDate,BigInteger> daily=new HashMap<>();
        for(Expense e:list){
            groups.merge(e.category(),BigInteger.valueOf(e.amount()),BigInteger::add);
            daily.merge(e.date(),BigInteger.valueOf(e.amount()),BigInteger::add);
        }
        if(!groups.isEmpty()){
            List<String> order=new ArrayList<>(groups.keySet());
            order.sort(Comparator.comparing(groups::get,Comparator.reverseOrder()));
            LinearLayout graph=a.card(a.body);a.label(graph,"By category");
            for(String key:order){
                BigInteger value=groups.get(key);
                int share=percent(value,sum);
                a.detail(graph,a.categoryName(key)+"  ·  "+rs(value)+"  ·  "+share+"%");
                bar(graph,Math.max(1,share),a.night?a.mix(TINT[a.book.category(key).icon()],Color.WHITE,.4f):TINT[a.book.category(key).icon()]);
                a.space(graph,8);
            }
            int days=month.equals(YearMonth.now())?today.getDayOfMonth():month.lengthOfMonth();
            a.label(graph,"Daily average  ·  "+rs(sum.divide(BigInteger.valueOf(days))));
            BigInteger prev=total(a.book.month(month.minusMonths(1)));
            if(prev.signum()>0&&sum.equals(prev))a.detail(graph,"Same total as the previous full month.");
            else if(prev.signum()>0)a.detail(graph,rs(sum.subtract(prev).abs())+(sum.compareTo(prev)<0?" less than":" more than")+" the previous full month.");
            a.detail(graph,"Largest category  ·  "+a.categoryName(order.get(0)));
        }else a.detail(a.body,"No spending logged this month.");
        LinearLayout cal=a.card(a.body);a.label(cal,"Spending calendar");a.detail(cal,"Tap or hold a day for details.");
        LinearLayout row=a.row();
        for(String d:new String[]{"M","T","W","T","F","S","S"})a.flex(row,a.center(d,12,a.muted,true));
        a.add(cal,row);
        BigInteger high=daily.isEmpty()?BigInteger.ONE:Collections.max(daily.values());
        int first=month.atDay(1).getDayOfWeek().getValue()-1;
        for(int i=0;i<42;i++){
            if(i%7==0){if(i>=first+month.lengthOfMonth())break;row=a.row();a.add(cal,row);}
            int d=i-first+1;
            if(d<=0||d>month.lengthOfMonth()){a.flex(row,new Space(a));continue;}
            LocalDate day=month.atDay(d);BigInteger v=daily.getOrDefault(day,BigInteger.ZERO);
            TextView dayCell=a.center(""+d,13,a.ink,true);
            dayCell.setMinimumHeight(a.dp(42));dayCell.setContentDescription(a.dateFmt.format(day)+", "+rs(v));
            a.tap(dayCell,v.signum()==0?0:a.mix(a.surface,a.accent,.10f+.36f*percent(v,high)/100f),15,()->day(day,list,v));
            dayCell.setOnLongClickListener(x->{day(day,list,v);return true;});
            if(day.equals(today))dayCell.setPaintFlags(dayCell.getPaintFlags()|Paint.UNDERLINE_TEXT_FLAG);
            a.flex(row,dayCell);
        }
        LinearLayout recap=a.card(a.body);a.label(recap,"Monthly summary");
        LocalDate unlock=a.book.start().plusMonths(1);
        if(today.isBefore(unlock))a.detail(recap,"Unlocks "+a.dateFmt.format(unlock)+" after a month of use.");
        else if(list.isEmpty())a.detail(recap,"Choose a month with logged purchases.");
        else {
            LocalDate peak=Collections.max(daily.entrySet(),Map.Entry.comparingByValue()).getKey();
            a.detail(recap,"You spent "+rs(sum)+" across "+daily.size()+" days. Your biggest day was "+a.dateFmt.format(peak)+" at "+rs(daily.get(peak))+".");
            int yes=0,no=0;BigInteger planned=BigInteger.ZERO;
            for(Expense e:list){if(e.answer().equals("Yes"))yes++;if(e.answer().equals("No"))no++;if(e.planned())planned=planned.add(BigInteger.valueOf(e.amount()));}
            a.detail(recap,"Planned bills  ·  "+rs(planned)+"\nWorth it  ·  "+yes+" of "+(yes+no)+" answered");
        }
    }
    void day(LocalDate day,List<Expense> list,BigInteger total){
        Ui.Form f=a.new Form(a.dateFmt.format(day));a.label(f.box,rs(total));
        for(Expense e:list)if(e.date().equals(day))a.detail(f.box,summary(e)+" "+e.note());
        if(total.signum()==0)a.detail(f.box,a.book.days().contains(day)?"No-spend check-in":"No purchases logged.");
        f.open();
    }
    void pet(){
        LocalDate today=LocalDate.now();boolean missed=a.book.missed(today),red=a.book.hot(today);
        LinearLayout hero=a.card(a.body);Art.Bean bean=new Art.Bean(a,missed||red);
        hero.addView(bean,a.lp(FILL,a.dp(222)));
        bean.setOnClickListener(v->v.animate().translationY(-a.dp(10)).setDuration(125).withEndAction(()->v.animate().translationY(0).setDuration(150).start()).start());
        a.add(hero,a.center(missed?"Bean missed you":red?"Let’s slow down":"Bean’s happy",25,a.ink,true));a.space(hero,12);
        a.add(hero,a.center(missed?"A check-in today is enough. Log a purchase or tell me you spent nothing.":
                red?"A budget is running hot. Thanks for logging honestly. We can plan the rest together.":
                a.book.days().contains(today)?"Nice job keeping track today. Every honest entry counts.":"Ready when you are. Small check-ins add up.",16,a.muted,false));
        a.space(hero,14);a.add(hero,a.center(a.book.streak(today)+" day streak",17,a.accent,true));
        if(red)a.btn(a.body,"Check budgets",()->a.go("Budgets"));
        if(!a.book.days().contains(today))a.primary(a.body,"Spent nothing today",()->a.save(b->b.nothing(today),"Checked in with Bean"));
        else a.detail(a.body,"Checked in today. Adding an expense replaces a no-spend check-in.");
        a.detail(a.body,"No points to lose. Reviews never affect Bean, and a budget warning is separate from checking in.");
    }
}
