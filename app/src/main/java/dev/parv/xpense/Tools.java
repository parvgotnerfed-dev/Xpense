package dev.parv.xpense;

import android.content.*;
import android.text.*;
import android.widget.*;
import java.math.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import java.util.regex.*;
import javax.net.ssl.HttpsURLConnection;
import static dev.parv.xpense.Book.*;
import static dev.parv.xpense.Rules.*;

final class Tools {
    final MainActivity a;
    Tools(MainActivity a){this.a=a;}
    void draw(){
        switch(a.pageName){
            case "Travel mode" -> travel();
            case "Split bill" -> splitBill();
            case "Calculator" -> calculator();
            case "Loan log" -> loans();
            case "Subscriptions" -> bills();
        }
    }
    void calculator(){
        LinearLayout box=a.card(a.body);
        EditText expression=a.field(box,"Calculation",a.home.amount,false);
        expression.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        expression.setSelection(expression.length());
        TextView result=a.text("",26,a.accent,true);a.add(box,result);
        for(String line:new String[]{"789÷","456×","123−",".0=+"}){
            LinearLayout keys=a.row();
            for(char ch:line.toCharArray()){
                a.flex(keys,a.button(""+ch,false,()->a.guard(()->{
                    if(ch=='='){
                        String out=calculate(a.value(expression));result.setText(out);expression.setText(out);expression.setSelection(expression.length());
                    }else expression.getText().insert(Math.max(0,expression.getSelectionStart()),""+ch);
                })));a.gap(keys,4);
            }
            a.add(box,keys);
        }
        a.pair(box,"Clear",()->{expression.setText("");result.setText("");},"Backspace",()->{
            int i=expression.getSelectionStart();if(i>0)expression.getText().delete(i-1,i);
        });
        a.primary(a.body,"Use amount",()->a.guard(()->{
            String out=calculate(a.value(expression));money(out);a.home.amount=out;a.go("Add Xpense");
        }));
        a.detail(a.body,"Multiplication and division first. Results round to the nearest paisa.");
    }
    void splitBill(){
        LinearLayout box=a.card(a.body);
        EditText total=a.field(box,"Bill total in ₹",a.home.amount,true);
        EditText count=a.field(box,"People including you","2",true);
        EditText names=a.field(box,"Optional names, separated by commas","",false);
        LinearLayout output=a.col();
        a.primary(box,"Split equally",()->a.guard(()->{
            long value=money(a.value(total));
            require(a.value(count).matches("[0-9]{1,3}"),"Use a whole number of people.");
            int n=Integer.parseInt(a.value(count));long[] parts=split(value,n);
            String[] labels=a.value(names).split(",",-1);
            require(a.value(names).isEmpty()||labels.length==n,"Enter one name per person or leave names blank.");
            StringBuilder s=new StringBuilder("Split bill · "+rs(value)+"\n");
            for(int i=0;i<n;i++){
                String name=i<labels.length?labels[i].trim():"";
                s.append("\n").append(name.isEmpty()?"Person "+(i+1):name).append("   ").append(rs(parts[i]));
            }
            String message=s.toString();output.removeAllViews();a.label(output,message);
            a.btn(output,"Share result",()->{
                Intent send=new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,message);
                a.startActivity(Intent.createChooser(send,"Share split"));
            });
        }));a.add(a.body,output);
        a.detail(a.body,"Any leftover paise go to the first people in the list. Sharing sends only the result shown.");
    }
    static Quote request(String code)throws Exception{
        digits(code);
        HttpsURLConnection c=(HttpsURLConnection)new URL("https://api.frankfurter.dev/v2/rate/"+code+"/INR").openConnection();
        c.setInstanceFollowRedirects(false);c.setConnectTimeout(6500);c.setReadTimeout(6500);c.setUseCaches(false);
        try{
            if(c.getResponseCode()!=200)throw new java.io.IOException();
            String body=new String(Vault.read(c.getInputStream(),8192),StandardCharsets.UTF_8);
            org.json.JSONObject data=new org.json.JSONObject(body);
            require(code.equals(data.getString("base"))&&"INR".equals(data.getString("quote")),"Mismatched quote.");
            Matcher m=Pattern.compile("\"rate\"\\s*:\\s*([0-9]+(?:\\.[0-9]+)?(?:[eE][-+]?\\d{1,2})?)\\s*[,}]").matcher(body);
            if(!m.find())throw new java.io.IOException();
            String price=new BigDecimal(m.group(1)).toPlainString();rate(price);
            return new Quote("fx"+code,code,price,LocalDate.parse(data.getString("date")));
        }finally{c.disconnect();}
    }
    void travel(){
        a.detail(a.body,"Convert to INR. Only the currency pair goes to Frankfurter when you tap Update rate.");
        a.primary(a.body,"New travel expense",this::travelForm);
        a.space(a.body,10);a.label(a.body,"Saved rates");
        List<Quote> list=a.book.all(Quote.class);
        if(list.isEmpty())a.detail(a.body,"No saved rates yet. You can enter your own rate offline.");
        for(Quote q:list)a.detail(a.body,q.iso()+"   ·   ₹"+q.price()+"   ·   "+q.date());
        a.label(a.body,"Travel history");
        for(Expense e:a.book.all(Expense.class))if(!e.iso().isEmpty()){
            LinearLayout b=a.card(a.body);a.label(b,a.reports.summary(e));a.detail(b,a.reports.foreign(e));
            a.tap(b,a.surface,24,()->a.reports.edit(e,null));
        }
    }
    void travelForm(){
        Ui.Form f=a.new Form("Travel expense");
        Map<String,String> codes=new TreeMap<>();
        for(Currency currency:Currency.getAvailableCurrencies()){
            String code=currency.getCurrencyCode();
            if(!code.equals("INR")&&currency.getDefaultFractionDigits()>=0)
                codes.put(code,code+" · "+currency.getDisplayName(Locale.ENGLISH));
        }
        String start=a.prefs.getString("currency","USD");
        Ui.Choice iso=a.new Choice(f.box,"Currency",codes,codes.containsKey(start)?start:"USD");
        EditText original=a.field(f.box,"Foreign amount","",true);
        EditText price=a.field(f.box,"INR per unit","",true);
        TextView status=a.detail(f.box,"");
        Quote[] loaded={null};
        Runnable cached=()->{
            Quote q=(Quote)a.db.snapshot.rows.get("fx"+iso.key);loaded[0]=q;
            price.setText(q==null?"":q.price());
            status.setText(q==null?"Enter a rate or fetch one.":"Saved rate · "+q.date());
        };
        iso.after=k->cached.run();cached.run();
        var refresh=a.button("Update rate",false,()->{});
        refresh.setOnClickListener(v->{
            String code=iso.key;refresh.setEnabled(false);status.setText("Checking rate…");
            new Thread(()->{
                try{
                    Quote q=request(code);
                    Ledger.io.execute(()->{
                        try{a.db.edit(b->b.put(q));}
                        catch(Exception ex){a.runOnUiThread(()->{refresh.setEnabled(true);status.setText("Couldn’t cache rate. Enter it manually.");});return;}
                        a.runOnUiThread(()->{refresh.setEnabled(true);if(iso.key.equals(code))cached.run();});
                    });
                }catch(Exception ex){
                    a.runOnUiThread(()->{
                        refresh.setEnabled(true);
                        if(!iso.key.equals(code))return;
                        Quote q=loaded[0];
                        if(q!=null){price.setText(q.price());status.setText("Offline or unavailable · saved rate "+q.date());}
                        else status.setText("No rate available. Enter your rate above.");
                    });
                }
            },"rate").start();
        });a.add(f.box,refresh);
        Map<String,String> cats=a.cats(false);
        Ui.Choice cat=a.new Choice(f.box,"Category",cats,cats.containsKey("c1")?"c1":cats.keySet().iterator().next());
        TextView result=a.label(f.box,"");
        TextWatcher watcher=new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int i,int n,int k){}
            public void onTextChanged(CharSequence s,int i,int n,int k){}
            public void afterTextChanged(Editable s){
                try{result.setText(rs(inr(minor(a.value(original),digits(iso.key)),iso.key,a.value(price))));}
                catch(Exception ex){result.setText("");}
            }
        };
        price.addTextChangedListener(watcher);original.addTextChangedListener(watcher);
        f.open("Add",()->{
            String code=iso.key,p=a.value(price);long raw=minor(a.value(original),digits(code));
            long value=inr(raw,code,p);
            String date=loaded[0]!=null&&p.equals(loaded[0].price())?loaded[0].date().toString():"Manual";
            Expense e=new Expense(uid(),LocalDate.now(),value,cat.key,"",false,a.book.category(cat.key).treat(),"",
                    System.currentTimeMillis(),"","",code,raw,p,date);
            a.prefs.edit().putString("currency",code).apply();
            a.save(b->b.log(e),"Travel expense added");
        });
    }
    void loans(){
        a.primary(a.body,"New loan",()->loan(null));
        a.detail(a.body,"Estimates use actual days over 365. Compound interest is added monthly. Repayments settle interest first.");
        List<Loan> list=a.book.all(Loan.class);
        if(list.isEmpty())a.detail(a.body,"Track money you lend or borrow separately from expenses.");
        for(Loan l:list){
            LinearLayout box=a.card(a.body);a.label(box,(l.lent()?"Lent to ":"Borrowed from ")+l.name());
            BigInteger balance=outstanding(l,LocalDate.now());
            a.add(box,a.text(balance.signum()==0?"Settled":rs(balance)+" left",23,a.accent,true));
            a.detail(box,rs(l.amount())+"  ·  "+l.apr()+"% p.a. "+(l.compound()?"compound":"simple")+"\n"+a.dateFmt.format(l.date()));
            for(Payment p:l.paid())a.btn(box,"Repaid "+rs(p.amount())+"  ·  "+a.dateFmt.format(p.date()),()->a.confirm("Undo repayment?",rs(p.amount()),"Undo",()->{
                List<Payment> paid=new ArrayList<>(l.paid());paid.remove(p);replace(l,paid);
            }));
            if(balance.signum()>0)a.btn(box,"Add repayment",()->{
                Ui.Form f=a.new Form("Repayment");
                EditText amount=a.field(f.box,"Amount in ₹","",true);Ui.Day date=a.new Day(f.box,"Paid on",LocalDate.now(),false);
                f.open("Save",()->{
                    long value=money(a.value(amount));require(!date.value.isBefore(l.date()),"Choose a date on or after the loan.");
                    List<Payment> paid=new ArrayList<>(l.paid());paid.add(new Payment(date.value,value));replace(l,paid);
                });
            });
            a.pair(box,"Edit",()->loan(l),"Delete",()->delete(l,l.name()));
        }
    }
    void delete(Row row,String name){
        a.confirm("Delete record?",name,"Delete",()->a.save(b->b.remove(row.id()),"Removed"));
    }
    void replace(Loan l,List<Payment> list){
        list.sort(Comparator.comparing(Payment::date));
        Loan next=new Loan(l.id(),l.name(),l.amount(),l.date(),l.lent(),l.apr(),l.compound(),list);
        outstanding(next,LocalDate.now());a.save(b->b.put(next),"Repayments updated");
    }
    void loan(Loan l){
        Ui.Form f=a.new Form(l==null?"New loan":"Edit loan");
        EditText name=a.field(f.box,"Name",l==null?"":l.name(),false);
        EditText principal=a.field(f.box,"Principal in ₹",l==null?"":decimal(l.amount()),true);
        Ui.Day date=a.new Day(f.box,"Started",l==null?LocalDate.now():l.date(),false);
        EditText rate=a.field(f.box,"Annual interest %",l==null?"0":l.apr(),true);
        var lent=a.check(f.box,"I lent this money",l==null||l.lent());
        var compound=a.check(f.box,"Compound monthly",l!=null&&l.compound());
        a.detail(f.box,"Leave both unchecked for a borrowed loan with simple interest.");
        f.open("Save",()->{
            require(!a.value(name).isEmpty(),"Enter a name.");apr(a.value(rate));
            Loan next=new Loan(l==null?uid():l.id(),a.value(name),money(a.value(principal)),date.value,lent.isChecked(),
                    a.value(rate),compound.isChecked(),l==null?Collections.emptyList():l.paid());
            outstanding(next,LocalDate.now());a.save(b->b.put(next),"Loan saved");
        });
    }
    void bills(){
        a.primary(a.body,"New subscription or trial",()->bill(null));
        a.detail(a.body,"Daily reminders from your chosen lead date until checked off. Monthly bills keep their original day. Trials are one-time.");
        if(!Reminders.allowed(a))a.btn(a.body,"Allow notifications",()->a.options.notifyPermission());
        List<Bill> bills=a.book.all(Bill.class);bills.sort(Comparator.comparing(Bill::due));
        if(bills.isEmpty())a.detail(a.body,"No subscriptions or trials yet.");
        for(Bill b:bills){
            LinearLayout box=a.card(a.body);
            a.label(box,b.name()+(b.trial()?" · Trial":""));
            a.add(box,a.text(rs(b.amount()),23,a.accent,true));
            a.detail(box,(b.done()?"Checked off":(b.dueBy(LocalDate.now())?"Reminder active  ·  ":"")+"Due "+a.dateFmt.format(b.due()))+
                    "\nRemind "+b.lead()+" days before");
            if(!b.done())a.btn(box,"Check off",()->{
                Ui.Form f=a.new Form("Check off "+b.name());
                var log=a.check(f.box,"Also log as a planned expense",false);
                a.detail(f.box,"Leave this off if you already logged it or cancelled the trial.");
                Map<String,String> cats=a.cats(false);
                Ui.Choice c=a.new Choice(f.box,"Category",cats,cats.containsKey("c3")?"c3":cats.keySet().iterator().next());
                f.open("Done",()->{
                    boolean add=log.isChecked();String cat=c.key;
                    a.save(book->{
                        book.put(b.check());
                        if(add)book.log(new Expense(uid(),LocalDate.now(),b.amount(),cat,b.name(),true,false,"",System.currentTimeMillis(),"","","",0,"",""));
                    },"Checked off");
                });
            });
            a.pair(box,"Edit",()->bill(b),"Delete",()->delete(b,b.name()));
        }
    }
    void bill(Bill b){
        Ui.Form f=a.new Form("Subscription or free trial");
        EditText name=a.field(f.box,"Name",b==null?"":b.name(),false);
        EditText amount=a.field(f.box,"Charge in ₹",b==null?"":decimal(b.amount()),true);
        Ui.Day due=a.new Day(f.box,"Next due date",b==null?LocalDate.now().plusDays(7):b.due(),true);
        EditText lead=a.field(f.box,"Days before (0–365)",b==null?"3":""+b.lead(),true);
        var trial=a.check(f.box,"One-time free trial ending",b!=null&&b.trial());
        f.open("Save",()->{
            require(!a.value(name).isEmpty(),"Enter a name.");
            require(a.value(lead).matches("[0-9]{1,3}")&&Integer.parseInt(a.value(lead))<=365,"Choose 0–365 days.");
            int anchor=b!=null&&b.due().equals(due.value)?b.anchor():due.value.getDayOfMonth();
            Bill next=new Bill(b==null?uid():b.id(),a.value(name),money(a.value(amount)),due.value,anchor,
                    Integer.parseInt(a.value(lead)),trial.isChecked(),false);
            a.save(book->book.put(next),"Reminder saved");
        });
    }
}
