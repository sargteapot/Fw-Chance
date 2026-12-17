package nz.co.fordwalls.chance;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;
public class TemplatesTest {
    @Test public void fixedAndOrdinaryText(){assertEquals("Do 5 push-ups (slowly)",Templates.expand("Do (5-5) push-ups (slowly)"));}
    @Test public void rangesIndependentAndInclusive(){
        Random rng=new Random(887);Set<Integer> first=new HashSet<>(),second=new HashSet<>();
        for(int i=0;i<500;i++){
            String[] a=Templates.expand("(5-10) / (5-10)",rng).split(" / ");
            int x=Integer.parseInt(a[0]),y=Integer.parseInt(a[1]);assertTrue(x>=5&&x<=10&&y>=5&&y<=10);first.add(x);second.add(y);
        }
        assertEquals(6,first.size());assertEquals(6,second.size());
        rng=new Random(887);boolean unequal=false;for(int i=0;i<100;i++){String[] a=Templates.expand("(5-10) / (5-10)",rng).split(" / ");if(!a[0].equals(a[1]))unequal=true;}assertTrue(unequal);
    }
    @Test public void negativeAndUnicodeDashes(){assertEquals("-5, 2, 3",Templates.expand("(-5--5), (2 – 2), (3 — 3)"));}
    @Test(expected=IllegalArgumentException.class) public void reversedRejected(){Templates.validate("Do (10-5)");}
    @Test(expected=IllegalArgumentException.class) public void overflowingRejected(){Templates.validate("(0-999999999999999999999999999999)");}
    @Test public void safeLegacyFallback(){assertEquals("Do (10-5)",Templates.safeExpand("Do (10-5)"));assertEquals("6 push-ups",Templates.expand(Templates.legacyRoutine("push-ups | 6 | 6")));}
    @Test public void ordinaryParenthesesStay(){assertEquals("Read (if free), (week 5)",Templates.expand("Read (if free), (week 5)"));}
    @Test public void signedRangeSpansZero(){
        Random rng=new Random(1234);Set<Integer> seen=new HashSet<>();
        for(int i=0;i<500;i++){String result=Templates.expand("(-5-4) candies next round",rng);int n=Integer.parseInt(result.split(" ")[0]);assertTrue(n>=-5&&n<=4);seen.add(n);}
        assertEquals(10,seen.size());assertTrue(seen.contains(0));assertTrue(seen.contains(-5));assertTrue(seen.contains(4));
    }
    @Test public void allNegativeRange(){
        Random rng=new Random(83);for(int i=0;i<100;i++){int n=Integer.parseInt(Templates.expand("(-10--5)",rng));assertTrue(n>=-10&&n<=-5);}
    }
    @Test public void easySignTogglePreservesDigits(){
        assertEquals("-5",Chance.toggleSign("5"));assertEquals("5",Chance.toggleSign("-5"));assertEquals("-4.50",Chance.toggleSign("+4.50"));assertEquals("4.50",Chance.toggleSign("-4.50"));assertEquals("-",Chance.toggleSign(""));assertEquals("",Chance.toggleSign("-"));assertEquals("-0",Chance.toggleSign("0"));
    }
    @Test public void trackedAndOrdinaryRangesAreIndependent(){
        Templates.TrackedResult r=Templates.expandTracked("Add (balance:5-5), wait (3-3), remove (balance:-2--2)",0,10,0,new Random(8));
        assertEquals("Add +5, wait 3, remove -2",r.text);assertEquals(3,r.total);assertEquals(2,r.draws);assertFalse(r.blocked);
        assertTrue(Templates.hasTracked("(balance:-5-4)"));assertFalse(Templates.hasTracked("(-5-4)"));
    }
    @Test public void sequentialRangesNeverLeaveLimit(){
        Templates.TrackedResult r=Templates.expandTracked("(balance:5-5) (balance:5-5) (balance:5-5) (balance:-3--3)",0,10,0,new Random(1));
        assertEquals("+5 +5 0 -3",r.text);assertEquals(7,r.total);assertEquals(4,r.draws);assertTrue(r.blocked);
    }
    @Test public void independentRangesNeverAlterTotal(){
        Templates.TrackedResult r=Templates.expandTracked("Wait (5-5)",0,10,3,new Random(8));assertEquals("Wait 5",r.text);assertEquals(3,r.total);assertEquals(0,r.draws);
    }
}
