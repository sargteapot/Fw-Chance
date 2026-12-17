package nz.co.fordwalls.chance;

import java.time.*;
import java.util.Objects;

/** Weekly local-time schedule. The selected day is the day an overnight window starts. */
final class ActiveHours {
    static final int ALL_DAYS=127;
    static final long MAX_SEARCH_DAYS=400;
    private final int startMinute,endMinute,days;
    private final ZoneId zone;
    private final boolean enabled;
    ActiveHours(boolean enabled,int startMinute,int endMinute,int days,ZoneId zone){
        if(enabled&&(startMinute<0||startMinute>=1440||endMinute<0||endMinute>=1440||days<1||days>ALL_DAYS))
            throw new IllegalArgumentException("Choose valid active hours and at least one day");
        this.enabled=enabled;this.startMinute=startMinute;this.endMinute=endMinute;this.days=days;this.zone=Objects.requireNonNull(zone);
    }
    private static final class Window {
        final Instant start,end;
        Window(Instant start,Instant end){this.start=start;this.end=end;}
    }
    private boolean daySelected(LocalDate date){return (days&(1<<(date.getDayOfWeek().getValue()-1)))!=0;}
    private Window window(LocalDate date){
        if(!daySelected(date))return null;
        // Equal times mean the entire selected calendar day.
        LocalTime start=startMinute==endMinute?LocalTime.MIDNIGHT:LocalTime.of(startMinute/60,startMinute%60);
        LocalTime end=startMinute==endMinute?LocalTime.MIDNIGHT:LocalTime.of(endMinute/60,endMinute%60);
        LocalDate endDate=startMinute>=endMinute?date.plusDays(1):date;
        Instant first=date.atTime(start).atZone(zone).toInstant();
        Instant last=endDate.atTime(end).atZone(zone).toInstant();
        return last.isAfter(first)?new Window(first,last):null;
    }
    private Window nextWindow(Instant instant){
        LocalDate date=instant.atZone(zone).toLocalDate().minusDays(1);
        for(int i=0;i<=9;i++){
            Window w=window(date.plusDays(i));if(w!=null&&instant.isBefore(w.end))return w;
        }
        throw new IllegalStateException("No active window found");
    }
    boolean isActive(long time){
        if(!enabled)return true;
        Instant instant=Instant.ofEpochMilli(time);Window w=nextWindow(instant);
        return !instant.isBefore(w.start);
    }
    long nextActive(long time){
        if(!enabled)return time;
        Instant instant=Instant.ofEpochMilli(time);Window w=nextWindow(instant);
        return Math.max(time,w.start.toEpochMilli());
    }
    /** Advance by active time, skipping closed hours. The end boundary is exclusive. */
    long advance(long time,long remaining){
        if(remaining<0)throw new IllegalArgumentException("Time cannot be negative");
        if(!enabled)return Math.addExact(time,remaining);
        long cursor=time,limit=Instant.ofEpochMilli(time).plus(Duration.ofDays(MAX_SEARCH_DAYS)).toEpochMilli();
        while(cursor<=limit){
            Window w=nextWindow(Instant.ofEpochMilli(cursor));long begin=Math.max(cursor,w.start.toEpochMilli()),end=w.end.toEpochMilli();
            if(begin>limit)break;
            long available=end-begin;
            if(remaining<available){
                long result=begin+remaining;if(result<=limit)return result;break;
            }
            remaining-=available;cursor=end;
        }
        throw new IllegalArgumentException("Active hours are too short for this interval; choose a wider schedule or shorter time");
    }
    /** Active milliseconds still remaining between now and an already-scheduled deadline. */
    long remaining(long time,long due){
        if(due<=time)return 0;
        if(!enabled)return due-time;
        long total=0,cursor=time;
        // Saved schedules normally have a bounded horizon. Do not let corrupt data block the app.
        long limit=Math.min(due,Instant.ofEpochMilli(time).plus(Duration.ofDays(MAX_SEARCH_DAYS+2)).toEpochMilli());
        while(cursor<limit){
            Window w=nextWindow(Instant.ofEpochMilli(cursor));long begin=Math.max(cursor,w.start.toEpochMilli());
            if(begin>=limit)break;
            long end=Math.min(limit,w.end.toEpochMilli());total+=end-begin;cursor=end;
        }
        return total;
    }
}
