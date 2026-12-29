package dev.parv.xpense;

import java.math.*;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import static java.math.RoundingMode.HALF_UP;

final class Rules {
    static void require(boolean ok, String message) {
        if (!ok) throw new IllegalArgumentException(message);
    }
    static LocalDate day(long time, ZoneId zone) {
        return Instant.ofEpochMilli(time).atZone(zone).toLocalDate();
    }
    static LocalDate nextDue(LocalDate due, int anchor) {
        YearMonth next = YearMonth.from(due).plusMonths(1);
        return next.atDay(Math.min(next.lengthOfMonth(), anchor));
    }
    static long money(String s) { return minor(s, 2); }
    static long minor(String input, int digits) {
        String s = input.trim();
        require(s.length() <= 32 && s.matches("(?:[0-9]+|[0-9]{1,3}(?:,[0-9]{2,3})*,[0-9]{3})?(?:\\.[0-9]*)?") &&
                s.chars().anyMatch(Character::isDigit), "Enter an amount using digits and a decimal point.");
        try {
            long v = new BigDecimal(s.replace(",","")).movePointRight(digits).longValueExact();
            require(v>0, "Enter an amount above zero.");
            return v;
        } catch (ArithmeticException ex) {
            throw new IllegalArgumentException("Amount too large or more than "+digits+" decimal places.");
        }
    }
    static int digits(String iso) {
        try {
            int n=Currency.getInstance(iso).getDefaultFractionDigits();
            require(n>=0 && n<=4, "Unsupported currency.");
            return n;
        } catch (IllegalArgumentException ex) { throw new IllegalArgumentException("Use a currency code like USD or JPY."); }
    }
    static BigDecimal rate(String s) {
        require(s.matches("[0-9]{1,10}(?:\\.[0-9]{1,16})?") && new BigDecimal(s).signum()>0, "Use a positive decimal rate.");
        return new BigDecimal(s);
    }
    static long inr(long original, String currency, String price) {
        try {
            long result=BigDecimal.valueOf(original,digits(currency)).multiply(rate(price))
                .movePointRight(2).setScale(0,HALF_UP).longValueExact();
            require(result>0,"Conversion is under one paisa.");
            return result;
        } catch(ArithmeticException e) { throw new IllegalArgumentException("Converted amount is too large."); }
    }
    static String decimal(long n) {return BigDecimal.valueOf(n,2).stripTrailingZeros().toPlainString();}
    static String rs(long n) { return rs(BigInteger.valueOf(n)); }
    static String rs(BigInteger n) {
        String s=new BigDecimal(n.abs(),2).toPlainString();
        int dot=s.indexOf('.');
        StringBuilder a=new StringBuilder(s.substring(0,dot));
        for(int i=dot-3;i>0;i-=2) a.insert(i,',');
        return (n.signum()<0?"−":"")+"₹"+a+(s.endsWith(".00")?"":s.substring(dot));
    }
    static BigInteger total(Collection<Book.Expense> list) {
        BigInteger sum=BigInteger.ZERO;
        for(Book.Expense e:list) sum=sum.add(BigInteger.valueOf(e.amount()));
        return sum;
    }
    static int percent(BigInteger part,BigInteger whole) {
        if (whole.signum()<=0) return 0;
        return part.multiply(BigInteger.valueOf(100)).divide(whole).min(BigInteger.valueOf(99999)).intValue();
    }
    // Exact integer cross products. Recurring bills still count towards the hard cap.
    static boolean red(BigInteger spent, BigInteger planned, long cap, int elapsed, int days) {
        BigInteger limit=BigInteger.valueOf(cap);
        return spent.compareTo(limit)>0 || spent.subtract(planned).multiply(BigInteger.valueOf(5L*days))
                .compareTo(limit.multiply(BigInteger.valueOf(5L*elapsed+days)))>0;
    }
    static long[] split(long value,int count) {
        require(count>=2 && count<=100,"Split between 2 and 100 people.");
        long[] parts=new long[count];
        for (int i=0;i<count;i++) parts[i]=value/count+(i<value%count?1:0);
        return parts;
    }
    static BigDecimal apr(String s) {
        require(s.matches("\\d{1,3}(\\.\\d{1,4})?"),"Enter an annual percentage from 0 to 999.9999.");
        return new BigDecimal(s);
    }
    // ACT/365. Carry fractional paise internally. Payments settle accrued interest first.
    // In compound mode, unpaid interest capitalizes on anchored monthly anniversaries.
    static BigInteger outstanding(Book.Loan loan,LocalDate asOf) {
        BigDecimal principal=BigDecimal.valueOf(loan.amount()), interest=BigDecimal.ZERO;
        BigDecimal rate=apr(loan.apr()).movePointLeft(2);
        LocalDate cursor=loan.date(), anniversary=cursor.plusMonths(1);
        List<Book.Payment> payments=new ArrayList<>(loan.paid());
        payments.sort(Comparator.comparing(Book.Payment::date));
        payments.add(new Book.Payment(asOf,0));
        int months=1;
        for(Book.Payment p:payments) {
            if(p.date().isAfter(asOf)) continue;
            require(!p.date().isBefore(cursor),"Repayment predates the loan.");
            do {
                boolean roll=loan.compound() && !anniversary.isAfter(p.date());
                LocalDate end=roll?anniversary:p.date();
                long days=ChronoUnit.DAYS.between(cursor,end);
                interest=interest.add(principal.multiply(rate).multiply(BigDecimal.valueOf(days))
                        .divide(BigDecimal.valueOf(365),16,HALF_UP));
                cursor=end;
                if(roll) {
                    principal=principal.add(interest); interest=BigDecimal.ZERO;
                    anniversary=loan.date().plusMonths(++months);
                }
            } while (cursor.isBefore(p.date()));
            BigDecimal amount=BigDecimal.valueOf(p.amount());
            int cmp=amount.compareTo(principal.add(interest).setScale(0,HALF_UP));
            require(cmp<=0,"Repayment exceeds the balance.");
            if(cmp==0) { principal=BigDecimal.ZERO; interest=BigDecimal.ZERO; }
            else {
                interest=interest.subtract(amount);
                if(interest.signum()<0){principal=principal.add(interest);interest=BigDecimal.ZERO;}
            }
        }
        return principal.add(interest).setScale(0,HALF_UP).toBigIntegerExact();
    }
    static String calculate(String expression) {
        String s=expression.replace(" ","").replace('×','*').replace('÷','/').replace('−','-');
        require(s.length()<=128 && s.matches("-?\\d+(?:\\.\\d+)?(?:[-+*/]-?\\d+(?:\\.\\d+)?)*"),
                "Use numbers with +, −, × or ÷.");
        BigDecimal sum=BigDecimal.ZERO, term=BigDecimal.ONE;
        char op='*';
        for(int i=0;i<s.length();) {
            int start=i;
            if(s.charAt(i)=='-')i++;
            while(i<s.length() && "+-*/".indexOf(s.charAt(i))<0)i++;
            BigDecimal x=new BigDecimal(s.substring(start,i));
            if(op=='+' || op=='-') { sum=sum.add(term); term=op=='+'?x:x.negate(); }
            else if(op=='*') term=term.multiply(x);
            else {
                require(x.signum()!=0,"Cannot divide by zero.");
                term=term.divide(x,MathContext.DECIMAL128);
            }
            if(i<s.length())op=s.charAt(i++);
        }
        return sum.add(term).setScale(2,HALF_UP).stripTrailingZeros().toPlainString();
    }
}
