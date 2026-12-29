package nz.co.fordwalls.chance;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** (X) refers to the one duration drawn by this option's timer, never another random draw. */
final class WheelTimerLabel {
    private static final Pattern VALUE=Pattern.compile("\\(\\s*x\\s*\\)(?:\\s*(seconds?|secs?|s|minutes?|mins?|m|hours?|hrs?|h|days?|d)\\b)?",Pattern.CASE_INSENSITIVE);
    private static long unit(String name){
        if(name==null)return 0;
        switch(Character.toLowerCase(name.charAt(0))){case 'm':return 60000;case 'h':return 3600000;case 'd':return 86400000;default:return 1000;}
    }
    /** A whole-minute/hour/day range with that explicit label unit draws whole units. */
    static long draw(long min,long max,String label,Random rng){
        if(min==max)return min;
        long step=1000;Matcher m=VALUE.matcher(label);
        while(m.find())if(m.group(1)!=null){long requested=unit(m.group(1));if(min%requested==0&&max%requested==0)step=requested;break;}
        return Chance.integer(min/step,max/step,rng)*step;
    }
    static String render(String label,long durationMs,boolean hidden){
        if(durationMs<=0)return label;
        Matcher m=VALUE.matcher(label);StringBuffer out=new StringBuffer();
        while(m.find()){
            String suffix=m.group(1),replacement;
            if(hidden)replacement="?";
            else if(suffix==null)replacement=WheelWait.duration(durationMs);
            else replacement=BigDecimal.valueOf(durationMs).divide(BigDecimal.valueOf(unit(suffix)),6,RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
            // Preserve the user's spaces and unit spelling; replace only the parenthesised token.
            String match=m.group();int end=match.indexOf(')')+1;replacement+=match.substring(end);
            m.appendReplacement(out,Matcher.quoteReplacement(replacement));
        }
        m.appendTail(out);return out.toString();
    }
}
