package nz.co.fordwalls.chance;

import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Expands each parenthesised integer range independently, without altering ordinary prose. */
final class Templates {
    private static final Pattern RANGE = Pattern.compile("\\(\\s*(?:(balance|quota)\\s*:\\s*)?([+-]?\\d+)\\s*[-–—]\\s*([+-]?\\d+)\\s*\\)",Pattern.CASE_INSENSITIVE);
    private Templates() {}
    private static long parse(String value) {
        try {
            long n=Long.parseLong(value);
            if(n < -1000000000L || n > 1000000000L) throw new NumberFormatException();
            return n;
        } catch(NumberFormatException e) {
            throw new IllegalArgumentException("Random range numbers must be between -1,000,000,000 and 1,000,000,000");
        }
    }
    static void validate(String text) {
        Matcher m=RANGE.matcher(text);
        while(m.find()) {
            long low=parse(m.group(2)),high=parse(m.group(3));
            if(low>high) throw new IllegalArgumentException("Range "+m.group()+" must have its smaller number first");
        }
    }
    static String expand(String text,Random rng) {
        validate(text);
        Matcher m=RANGE.matcher(text);StringBuffer out=new StringBuffer();
        while(m.find())m.appendReplacement(out,Matcher.quoteReplacement(Long.toString(Chance.integer(parse(m.group(2)),parse(m.group(3)),rng))));
        m.appendTail(out);return out.toString();
    }
    static String expand(String text){return expand(text,Chance.RNG);}
    static boolean hasTracked(String text){
        Matcher m=RANGE.matcher(text);while(m.find())if("balance".equalsIgnoreCase(m.group(1)))return true;return false;
    }
    static boolean hasQuota(String text){
        Matcher m=RANGE.matcher(text);while(m.find())if("quota".equalsIgnoreCase(m.group(1)))return true;return false;
    }
    static boolean quotaCanDraw(String text,long max,long used,boolean refill,boolean partial){
        Matcher m=RANGE.matcher(text);
        while(m.find())if("quota".equalsIgnoreCase(m.group(1))&&Quota.canDraw(max,used,parse(m.group(2)),parse(m.group(3)),refill,partial))return true;
        return false;
    }
    static final class BoundedResult {
        final String text;final long balance,used;final int balanceDraws,quotaDraws;final boolean blocked,partial;
        BoundedResult(String text,long balance,long used,int balanceDraws,int quotaDraws,boolean blocked,boolean partial){this.text=text;this.balance=balance;this.used=used;this.balanceDraws=balanceDraws;this.quotaDraws=quotaDraws;this.blocked=blocked;this.partial=partial;}
    }
    static BoundedResult expandBounded(String text,boolean balanceEnabled,long lower,long upper,long balance,boolean quotaEnabled,long max,long used,boolean refill,boolean finalPartial,Random rng){
        validate(text);
        if(balanceEnabled)Balance.validateTotal(lower,upper,balance);
        if(quotaEnabled)Quota.validate(max,used);
        Matcher m=RANGE.matcher(text);StringBuffer out=new StringBuffer();int bd=0,qd=0;boolean blocked=false,partial=false;
        while(m.find()){
            long lo=parse(m.group(2)),hi=parse(m.group(3));String replacement;
            if("balance".equalsIgnoreCase(m.group(1))){
                if(!balanceEnabled)throw new IllegalArgumentException("Enable running balance for marked range");
                Balance.Draw d=Balance.next(lower,upper,balance,lo,hi,rng);balance=d.total;blocked|=d.blocked;bd++;
                replacement=Balance.signed(d.change,0);
            }else if("quota".equalsIgnoreCase(m.group(1))){
                if(!quotaEnabled)throw new IllegalArgumentException("Enable quota for marked range");
                Quota.Draw d=Quota.next(max,used,lo,hi,refill,finalPartial,rng);used=d.used;blocked|=d.blocked;partial|=d.partial;qd++;
                replacement=Long.toString(d.change);
            }else replacement=Long.toString(Chance.integer(lo,hi,rng));
            m.appendReplacement(out,Matcher.quoteReplacement(replacement));
        }
        m.appendTail(out);return new BoundedResult(out.toString(),balance,used,bd,qd,blocked,partial);
    }
    static final class TrackedResult {
        final String text;final long total;final int draws;final boolean blocked;
        TrackedResult(String text,long total,int draws,boolean blocked){this.text=text;this.total=total;this.draws=draws;this.blocked=blocked;}
    }
    static TrackedResult expandTracked(String text,long totalMin,long totalMax,long current,Random rng){
        BoundedResult r=expandBounded(text,true,totalMin,totalMax,current,false,0,0,false,false,rng);
        return new TrackedResult(r.text,r.balance,r.balanceDraws,r.blocked);
    }
    static String safeExpand(String text){
        // An imported or older saved string must never abort a background alarm.
        try{return expand(text);}catch(IllegalArgumentException ignored){return text;}
    }
    static String legacyRoutine(String line){
        String[] p=line.split("\\|",-1);
        if(p.length!=3 || p[0].trim().isEmpty())return line;
        try{
            long lo=parse(p[1].trim()),hi=parse(p[2].trim());
            if(lo>hi)return line;
            return "("+lo+"-"+hi+") "+p[0].trim();
        }catch(IllegalArgumentException e){return line;}
    }
}
