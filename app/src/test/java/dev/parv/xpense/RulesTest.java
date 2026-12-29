package dev.parv.xpense;
import org.junit.Test;
import static org.junit.Assert.*;
import java.math.*;
import java.time.*;
import java.util.*;
import static dev.parv.xpense.Book.*;
import static dev.parv.xpense.Capture.*;
import static dev.parv.xpense.Rules.*;

public class RulesTest {
    LocalDate now=LocalDate.of(2024,2,29);
    ZoneId zone=ZoneId.of("Asia/Kolkata");
    Expense item(long amount,boolean planned) {return new Expense("x",now,amount,"c1","Tea",planned,true,"",1,"","","",0,"","");}
    @Test public void moneyExact() {
        assertEquals(10000001,money("1,00,000.01"));
        assertEquals("₹1,00,000.01",rs(10000001));
        assertEquals(1,money(".01"));assertEquals(Long.MAX_VALUE,money("92233720368547758.07"));
        for(String s:new String[]{"","12,34","0","-1","1e5","0.001","92233720368547758.08","..","NaN"})
            assertThrows(IllegalArgumentException.class,()->money(s));
        assertEquals(new BigInteger("18446744073709551614"),total(Arrays.asList(item(Long.MAX_VALUE,false),item(Long.MAX_VALUE,false))));
    }
    @Test public void exactRateAndSplit(){
        assertEquals(1125,inr(15,"JPY","0.75"));
        assertEquals(1001,inr(100,"USD","10.005"));
        assertEquals(1234,minor("1.234",digits("KWD")));
        assertArrayEquals(new long[]{34,33,33},split(100,3));
        assertEquals(Long.MAX_VALUE,Arrays.stream(split(Long.MAX_VALUE,7)).sum());
        assertEquals("7",calculate("1+2×3"));assertEquals("0.3",calculate("0.1+0.2"));
        assertThrows(IllegalArgumentException.class,()->calculate("3/0"));
    }
    @Test public void dateBoundaries(){
        LocalDate jan=LocalDate.of(2024,1,31);assertEquals(now,nextDue(jan,31));
        assertEquals(LocalDate.of(2024,3,31),nextDue(now,31));
        assertEquals(LocalDate.of(2025,1,31),nextDue(LocalDate.of(2024,12,31),31));
        for(int anchor=29;anchor<=31;anchor++)assertEquals(28,nextDue(jan.plusYears(1),anchor).getDayOfMonth());
        long t=Instant.parse("2024-02-29T19:00:00Z").toEpochMilli();
        assertEquals(now,day(t,ZoneOffset.UTC));assertEquals(now.plusDays(1),day(t,zone));
        Bill bill=new Bill("b","Data",999,now,31,2,false,false);
        assertTrue(bill.dueBy(now.minusDays(2)));assertTrue(bill.dueBy(now.plusDays(7)));
        assertFalse(bill.check().dueBy(now.plusDays(1)));
    }
    @Test public void budgetStrict(){
        assertFalse(red(BigInteger.valueOf(3000),BigInteger.ZERO,10000,3,30));
        assertTrue(red(BigInteger.valueOf(3001),BigInteger.ZERO,10000,3,30));
        assertFalse(red(BigInteger.valueOf(10000),BigInteger.valueOf(9000),10000,3,30));
        assertTrue(red(BigInteger.valueOf(10001),BigInteger.valueOf(10001),10000,30,30));
    }
    @Test public void rederive(){
        Book b=fresh(now.minusMonths(1));assertTrue(b.missed(now));b.nothing(now);
        assertFalse(b.missed(now));b.nothing(now.minusDays(1));assertEquals(2,b.streak(now));
        YearMonth m=YearMonth.from(now);
        b.put(new Limit(limitKey(m,""),m,"",200));b.log(item(300,false));
        assertTrue(b.hot(now));assertTrue(item(300,false).review(now.plusWeeks(1)));
        assertFalse(item(300,false).review(now.plusDays(6)));
        b.log(item(100,false));assertFalse(b.hot(now));assertEquals(2,b.streak(now));b.remove("x");
        assertEquals(1,b.streak(now));assertTrue(b.all(Expense.class).isEmpty());
    }
    @Test public void interestAndRepayment(){
        Loan s=new Loan("l","A",10000,now,true,"10",false,Collections.emptyList());
        assertEquals(BigInteger.valueOf(11000),outstanding(s,now.plusDays(365)));
        Loan c=new Loan("k","B",10000,now,false,"10",true,Collections.emptyList());
        assertTrue(outstanding(c,now.plusDays(365)).intValue()>11000);
        Loan paid=new Loan("k","B",10000,now,false,"10",true,Arrays.asList(new Payment(now,10000)));
        assertEquals(BigInteger.ZERO,outstanding(paid,now.plusYears(1)));
    }
    Alert parse(String text,long t){return Capture.parse("com.phonepe.app","UPI",text,t,false,false);}
    @Test public void filter(){
        for(String word:new String[]{"OTP","one time password","failed","refund","reversed","credited","received","cashback",
                "unsuccessful","offer","payment pending","will be debited","not debited","declined","reward","promotional","request"})
            assertNull(word,parse("Paid Rs. 10.00 "+word,1));
        assertNull(parse("INR 500 credited to your account",1));
        assertNull(Capture.parse("other","UPI","Paid Rs 100",1,false,false));
        assertEquals(234500,parse("A/c debited INR 2,345.00. Avl Bal Rs. 1,000",1).amount());
        assertFalse(parse("Sent ₹10 to A and ₹20 to B",2).certain());
    }
    @Test public void dedup(){
        Book b=fresh(now);
        Alert a=parse("Paid ₹150 to Tea. UPI ref 123456789000",1);
        assertEquals(Decision.LOG,ingest(b,a,zone));
        assertEquals(Decision.IGNORE,ingest(b,a,zone));
        Alert sms=Capture.parse("messages","VK-HDFCBK","INR 150 debited from A/c 11 UTR: 123456789000",2,true,false);
        assertNotNull(sms);assertEquals(Decision.IGNORE,ingest(b,sms,zone));
        assertEquals(Decision.PENDING,ingest(b,parse("Rs 150 sent to Tea",3),zone));
        assertEquals(1,b.all(Expense.class).size());assertEquals(1,b.all(Pending.class).size());
        Book c=fresh(now);
        ingest(c,a,zone);
        assertEquals(Decision.LOG,ingest(c,parse("Paid ₹150 UTR: 223456789000",4),zone));
    }
    @Test public void vaultRoundTripAndReject()throws Exception{
        Book b=fresh(now);b.log(item(1500,true));b.nothing(now.minusDays(1));
        b.put(new Quote("fxUSD","USD","81.30",now));
        b.put(new Loan("l","名",10000,now,true,"5.1",true,Arrays.asList(new Payment(now,1))));
        b.put(new Bill("b","Mobile",10000,now,31,1,false,false));
        b.put(new Pending("p",now,12,"test",1,"h","","maybe"));
        b.put(new Receipt("seenabc",1,"",200));
        YearMonth m=YearMonth.from(now);b.put(new Limit(limitKey(m,"c1"),m,"c1",10000));
        char[] key="my passphrase 🔐".toCharArray();
        byte[] sealed=Vault.seal(b,key);
        assertEquals(b.rows,Vault.open(sealed,key).rows);
        assertThrows(Exception.class,()->Vault.open(sealed,"wrong".toCharArray()));
        sealed[48]^=1;assertThrows(Exception.class,()->Vault.open(sealed,key));
        assertThrows(Exception.class,()->Vault.open(Arrays.copyOf(sealed,27),key));
        assertEquals(1500,((Expense)b.rows.get("x")).amount());
    }
}
