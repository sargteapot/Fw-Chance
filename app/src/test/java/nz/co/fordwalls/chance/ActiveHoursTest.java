package nz.co.fordwalls.chance;

import org.junit.Test;
import java.time.*;
import static org.junit.Assert.*;

public class ActiveHoursTest {
    private static final ZoneId NZ=ZoneId.of("Pacific/Auckland");
    private static long time(String s){return LocalDateTime.parse(s).atZone(NZ).toInstant().toEpochMilli();}
    private static long mins(long n){return n*60000;}
    private static ActiveHours hours(int days){return new ActiveHours(true,360,1080,days,NZ);}
    @Test public void openingAndClosingAreUnambiguous(){
        ActiveHours h=hours(127);assertFalse(h.isActive(time("2026-12-18T05:59")));assertTrue(h.isActive(time("2026-12-18T06:00")));
        assertFalse(h.isActive(time("2026-12-18T18:00")));assertEquals(time("2026-12-19T06:00"),h.nextActive(time("2026-12-18T18:00")));
    }
    @Test public void pausesOvernightThenResumesRemaining(){
        ActiveHours h=hours(127);long now=time("2026-12-18T17:30"),due=h.advance(now,mins(90));
        assertEquals(time("2026-12-19T07:00"),due);assertEquals(mins(90),h.remaining(now,due));assertEquals(mins(60),h.remaining(time("2026-12-18T20:00"),due));
    }
    @Test public void exactClosingBoundaryMovesToOpening(){assertEquals(time("2026-12-19T06:00"),hours(127).advance(time("2026-12-18T17:00"),mins(60)));}
    @Test public void startsDuringOffHoursDoNotCountClosedTime(){assertEquals(time("2026-12-19T06:30"),hours(127).advance(time("2026-12-18T22:00"),mins(30)));}
    @Test public void skipsUnselectedDays(){ActiveHours h=hours(31);assertEquals(time("2026-12-21T07:00"),h.advance(time("2026-12-18T17:30"),mins(90)));}
    @Test public void overnightUsesStartDay(){ActiveHours h=new ActiveHours(true,22*60,6*60,1<<4,NZ);
        assertTrue(h.isActive(time("2026-12-19T02:00")));assertFalse(h.isActive(time("2026-12-19T22:00")));
        assertEquals(time("2026-12-25T22:00"),h.nextActive(time("2026-12-19T06:00")));
    }
    @Test public void sameTimesMeanWholeSelectedDay(){
        ActiveHours h=new ActiveHours(true,360,360,1<<4,NZ);assertTrue(h.isActive(time("2026-12-18T00:00")));assertFalse(h.isActive(time("2026-12-19T00:00")));
    }
    @Test public void unrestrictedUsesElapsedTime(){ActiveHours h=new ActiveHours(false,0,0,0,NZ);long now=time("2026-12-18T22:00");assertEquals(now+mins(60),h.advance(now,mins(60)));}
    @Test public void daylightSavingUsesRealElapsedActiveTime(){
        // Spring-forward day in NZ: 1 am to 4 am contains two real hours.
        ActiveHours h=new ActiveHours(true,60,240,127,NZ);long now=time("2026-09-27T01:00");
        assertEquals(time("2026-09-27T03:30"),h.advance(now,mins(90)));
        assertEquals(time("2026-09-28T01:30"),h.advance(now,mins(150)));
    }
    @Test(expected=IllegalArgumentException.class) public void noDaysReject(){new ActiveHours(true,360,1080,0,NZ);}
    @Test(expected=IllegalArgumentException.class) public void overlySparseScheduleRejects(){new ActiveHours(true,0,1,1,NZ).advance(time("2026-12-18T00:00"),mins(1000));}
}
