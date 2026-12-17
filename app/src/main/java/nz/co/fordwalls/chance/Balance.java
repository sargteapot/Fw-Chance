package nz.co.fordwalls.chance;

import java.util.Random;

/** A random signed change restricted by both its requested range and a stored total. */
final class Balance {
    static final long MAX=1000000000000L;
    private Balance(){}
    static void validateTotal(long lower,long upper,long current){
        if(lower < -MAX || upper > MAX || lower>=upper || current<lower || current>upper)
            throw new IllegalArgumentException("Choose increasing total limits and a balance inside them");
    }
    static void validateChange(long lower,long upper){
        if(lower < -MAX || upper > MAX || lower>upper)
            throw new IllegalArgumentException("Choose a valid change range");
    }
    static final class Draw {
        final long change,total;final boolean blocked;
        Draw(long change,long total,boolean blocked){this.change=change;this.total=total;this.blocked=blocked;}
    }
    static Draw next(long totalMin,long totalMax,long current,long changeMin,long changeMax,Random random){
        validateTotal(totalMin,totalMax,current);validateChange(changeMin,changeMax);
        long low=Math.max(changeMin,totalMin-current),high=Math.min(changeMax,totalMax-current);
        // At a boundary, force movement inward instead of allowing a zero change.
        if(current==totalMin)low=Math.max(low,1);
        if(current==totalMax)high=Math.min(high,-1);
        // A one-directional consequence may have no legal change at a bound.
        // Explicitly report a no-op rather than inventing a change outside the configured range.
        if(low>high)return new Draw(0,current,true);
        long delta=Chance.integer(low,high,random);
        return new Draw(delta,current+delta,false);
    }
    static Draw next(long totalMin,long totalMax,long current,long changeMin,long changeMax){return next(totalMin,totalMax,current,changeMin,changeMax,Chance.RNG);}
    static String signed(long n,int decimals){return (n>0?"+":"")+Chance.decimal(n,decimals);}
}
