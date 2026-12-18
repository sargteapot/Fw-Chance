package nz.co.fordwalls.chance;
import org.junit.Test;
import java.util.Random;
import static org.junit.Assert.*;
public class RunDurationTest {
    @Test public void fixedAndRandomAreBounded(){Random r=new Random(51);assertEquals(43200000,RunDuration.draw(43200000,43200000,r));boolean varied=false;long first=RunDuration.draw(3600000,7200000,r);for(int i=0;i<2000;i++){long n=RunDuration.draw(3600000,7200000,r);assertTrue(n>=3600000&&n<=7200000&&n%1000==0);varied|=n!=first;}assertTrue(varied);}
    @Test public void cutoffIsExclusive(){assertFalse(RunDuration.expired(12000,11999));assertTrue(RunDuration.expired(12000,12000));assertTrue(RunDuration.expired(12000,15000));assertFalse(RunDuration.expired(0,15000));}
    @Test public void cutoffBeatsOffHoursOrLongInterval(){assertEquals(12000,RunDuration.wakeAt(86400000,12000,true));assertEquals(3000,RunDuration.wakeAt(3000,12000,true));}
    @Test public void existingTaskKeepsOriginalDeadline(){assertEquals(50000,RunDuration.wakeAt(50000,12000,false));assertEquals(50000,RunDuration.wakeAt(50000,0,true));}
    @Test public void manualPausePreservesBudget(){long end=RunDuration.end(10000,12000);long remaining=RunDuration.remaining(end,14000);assertEquals(8000,remaining);assertEquals(108000,RunDuration.end(100000,remaining));assertEquals(0,RunDuration.remaining(end,100000));}
    @Test(expected=IllegalArgumentException.class) public void invalidRange(){RunDuration.draw(2000,1000,new Random(0));}
}
