package nz.co.fordwalls.chance;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;
public class ChanceTest {
    @Test public void fixedAndInclusiveRanges(){
        assertEquals(5,Chance.integer(5,5));
        Random r=new Random(1234);Set<Long> seen=new HashSet<>();
        for(int i=0;i<1000;i++){long n=Chance.integer(-3,7,r);assertTrue(n>=-3&&n<=7);seen.add(n);}
        assertEquals(11,seen.size());
    }
    @Test public void uniqueFullRange(){
        List<Long> n=Chance.numbers(-100,100,201,true);
        assertEquals(201,new HashSet<>(n).size());assertTrue(n.contains(-100L));assertTrue(n.contains(100L));
    }
    @Test(expected=IllegalArgumentException.class) public void rejectsTooManyUnique(){Chance.numbers(1,2,3,true);}
    @Test(expected=IllegalArgumentException.class) public void rejectsReversed(){Chance.integer(9,2);}
    @Test public void trimsList(){assertEquals(Arrays.asList("apple","pear"),Chance.lines(" apple\n\n pear "));}
    @Test public void weightsChooseSingle(){assertEquals(0,Chance.weighted(Arrays.asList(5.0)));}
    @Test(expected=IllegalArgumentException.class) public void invalidWeight(){Chance.weighted(Arrays.asList(1.0,0.0));}
    @Test public void decimals(){assertEquals("-0.04",Chance.decimal(-4,2));}
}
