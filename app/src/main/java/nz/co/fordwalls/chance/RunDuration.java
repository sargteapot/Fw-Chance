package nz.co.fordwalls.chance;

import java.util.Random;
import java.time.*;

/** The overall run is wall-clock time. A duration freezes on pause, a clock endpoint does not. */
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
    /** Next local clock occurrence, resolved once into an absolute instant. */
    static long nextClock(long after,int minute,ZoneId zone){
        if(minute<0||minute>=1440)throw new IllegalArgumentException("Choose a valid clock time");
        ZonedDateTime local=Instant.ofEpochMilli(after).atZone(zone);
        LocalTime time=LocalTime.of(minute/60,minute%60);
        // atZone moves a nonexistent spring-forward time forward; during overlaps,
        // choose the earliest occurrence still in the future.
        for(int d=0;d<=2;d++){
            LocalDateTime target=local.toLocalDate().plusDays(d).atTime(time);
            java.util.List<ZoneOffset> offsets=zone.getRules().getValidOffsets(target);
            if(offsets.isEmpty()){
                long ts=target.atZone(zone).toInstant().toEpochMilli();if(ts>after)return ts;
            }else for(ZoneOffset offset:offsets){
                long ts=target.toInstant(offset).toEpochMilli();if(ts>after)return ts;
            }
        }
        throw new IllegalArgumentException("Could not resolve clock time");
    }
    /** Explicit calendar dates never silently roll forward to another day. */
    static long datedClock(String date,int minute,ZoneId zone){
        if(minute<0||minute>=1440)throw new IllegalArgumentException("Choose a valid clock time");
        try{
            LocalDate day=LocalDate.parse(date);
            return day.atTime(minute/60,minute%60).atZone(zone).toInstant().toEpochMilli();
        }catch(DateTimeException|ArithmeticException e){throw new IllegalArgumentException("Choose a valid calendar date",e);}
    }
    static long resolveClock(String date,long after,int minute,ZoneId zone,String message){
        if(date==null||date.isEmpty())return nextClock(after,minute,zone); // pre-date timer migration
        long selected=datedClock(date,minute,zone);
        if(selected>after)return selected;
        // A fall-back day can have two occurrences of the selected wall time.
        // Use the later occurrence only if the earlier one has already passed.
        LocalDateTime local=LocalDate.parse(date).atTime(minute/60,minute%60);
        for(ZoneOffset offset:zone.getRules().getValidOffsets(local)){
            long candidate=local.toInstant(offset).toEpochMilli();if(candidate>after)return candidate;
        }
        throw new IllegalArgumentException(message);
    }
    static String dateAt(long instant,ZoneId zone){return Instant.ofEpochMilli(instant).atZone(zone).toLocalDate().toString();}
    /** Ordinary alerts must precede the cutoff; a dedicated final alert may occur at it. */
    static long nextDue(long now,long min,long max,long end,boolean adaptive,ActiveHours hours,Random rng){
        if(!adaptive||end<=0)return hours.advance(now,draw(min,max,rng));
        if(end<=now)return end;
        long upper=Math.min(max,hours.remaining(now,end-1)/1000*1000);
        if(upper<min)return end;
        if(hours.advance(now,upper)>=end)upper-=1000;
        return upper<min?end:hours.advance(now,draw(min,upper,rng));
    }
    /** Task completion deadlines are independent; the cutoff prevents starting another round. */
    static long wakeAt(long nextAlert,long end,boolean waitingForNewAlert){
        return waitingForNewAlert&&end>0?Math.min(nextAlert,end):nextAlert;
    }
}
