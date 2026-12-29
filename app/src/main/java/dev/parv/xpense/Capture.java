package dev.parv.xpense;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.ZoneId;
import java.util.*;
import java.util.regex.*;
import static dev.parv.xpense.Book.*;

/** Pure, conservative Indian payment notification classifier. Never persists message bodies. */
final class Capture {
    private static Pattern p(String regex){return Pattern.compile(regex,Pattern.CASE_INSENSITIVE);}
    private static final Pattern IGNORE=p("\\b(?:otps?|o[. ]t[. ]p|one[ -]?time|unsent|declining|incomplete|dispute|reversal|chargeback|redeem|promo|discounted|benefits?|voucher|bounced|suspended|expired|cash back|cash-back|pay now|prizes?|unsuccessfully|debit will|has not been|not been|was not|failed to|couldn.t|reverted|returned|on hold|did not|wasn.t|authori[sz]ation|bonus|coupon|verification|authentication|passcode|pin|declined?|fail(?:ed|ure)?|unsuccessful|error|denied|cancel(?:led|ed)?|could not|cannot|unable|rejected|revers(?:al|ed)|refund\\w*|cash[ -]?back|promo\\w*|coupons?|offers?|reward\\w*|discount|win|congratulations|earn|sale|save|requests?|collect|pending|processing|initiated|scheduled|upcoming|mandate|autopay reminder|due|reminder|will be|to be|not debited|attempt\\w*|unsuccessful|received|deposited|incoming|added to|credited to (?:your|you)|you got)\\b|\\b(?:not|never)\\s+(?:sent|paid|successful|completed)|\\bpay\\s+(?:rs|inr|₹)");
    private static final Pattern OUT=p("\\b(?:debited|spent|paid|sent|transferred|withdrawn|purchase(?:d)?|payment (?:of .*? )?(?:successful|complete[d]?))\\b");
    private static final Pattern AMOUNT=p("(?:₹|\\b(?:inr|rs\\.?))\\s*[:.-]?\\s*([0-9][0-9,]*(?:\\.[0-9]+)?)(?![\\d.][0-9])");
    private static final Pattern REF=p("\\b(?:utr|rrn|(?:upi|txn|transaction)\\s*(?:ref(?:erence)?|id|no)|ref(?:erence)?)\\s*(?:no\\.?|number|id)?\\s*[:#./-]?\\s*([0-9a-z]{8,36})\\b");
    private static final Pattern FINANCE=p("upi|\\ba/?c\\b|bank|account|card|\\bimps\\b|\\bneft\\b|wallet|paytm|gpay|phonepe|bhim");
    private static final Pattern APP=p("^(com\\.google\\.android\\.apps\\.nbu\\.paisa\\.user|com\\.phonepe\\.app|net\\.one97\\.paytm|in\\.org\\.npci\\.upiapp|com\\.mobikwik_new|com\\.myairtelapp|com\\.sbi\\.lotusintouch|com\\.snapwork\\.hdfc|com\\.csam\\.icici\\.bank\\.imobile|com\\.axis\\.mobile|com\\.dreamplug\\.androidapp)$");
    private static final Pattern SMS=p("^(?:[a-z]{2}-)?(?:[a-z]{6})(?:-[a-z])?$");
    static String digest(String s){
        try {
            byte[] d=MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().withoutPadding().encodeToString(d);
        }catch(Exception ex){throw new IllegalStateException(ex);}
    }
    record Alert(long amount,String ref,String hash,long time,String source,boolean certain){}
    static Alert parse(String pkg,String sender,String content,long time,boolean sms,boolean approved){
        if(content==null || content.length()>2500 || pkg.equals("dev.parv.xpense"))return null;
        boolean known=APP.matcher(pkg).matches() || approved;
        if(!known&&!sms)return null;
        String text=(sender+" "+content).replace('\u00a0',' ').replaceAll("\\s+"," ").trim();
        if(IGNORE.matcher(text).find())return null;
        Matcher out=OUT.matcher(text);
        boolean outgoing=out.find();
        if(text.toLowerCase(Locale.ROOT).contains("credited") &&
                (!outgoing||!p("\\bdebited\\b.{0,100}\\b(?:beneficiary|to|and)\\b.{0,80}\\bcredited\\b").matcher(text).find()))return null;
        if(!outgoing || (!known&&!FINANCE.matcher(text).find()))return null;
        if(p("\\b(?:sent to you|paid to you|paid you|sent you|transferred to your|credited|received from)\\b").matcher(text).find()
                && !p("\\bdebited\\b").matcher(text).find())return null;
        Matcher amount=AMOUNT.matcher(text);
        Long value=null;
        boolean unsure=false;
        while(amount.find()){
            String before=text.substring(0,amount.start());
            if(p("(?:balance|bal|limit|avl|available|fee|charges?)\\W*(?:is|of)?\\W*$").matcher(before).find())continue;
            long n;
            try{n=Rules.money(amount.group(1).replaceAll(",$",""));}catch(Exception e){return null;}
            if(value!=null&&value!=n)unsure=true;
            if(value==null)value=n;
        }
        if(value==null)return null;
        Matcher ref=REF.matcher(text);
        String id=ref.find()?digest(ref.group(1).toUpperCase(Locale.ROOT)):"";
        boolean trusted=known || (sms && SMS.matcher(sender.trim()).matches() && !id.isEmpty());
        return new Alert(value,id,digest(pkg+"|"+text+"|"+time),time,pkg,!unsure&&trusted);
    }
    enum Decision { IGNORE, PENDING, LOG }
    static Decision ingest(Book b,Alert a,ZoneId zone) {
        if(a==null)return Decision.IGNORE;
        boolean similar=false;
        for(Row row:b.rows.values()) {
            long amount,time;String ref,hash;
            if(row instanceof Expense e){amount=e.amount();time=e.timestamp();ref=e.ref();hash=e.hash();}
            else if(row instanceof Pending p){amount=p.amount();time=p.timestamp();ref=p.ref();hash=p.hash();}
            else if(row instanceof Receipt r){amount=r.amount();time=r.timestamp();ref=r.ref();hash=r.id().substring(4);}
            else continue;
            if(a.hash.equals(hash))return Decision.IGNORE;
            if(!a.ref.isEmpty() && a.ref.equals(ref)) {
                if(amount==a.amount)return Decision.IGNORE;
                similar=true;
            }
            if(amount==a.amount && Math.abs(time-a.time)<=15*60000 &&
                    (a.ref.isEmpty()||ref.isEmpty()))similar=true;
        }
        var day=Rules.day(a.time,zone);
        if(similar||!a.certain) {
            b.put(new Pending(uid(),day,a.amount,a.source,a.time,a.hash,a.ref,
                    similar?"Possible duplicate":"Check amount and sender"));
            return Decision.PENDING;
        }
        String category=b.rows.get("c7") instanceof Category c && !c.hidden()?"c7":"captured";
        if(category.equals("captured")) for(Category c:b.categories()) if(c.id().startsWith("auto-")) {category=c.id();break;}
        if(category.equals("captured") && (!(b.rows.get(category) instanceof Category old)||old.hidden())){
            category="auto-"+uid();b.put(new Category(category,"Captured",7,false,false));
        }
        b.log(new Expense(uid(),day,a.amount,category,"Auto · "+a.source,false,false,"",a.time,a.hash,a.ref,"",0,"",""));
        return Decision.LOG;
    }
    static void remember(Book b,String hash,long time,String ref,long amount) {
        if(!hash.isEmpty()) b.put(new Receipt("seen"+hash,time,ref,amount));
    }
}
