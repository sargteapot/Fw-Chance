package nz.co.fordwalls.chance;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
public class AlarmToolsTest {
    @Test public void fixedRandomAndPartialCounts(){Random r=new Random(12);Set<Integer> seen=new HashSet<>();for(int i=0;i<2000;i++)seen.add(AlarmTools.count(2,5,100,r));assertEquals(new HashSet<>(Arrays.asList(2,3,4,5)),seen);assertEquals(2,AlarmTools.count(3,6,2,r));assertEquals(0,AlarmTools.count(3,6,0,r));}
    @Test public void diceTotalMatches(){Random r=new Random(13);for(int i=0;i<100;i++){String value=AlarmTools.dice(3,8,r);String[] p=value.split("\\n");int sum=0;for(String roll:p[0].substring(p[0].indexOf(": ")+2).split(", ")){int n=Integer.parseInt(roll);assertTrue(n>=1&&n<=8);sum+=n;}assertEquals("Total: "+sum,p[1]);}}
    @Test public void coinHasAllTosses(){String v=AlarmTools.coin(10,new Random(4));assertEquals(10,v.split("\\n")[0].split(", ").length);}
    @Test public void coloursAreValidHex(){String[] values=AlarmTools.colours(20,new Random(8)).split("  ");assertEquals(20,values.length);for(String v:values)assertTrue(v.matches("#[0-9A-F]{6}"));}
    @Test public void shuffleAndTeamsPreserveEveryItem(){String raw="a\nb\nc\nd\ne";String[] list=AlarmTools.list(raw,0,new Random(99)).split("\\n");assertEquals(new HashSet<>(Arrays.asList("a","b","c","d","e")),new HashSet<>(Arrays.asList(list)));String teams=AlarmTools.list(raw,2,new Random(40));String[] lines=teams.split("\\n");assertEquals(2,lines.length);assertEquals(3,lines[0].split(", ").length);assertEquals(2,lines[1].split(", ").length);}
}
