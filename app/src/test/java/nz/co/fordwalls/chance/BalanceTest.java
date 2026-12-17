package nz.co.fordwalls.chance;

import org.junit.Test;
import java.util.Random;
import static org.junit.Assert.*;

public class BalanceTest {
    @Test public void atMinimumMustGain(){
        Random r=new Random(1);for(int i=0;i<100;i++){Balance.Draw d=Balance.next(0,10,0,-5,5,r);assertTrue(d.change>=1&&d.change<=5);assertEquals(d.change,d.total);}
    }
    @Test public void atMaximumMustLose(){
        Random r=new Random(2);for(int i=0;i<100;i++){Balance.Draw d=Balance.next(0,10,10,-5,5,r);assertTrue(d.change>=-5&&d.change<=-1);assertEquals(10+d.change,d.total);}
    }
    @Test public void nearUpperClipsWithoutExceedingChangeLimit(){
        Random r=new Random(3);for(int i=0;i<100;i++){Balance.Draw d=Balance.next(0,10,8,-5,9,r);assertTrue(d.change>=-5&&d.change<=2);assertTrue(d.total>=3&&d.total<=10);}
    }
    @Test public void repeatedRoundsStayWithinRange(){
        Random r=new Random(4);long total=0;
        for(int i=0;i<10000;i++){Balance.Draw d=Balance.next(0,10,total,-20,20,r);assertTrue(d.total>=0&&d.total<=10);assertEquals(total+d.change,d.total);if(total==0)assertTrue(d.change>0);if(total==10)assertTrue(d.change<0);total=d.total;}
    }
    @Test public void negativeTotalLimits(){
        Random r=new Random(5);long total=-15;for(int i=0;i<500;i++){Balance.Draw d=Balance.next(-20,-10,total,-4,5,r);assertTrue(d.total>=-20&&d.total<=-10);total=d.total;}
    }
    @Test public void scaledDecimalsRemainExact(){
        Balance.Draw d=Balance.next(0,10,0,-2,2,new Random(6));assertTrue(d.total==1||d.total==2);assertEquals("+0.1",Balance.signed(1,1));
    }
    @Test public void oneWayRangesNeverExceedCapacity(){
        Balance.Draw d=Balance.next(0,10,9,1,5,new Random(7));assertEquals(1,d.change);assertEquals(10,d.total);assertFalse(d.blocked);
        d=Balance.next(0,10,10,1,5,new Random(7));assertEquals(0,d.change);assertEquals(10,d.total);assertTrue(d.blocked);
        d=Balance.next(0,10,0,-5,-1,new Random(7));assertEquals(0,d.total);assertTrue(d.blocked);
        d=Balance.next(0,10,9,2,5,new Random(7));assertEquals(9,d.total);assertTrue(d.blocked);
    }
    @Test public void zeroInsideRangeIsLegal(){Balance.Draw d=Balance.next(0,10,5,0,0);assertFalse(d.blocked);assertEquals(5,d.total);}
    @Test(expected=IllegalArgumentException.class) public void rejectsReversedChanges(){Balance.validateChange(5,-5);}
    @Test(expected=IllegalArgumentException.class) public void rejectsOutOfRangeStartingBalance(){Balance.validateTotal(0,10,11);}
    @Test(expected=IllegalArgumentException.class) public void rejectsEqualLimits(){Balance.validateTotal(5,5,5);}
}
