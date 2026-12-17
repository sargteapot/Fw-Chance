package nz.co.fordwalls.chance;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.Random;

public class QuotaTest {
    @Test public void positiveDrawsAlwaysFit(){
        for(int seed=0;seed<200;seed++){
            Random rng=new Random(seed);long used=0;int n=0;
            while(Quota.canDraw(100,used,5,10,false,true)){
                Quota.Draw d=Quota.next(100,used,5,10,false,true,rng);
                assertTrue(d.change>0&&d.change<=10);
                if(d.change<5)assertEquals(100,d.used);
                used=d.used;assertTrue(used<=100);assertTrue(++n<=20);
            }
            assertEquals(100,used);
        }
    }
    @Test public void lastThreeAreAllowed(){Quota.Draw d=Quota.next(100,97,5,10,false,true);assertEquals(3,d.change);assertEquals(100,d.used);assertTrue(d.partial);}
    @Test public void strictMinimumStopsEarly(){Quota.Draw d=Quota.next(100,97,5,10,false,false);assertTrue(d.blocked);assertEquals(97,d.used);assertFalse(Quota.canDraw(100,97,5,10,false,false));}
    @Test public void clippedUpperStillRandom(){Random rng=new Random(1);for(int i=0;i<100;i++){Quota.Draw d=Quota.next(100,92,5,10,false,true,rng);assertTrue(d.change>=5&&d.change<=8);assertFalse(d.partial);}}
    @Test public void noDrawAtExhaustionWithoutRefill(){assertTrue(Quota.next(100,100,-5,10,false,true).blocked);}
    @Test public void negativeDoesNotRefillOneWayQuota(){Quota.Draw d=Quota.next(100,50,-5,-5,false,true);assertEquals(-5,d.change);assertEquals(50,d.used);}
    @Test public void negativeReturnsItemsWhenEnabled(){Quota.Draw d=Quota.next(100,50,-5,-5,true,true);assertEquals(-5,d.change);assertEquals(45,d.used);}
    @Test public void refillAtMaximumMakesNegativeMandatory(){Random rng=new Random(2);for(int i=0;i<100;i++){Quota.Draw d=Quota.next(100,100,-5,10,true,true,rng);assertTrue(d.change>=-5&&d.change<=-1);assertEquals(100+d.change,d.used);}}
    @Test public void refillAtZeroMakesPositiveMandatory(){Random rng=new Random(3);for(int i=0;i<100;i++){Quota.Draw d=Quota.next(100,0,-5,10,true,true,rng);assertTrue(d.change>=1&&d.change<=10);}}
    @Test public void refillCannotReturnMoreThanUsed(){Quota.Draw d=Quota.next(100,2,-10,-5,true,true);assertEquals(-2,d.change);assertEquals(0,d.used);assertTrue(d.partial);}
    @Test public void strictReturnCannotOverdraw(){assertTrue(Quota.next(100,2,-10,-5,true,false).blocked);}
    @Test public void refillableRemainsBoundedAcrossManyDraws(){Random rng=new Random(9);long used=0;for(int i=0;i<10000;i++){Quota.Draw d=Quota.next(100,used,-10,10,true,true,rng);assertEquals(used+d.change,d.used);assertTrue(d.used>=0&&d.used<=100);used=d.used;}}
    @Test(expected=IllegalArgumentException.class) public void invalidUsedRejected(){Quota.validate(100,101);}
    @Test(expected=IllegalArgumentException.class) public void invalidMaxRejected(){Quota.validate(0,0);}
    @Test public void markedRangesShareQuotaInOrder(){
        Templates.BoundedResult r=Templates.expandBounded("Take (quota:5-10); wait (2-2); return (quota:-2--2); take (quota:5-10)",false,0,0,0,true,100,97,true,true,new Random(1));
        assertEquals("Take 3; wait 2; return -2; take 2",r.text);assertEquals(100,r.used);assertEquals(3,r.quotaDraws);assertTrue(r.partial);
    }
    @Test public void separateMarkedBalanceAndQuota(){
        Templates.BoundedResult r=Templates.expandBounded("(balance:-2--2) (quota:5-5) (3-3)",true,0,10,5,true,100,10,false,true,new Random(1));
        assertEquals("-2 5 3",r.text);assertEquals(3,r.balance);assertEquals(15,r.used);
        assertTrue(Templates.hasQuota("(quota:5-10)"));assertFalse(Templates.hasTracked("(quota:5-10)"));
    }
    @Test public void checkMultipleQuotaRangesForAvailableDraw(){
        assertTrue(Templates.quotaCanDraw("Take (quota:5-10); return (quota:-5--1)",100,100,true,true));
        assertFalse(Templates.quotaCanDraw("Take (quota:5-10)",100,97,false,false));
    }
}
