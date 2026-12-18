package nz.co.fordwalls.chance;
import org.junit.Test;
import static org.junit.Assert.*;
public class AlarmPolicyTest {
 @Test public void normalAndStrictTimers(){assertEquals(120,AlarmPolicy.duration(false,true,120));assertEquals(-1,AlarmPolicy.duration(true,true,120));assertEquals(120,AlarmPolicy.duration(true,false,120));}
 @Test public void elapsedDurationAndTestBound(){assertEquals(121000L,AlarmPolicy.deadline(1000,120,false));assertEquals(Long.MAX_VALUE,AlarmPolicy.deadline(1000,-1,false));assertEquals(2000L,AlarmPolicy.deadline(1000,-1,true));}
 @Test public void invalidDurationsClamped(){assertEquals(120,AlarmPolicy.seconds("bad"));assertEquals(30,AlarmPolicy.seconds("0"));assertEquals(600,AlarmPolicy.seconds("99999"));}
 @Test public void pausedHiddenNeverShowsTime(){assertEquals("Paused",AlarmPolicy.pausedStatus(true,"12m 3s"));assertEquals("Paused • 12m 3s",AlarmPolicy.pausedStatus(false,"12m 3s"));}
 @Test public void staleMutedSilentAndOffHoursEventsCannotRing(){assertTrue(AlarmPolicy.valid("new","new",false,false,true));assertFalse(AlarmPolicy.valid("new","old",false,false,true));assertFalse(AlarmPolicy.valid("new","new",true,false,true));assertFalse(AlarmPolicy.valid("new","new",false,true,true));assertFalse(AlarmPolicy.valid("new","new",false,false,false));assertFalse(AlarmPolicy.valid("","",false,false,true));}
}
