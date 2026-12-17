package nz.co.fordwalls.chance;
import java.util.*;
import java.security.SecureRandom;
import java.math.BigDecimal;
import java.math.RoundingMode;

final class Chance {
    static final Random RNG = new SecureRandom();
    /** Change only the sign, preserving editable digits and decimal precision. */
    static String toggleSign(String value) {
        String text=value.trim();
        if(text.startsWith("-"))return text.substring(1);
        if(text.startsWith("+"))return "-"+text.substring(1);
        return "-"+text;
    }
    static long integer(long min, long max, Random rng) {
        if(min>max || min < -1000000000000L || max > 1000000000000L) throw new IllegalArgumentException("Invalid range");
        long n=max-min+1, bits, value;
        do { bits=rng.nextLong()>>>1; value=bits%n; } while(bits-value+n-1<0);
        return min+value;
    }
    static long integer(long min,long max){return integer(min,max,RNG);}
    static List<Long> numbers(long min,long max,int count,boolean unique) {
        if(min>max || min < -1000000000000L || max > 1000000000000L || count<1 || count>1000 || (unique && max-min+1<count)) throw new IllegalArgumentException("Check range and quantity");
        ArrayList<Long> out=new ArrayList<>();
        if(!unique){for(int i=0;i<count;i++)out.add(integer(min,max));return out;}
        // Floyd's sampling algorithm, bounded even when sampling the whole range.
        HashSet<Long> used=new HashSet<>();
        for(long j=max-count+1;j<=max;j++){long t=integer(min,j);used.add(used.contains(t)?j:t);}
        out.addAll(used);Collections.shuffle(out,RNG);return out;
    }
    static List<String> lines(String raw){
        ArrayList<String> result=new ArrayList<>();
        for(String s:raw.split("\\r?\\n"))if(!s.trim().isEmpty())result.add(s.trim());
        if(result.isEmpty() || result.size()>500)throw new IllegalArgumentException("Enter 1–500 items, one per line");
        return result;
    }
    static int weighted(List<Double> weights) {return weighted(weights,RNG);}
    static int weighted(List<Double> weights, Random rng) {
        double total=0;
        for(double w:weights){if(!Double.isFinite(w)||w<=0) throw new IllegalArgumentException("Weights must be positive");total+=w;}
        if(!Double.isFinite(total)||total<=0)throw new IllegalArgumentException("Invalid weights");
        double r=rng.nextDouble()*total;
        for(int i=0;i<weights.size();i++){r-=weights.get(i);if(r<0)return i;}
        return weights.size()-1;
    }
    static String decimal(long value,int places){return BigDecimal.valueOf(value,places).toPlainString();}
}
