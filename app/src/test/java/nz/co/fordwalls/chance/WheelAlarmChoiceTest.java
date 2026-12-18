package nz.co.fordwalls.chance;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
public class WheelAlarmChoiceTest {
    static final String ID="collection";
    static Set<String> ids(String... v){return new HashSet<>(Arrays.asList(v));}
    @Test public void explicitAndLegacyPairBothResolveToCombined(){
        assertEquals(WheelAlarmChoice.BOTH,WheelAlarmChoice.mode(ID,ids(ID+":both")));
        assertEquals(WheelAlarmChoice.BOTH,WheelAlarmChoice.mode(ID,ids(ID+":add",ID+":remove")));
        assertEquals(WheelAlarmChoice.BOTH,WheelAlarmChoice.mode(ID,ids(ID+":both",ID+":add",ID+":remove")));
    }
    @Test public void deliberateSingleDirectionPreserved(){
        assertEquals(WheelAlarmChoice.ADD,WheelAlarmChoice.mode(ID,ids(ID+":add")));
        assertEquals(WheelAlarmChoice.REMOVE,WheelAlarmChoice.mode(ID,ids(ID+":remove")));
        assertEquals(WheelAlarmChoice.OFF,WheelAlarmChoice.mode(ID,ids("unrelated:both")));
        assertTrue(WheelAlarmChoice.eligibleDirections(WheelAlarmChoice.ADD,null,"remove").isEmpty());
        assertTrue(WheelAlarmChoice.eligibleDirections(WheelAlarmChoice.REMOVE,"add",null).isEmpty());
    }
    @Test public void exhaustedAddAlwaysFallsBackToRemove(){
        List<String> directions=WheelAlarmChoice.eligibleDirections(WheelAlarmChoice.BOTH,null,"remove");
        for(int i=0;i<100;i++)assertEquals("remove",WheelAlarmChoice.choose(Collections.singletonList(directions),new Random(i)));
    }
    @Test public void exhaustedRemoveAlwaysFallsBackToAdd(){
        List<String> directions=WheelAlarmChoice.eligibleDirections(WheelAlarmChoice.BOTH,"add",null);
        for(int i=0;i<100;i++)assertEquals("add",WheelAlarmChoice.choose(Collections.singletonList(directions),new Random(i)));
    }
    @Test public void equalChanceWhenBothDirectionsAvailable(){
        Random r=new Random(42);List<String> directions=WheelAlarmChoice.eligibleDirections(WheelAlarmChoice.BOTH,"add","remove");
        int adds=0;for(int i=0;i<10000;i++)if("add".equals(WheelAlarmChoice.choose(Collections.singletonList(directions),r)))adds++;
        assertTrue(adds>4800&&adds<5200);
    }
    @Test public void combinedCollectionCountsAsOneLogicalWheel(){
        Random r=new Random(94);List<List<String>> groups=Arrays.asList(Arrays.asList("add","remove"),Collections.singletonList("other"),Collections.emptyList());
        int other=0;for(int i=0;i<10000;i++)if("other".equals(WheelAlarmChoice.choose(groups,r)))other++;
        assertTrue(other>4800&&other<5200);assertNull(WheelAlarmChoice.choose(Collections.singletonList(Collections.emptyList()),r));
    }
    @Test public void repeatedAlarmSelectionsRemainWithinInventory(){
        Random r=new Random(29);List<WheelModel.Item> items=new ArrayList<>(Arrays.asList(new WheelModel.Item("Blue",3,0),new WheelModel.Item("White",1,0)));
        int adds=0,removes=0;
        for(int i=0;i<10000;i++){
            WheelModel.Options add=WheelModel.collection(items,true),remove=WheelModel.collection(items,false);
            List<Boolean> options=WheelAlarmChoice.eligibleDirections(WheelAlarmChoice.BOTH,add.ready()?Boolean.TRUE:null,remove.ready()?Boolean.FALSE:null);
            Boolean direction=WheelAlarmChoice.choose(Collections.singletonList(options),r);assertNotNull(direction);
            WheelModel.Options o=direction?add:remove;int index=o.indices.get(o.winner(r));items.set(index,items.get(index).move(direction));
            if(direction)adds++;else removes++;for(WheelModel.Item item:items)assertTrue(item.owned>=0&&item.owned<=item.total);
        }
        assertTrue(adds>4900&&removes>4900);
    }
}
