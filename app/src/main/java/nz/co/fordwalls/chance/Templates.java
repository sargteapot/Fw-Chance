package nz.co.fordwalls.chance;

import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Expands each parenthesised integer range independently, without altering ordinary prose. */
final class Templates {
    private static final Pattern RANGE = Pattern.compile("\\(\\s*(?:(balance)\\s*:\\s*)?([+-]?\\d+)\\s*[-–—]\\s*([+-]?\\d+)\\s*\\)",Pattern.CASE_INSENSITIVE);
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
        Matcher m=RANGE.matcher(text);while(m.find())if(m.group(1)!=null)return true;return false;
    }
    static final class TrackedResult {
        final String text;final long total;final int draws;final boolean blocked;
        TrackedResult(String text,long total,int draws,boolean blocked){this.text=text;this.total=total;this.draws=draws;this.blocked=blocked;}
    }
    static TrackedResult expandTracked(String text,long totalMin,long totalMax,long current,Random rng){
        validate(text);Balance.validateTotal(totalMin,totalMax,current);
        Matcher m=RANGE.matcher(text);StringBuffer out=new StringBuffer();int draws=0;boolean blocked=false;
        while(m.find()){
            long low=parse(m.group(2)),high=parse(m.group(3));String replacement;
            if(m.group(1)!=null){
                Balance.Draw d=Balance.next(totalMin,totalMax,current,low,high,rng);current=d.total;blocked|=d.blocked;draws++;
                replacement=Balance.signed(d.change,0);
            }else replacement=Long.toString(Chance.integer(low,high,rng));
            m.appendReplacement(out,Matcher.quoteReplacement(replacement));
        }
        m.appendTail(out);return new TrackedResult(out.toString(),current,draws,blocked);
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
