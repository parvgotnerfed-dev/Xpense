package dev.parv.xpense;

import java.math.BigInteger;
import java.time.*;
import java.util.*;
import static dev.parv.xpense.Rules.*;

/** One immutable row per item. Writers only change a private copy of the map. */
final class Book {
    interface Row { String id(); }
    record Category(String id,String name,int icon,boolean treat,boolean hidden) implements Row {}
    record Expense(String id,LocalDate date,long amount,String category,String note,boolean planned,
                   boolean treat,String answer,long timestamp,String hash,String ref,
                   String iso,long original,String price,String quoted) implements Row {
        Expense answer(String value) { return new Expense(id,date,amount,category,note,planned,treat,
                value,timestamp,hash,ref,iso,original,price,quoted); }
        boolean review(LocalDate now){return treat && answer.isEmpty() && !date.plusWeeks(1).isAfter(now);}
    }
    record Limit(String id,YearMonth month,String category,long amount) implements Row {}
    record Zero(String id,LocalDate date) implements Row {}
    record Pending(String id,LocalDate date,long amount,String source,long timestamp,String hash,
                   String ref,String reason) implements Row {}
    record Receipt(String id,long timestamp,String ref,long amount) implements Row {}
    record Bill(String id,String name,long amount,LocalDate due,int anchor,int lead,boolean trial,boolean done) implements Row {
        boolean dueBy(LocalDate day) {return !done && !day.isBefore(due.minusDays(lead));}
        Bill check() {return new Bill(id,name,amount,trial?due:nextDue(due,anchor),anchor,lead,trial,trial);}
    }
    record Payment(LocalDate date,long amount) {}
    record Loan(String id,String name,long amount,LocalDate date,boolean lent,String apr,
                boolean compound,List<Payment> paid) implements Row {}
    record Quote(String id,String iso,String price,LocalDate date) implements Row {}
    record Start(String id,LocalDate date) implements Row {}
    record Pace(Limit limit,BigInteger spent,BigInteger planned,boolean red) {}
    final LinkedHashMap<String,Row> rows=new LinkedHashMap<>();
    static String uid(){return UUID.randomUUID().toString();}
    Book(){}
    Book(Book b){rows.putAll(b.rows);}
    void put(Row row){ rows.put(row.id(),row); }
    void remove(String id){rows.remove(id);}
    <T extends Row> List<T> all(Class<T> type) {
        ArrayList<T> out=new ArrayList<>();
        for(Row r:rows.values()) if(type.isInstance(r))out.add(type.cast(r));
        return out;
    }
    static Book fresh(LocalDate date) {
        Book b=new Book();
        b.put(new Start("start",date));
        String[] names={"Food","Travel","Shopping","Bills","Health","Fun","Home","Other"};
        for(int i=0;i<names.length;i++) b.put(new Category("c"+i,names[i],i,i==2||i==5,false));
        return b;
    }
    LocalDate start(){return ((Start)rows.get("start")).date();}
    Category category(String key) {return (Category)rows.get(key);}
    List<Category> categories(){
        List<Category> cats=all(Category.class); cats.removeIf(Category::hidden);return cats;
    }
    void drop(Category c) {
        require(categories().size()>1,"Keep one category for logging.");
        put(new Category(c.id,c.name,c.icon,c.treat,true));
    }
    void log(Expense e){remove("zero"+e.date);put(e);}
    void nothing(LocalDate day) {
        for(Expense e:all(Expense.class))require(!e.date.equals(day),"You already logged a purchase today.");
        put(new Zero("zero"+day,day));
    }
    Set<LocalDate> days(){
        Set<LocalDate> days=new HashSet<>();
        for(Row r:rows.values()) {
            if(r instanceof Expense e)days.add(e.date);
            if(r instanceof Zero z)days.add(z.date);
        }
        return days;
    }
    int streak(LocalDate now) {
        Set<LocalDate> days=days();
        LocalDate d=days.contains(now)?now:now.minusDays(1);
        int n=0;
        while(days.contains(d)){n++;d=d.minusDays(1);}
        return n;
    }
    boolean missed(LocalDate now) {
        Set<LocalDate> set=days();
        return start().isBefore(now) && !set.contains(now.minusDays(1)) && !set.contains(now);
    }
    List<Expense> month(YearMonth month) {
        List<Expense> entries=all(Expense.class);
        entries.removeIf(e->!YearMonth.from(e.date).equals(month));
        return entries;
    }
    List<Pace> pace(YearMonth m, LocalDate now) {
        List<Expense> entries=month(m);
        List<Pace> result=new ArrayList<>();
        int elapsed=m.equals(YearMonth.from(now))?now.getDayOfMonth():m.atDay(1).isAfter(now)?0:m.lengthOfMonth();
        for(Limit l:all(Limit.class))if(l.month.equals(m)) {
            BigInteger spent=BigInteger.ZERO,planned=BigInteger.ZERO;
            for(Expense e:entries)if(l.category.isEmpty()||l.category.equals(e.category)) {
                spent=spent.add(BigInteger.valueOf(e.amount));
                if(e.planned)planned=planned.add(BigInteger.valueOf(e.amount));
            }
            result.add(new Pace(l,spent,planned,Rules.red(spent,planned,l.amount,elapsed,m.lengthOfMonth())));
        }
        return result;
    }
    boolean hot(LocalDate now) {
        for(Pace p:pace(YearMonth.from(now),now)) if(p.red)return true;
        return false;
    }
    static String limitKey(YearMonth month,String cat){return "limit"+month+":"+cat;}
    static void valid(boolean ok){require(ok,"Unreadable or inconsistent data.");}
    private static void date(LocalDate d){valid(d.getYear()>=1900 && d.getYear()<=9999);}
    private static void name(String s){valid(!s.trim().isEmpty() && s.length()<=160);}
    void validate(){
        valid(rows.get("start") instanceof Start && !categories().isEmpty());
        Set<LocalDate> used=new HashSet<>();
        for(Row r:rows.values()) {
            valid(!r.id().isEmpty() && r.id().length()<=128);
            if(r instanceof Start s){date(s.date);valid(s.id.equals("start"));}
            if(r instanceof Category c){name(c.name);valid(c.icon>=0&&c.icon<8);}
            if(r instanceof Expense e){
                date(e.date);used.add(e.date);
                valid(e.amount>0 && rows.get(e.category) instanceof Category && e.note.length()<=240 &&
                        Arrays.asList("","Yes","No","Skip").contains(e.answer));
                if(!e.iso.isEmpty()) {
                    valid(e.original>0 && inr(e.original,e.iso,e.price)==e.amount);
                    if(!e.quoted.equals("Manual"))date(LocalDate.parse(e.quoted));
                }
            }
            if(r instanceof Zero z){date(z.date);valid(z.id.equals("zero"+z.date));}
            if(r instanceof Limit l){
                date(l.month.atDay(1));
                valid(l.amount>0 && (l.category.isEmpty()||rows.get(l.category) instanceof Category)
                        && l.id.equals(limitKey(l.month,l.category)));
            }
            if(r instanceof Bill b){
                name(b.name);date(b.due);
                valid(b.amount>0 && b.lead>=0 && b.lead<=365 && b.anchor>=1 && b.anchor<=31
                        && b.due.getDayOfMonth()==Math.min(b.anchor,b.due.lengthOfMonth()));
            }
            if(r instanceof Loan l){
                name(l.name);date(l.date);valid(l.amount>0);Rules.apr(l.apr);
                LocalDate last=l.date;
                for(Payment p:l.paid){date(p.date);valid(p.amount>0 && !p.date.isBefore(l.date));if(last.isBefore(p.date))last=p.date;}
                if(!l.paid.isEmpty()) outstanding(l,last);
            }
            if(r instanceof Quote q){digits(q.iso);rate(q.price);date(q.date);valid(q.id.equals("fx"+q.iso));}
            if(r instanceof Pending p){date(p.date);valid(p.amount>0 && !p.hash.isEmpty());name(p.source);}
            if(r instanceof Receipt x)valid(x.amount>0 && x.id.startsWith("seen") && x.id.length()>4);
        }
        for(Zero z:all(Zero.class))valid(!used.contains(z.date));
    }
}
