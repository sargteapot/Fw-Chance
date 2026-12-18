package nz.co.fordwalls.chance;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class CollectionEntriesTest {
    @Test public void rapidEntryAddsWithoutMutatingOriginal(){List<WheelModel.Item> list=new ArrayList<>();for(int i=0;i<100;i++){List<WheelModel.Item> next=CollectionEntries.put(list,-1,new WheelModel.Item("Item "+i,1,0));assertEquals(i,list.size());assertEquals(i+1,next.size());list=next;}assertEquals(WheelModel.MAX,list.size());}
    @Test public void pasteDefaultsAndExplicitQuantities(){List<WheelModel.Item> list=CollectionEntries.append(Collections.emptyList(),"Black string | 6 | 0\nYellow\r\nWhite | 2 | 1\n\nBlue | 5");assertEquals(4,list.size());assertEquals(6,list.get(0).total);assertEquals(1,list.get(1).total);assertEquals(0,list.get(1).owned);assertEquals(1,list.get(2).owned);assertEquals(5,list.get(3).total);assertEquals(0,list.get(3).owned);}
    @Test public void editingKeepsPosition(){List<WheelModel.Item> list=CollectionEntries.append(Collections.emptyList(),"Red\nBlue");List<WheelModel.Item> next=CollectionEntries.put(list,1,new WheelModel.Item("Blue",3,2));assertEquals(2,next.size());assertEquals("Red",next.get(0).name);assertEquals(2,next.get(1).owned);assertEquals(0,list.get(1).owned);}
    @Test public void rejectsDuplicateAndInvalidBatchAtomically(){List<WheelModel.Item> list=CollectionEntries.append(Collections.emptyList(),"red");for(String raw:Arrays.asList("green\nRED","green\nBlue | 2 | 3","green\nBlue | 0","green\nBlue | -1","green\nBlue | 2 | 1 | 0")){try{CollectionEntries.append(list,raw);fail("Expected invalid batch");}catch(IllegalArgumentException expected){assertEquals(1,list.size());assertEquals("red",list.get(0).name);}}}
    @Test public void rejectsDuplicateRename(){List<WheelModel.Item> list=CollectionEntries.append(Collections.emptyList(),"red\nblue");try{CollectionEntries.put(list,1,new WheelModel.Item("RED",1,0));fail("Expected duplicate");}catch(IllegalArgumentException expected){assertEquals("blue",list.get(1).name);}}
    @Test public void rejectsOverCapacity(){List<WheelModel.Item> list=new ArrayList<>();for(int i=0;i<WheelModel.MAX;i++)list.add(new WheelModel.Item("item "+i,1,0));try{CollectionEntries.append(list,"more");fail("Expected full collection");}catch(IllegalArgumentException expected){assertEquals(WheelModel.MAX,list.size());}}
}
