package nz.co.fordwalls.chance;

import java.util.Random;

/** A cumulative allowance. Positive draws spend it; optional negative draws return items. */
final class Quota {
    static final long MAX=Balance.MAX;
    private Quota(){}
    static void validate(long max,long used){
        if(max<1||max>MAX||used<0||used>max)throw new IllegalArgumentException("Choose a positive quota and a used total within it");
    }
    static final class Draw {
        final long change,used;final boolean blocked,partial;
        Draw(long change,long used,boolean blocked,boolean partial){this.change=change;this.used=used;this.blocked=blocked;this.partial=partial;}
    }
    private static final class Range {
        final long lo,hi;final boolean partial;
        Range(long lo,long hi,boolean partial){this.lo=lo;this.hi=hi;this.partial=partial;}
    }
    private static Range range(long max,long used,long lo,long hi,boolean refill,boolean partial){
        validate(max,used);Balance.validateChange(lo,hi);
        long remaining=max-used;
        if(remaining==0&&!refill)return null;
        long a=refill?Math.max(lo,-used):lo,b=Math.min(hi,remaining);
        if(refill&&used==0)a=Math.max(a,1);
        if(refill&&remaining==0)b=Math.min(b,-1);
        if(a<=b)return new Range(a,b,false);
        if(partial&&lo>0&&remaining>0&&remaining<lo)return new Range(remaining,remaining,true);
        if(partial&&refill&&hi<0&&used>0&&used< -hi)return new Range(-used,-used,true);
        return null;
    }
    static boolean canDraw(long max,long used,long lo,long hi,boolean refill,boolean partial){return range(max,used,lo,hi,refill,partial)!=null;}
    static Draw next(long max,long used,long lo,long hi,boolean refill,boolean partial,Random rng){
        Range r=range(max,used,lo,hi,refill,partial);
        if(r==null)return new Draw(0,used,true,false);
        long delta=Chance.integer(r.lo,r.hi,rng);
        return new Draw(delta,used+(refill?delta:Math.max(0,delta)),false,r.partial);
    }
    static Draw next(long max,long used,long lo,long hi,boolean refill,boolean partial){return next(max,used,lo,hi,refill,partial,Chance.RNG);}
}
