package nz.co.fordwalls.chance;

import java.util.Random;

/** The overall run is wall-clock time. Off hours still count; manual pause freezes it. */
final class RunDuration {
    static final long MAX_MS=30L*86400000L;
    static long draw(long min,long max,Random rng){
        if(min<1000||max>MAX_MS||min>max||min%1000!=0||max%1000!=0)
            throw new IllegalArgumentException("Choose a valid run duration up to 30 days");
        return Chance.integer(min/1000,max/1000,rng)*1000;
    }
    static long end(long now,long duration){return duration>0?Math.addExact(now,duration):0;}
    static boolean expired(long end,long now){return end>0&&now>=end;}
    static long remaining(long end,long now){return end>0?Math.max(0,end-now):0;}
    /** Task completion deadlines are independent; the cutoff prevents starting another round. */
    static long wakeAt(long nextAlert,long end,boolean waitingForNewAlert){
        return waitingForNewAlert&&end>0?Math.min(nextAlert,end):nextAlert;
    }
}
