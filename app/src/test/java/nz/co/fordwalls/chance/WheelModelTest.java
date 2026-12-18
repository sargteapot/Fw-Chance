package nz.co.fordwalls.chance;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
public class WheelModelTest {
    @Test public void weightedRegularWheel(){
        WheelModel.Options o=WheelModel.regular("Blue | 3\nRed | 1\nGreen | 0");
        assertEquals(Arrays.asList("Blue","Red"),o.names);
        assertEquals(Arrays.asList(3.0,1.0),o.weights);
        Random r=new Random(24);int blue=0;
        for(int i=0;i<10000;i++)if(o.winner(r)==0)blue++;
        assertTrue(blue>7300&&blue<7700);
    }
    @Test public void quantityWeightsAreComplementary(){
        List<WheelModel.Item> items=Arrays.asList(new WheelModel.Item("Blue",3,3),new WheelModel.Item("Green",2,0),new WheelModel.Item("Red",1,1));
        assertEquals(Arrays.asList("Green"),WheelModel.collection(items,true).names);
        assertEquals(Arrays.asList("Blue","Red"),WheelModel.collection(items,false).names);
        assertEquals(Arrays.asList(3.0,1.0),WheelModel.collection(items,false).weights);
        items.set(0,items.get(0).move(false));
        assertEquals(Arrays.asList("Blue","Green"),WheelModel.collection(items,true).names);
        assertEquals(Arrays.asList(1.0,2.0),WheelModel.collection(items,true).weights);
        assertEquals(Arrays.asList(2.0,1.0),WheelModel.collection(items,false).weights);
    }
    @Test public void winningAnItemMovesItToRemoveWheel(){
        WheelModel.Item green=new WheelModel.Item("Green",1,0).move(true);
        assertEquals(0,green.available(true));assertEquals(1,green.available(false));
        green=green.move(false);assertEquals(1,green.available(true));assertEquals(0,green.available(false));
    }
    @Test public void thousandsOfSpinsNeverEscapeFiniteStock(){
        ArrayList<WheelModel.Item> items=new ArrayList<>(Arrays.asList(new WheelModel.Item("Blue",3,0),new WheelModel.Item("Red",7,3),new WheelModel.Item("Green",1,1)));
        Random rng=new Random(13);
        for(int i=0;i<10000;i++){
            boolean add=rng.nextBoolean();WheelModel.Options o=WheelModel.collection(items,add);
            if(!o.ready())continue;int index=o.indices.get(o.winner(rng));items.set(index,items.get(index).move(add));
            for(WheelModel.Item item:items){assertTrue(item.owned>=0&&item.owned<=item.total);assertEquals(item.total,item.available(true)+item.available(false));}
        }
    }
    @Test public void uniformWheelSelectionAllowsRepeatsAndEmpty(){
        Random r=new Random(4);List<String> choices=Arrays.asList("A","B","C","D");String prev="";int repeats=0;Set<String> seen=new HashSet<>();
        for(int i=0;i<1000;i++){String selected=WheelModel.choose(choices,r);seen.add(selected);if(selected.equals(prev))repeats++;prev=selected;}
        assertEquals(4,seen.size());assertTrue(repeats>100);assertNull(WheelModel.choose(Collections.emptyList(),r));
    }
    @Test public void boundedSpinCount(){
        Random r=new Random(3);Set<Integer> seen=new HashSet<>();
        for(int i=0;i<1000;i++){int n=WheelModel.roundCount(2,15,4,3,true,r);assertTrue(n>=2&&n<=3);seen.add(n);}
        assertEquals(new HashSet<>(Arrays.asList(2,3)),seen);
        assertEquals(2,WheelModel.roundCount(5,10,2,100,true,r));
        assertEquals(2,WheelModel.roundCount(5,10,100,2,true,r));
        assertEquals(0,WheelModel.roundCount(5,10,100,2,false,r));
        assertEquals(0,WheelModel.roundCount(1,2,0,100,true,r));
        assertEquals(0,WheelModel.roundCount(1,2,100,0,true,r));
        assertEquals(5,WheelModel.roundCount(5,5,100,100,true,r));
    }
    @Test(expected=IllegalArgumentException.class) public void cannotOverAdd(){new WheelModel.Item("Blue",3,3).move(true);}
    @Test(expected=IllegalArgumentException.class) public void cannotOverRemove(){new WheelModel.Item("Blue",3,0).move(false);}
    @Test public void emptyOptionsAreIneligible(){assertFalse(WheelModel.collection(Arrays.asList(new WheelModel.Item("Blue",3,3)),true).ready());assertFalse(WheelModel.regular("Blue | 0").ready());}
    @Test public void removedOptionsKeepGeometryButCannotWin(){
        Set<Integer> removed=new HashSet<>(Arrays.asList(0,2));WheelModel.Options o=WheelModel.regular("Blue | 3\nRed | 1\nGreen | 2",removed);
        assertEquals(Arrays.asList("Blue","Red","Green"),o.displayNames);assertEquals(Arrays.asList(3.0,1.0,2.0),o.displayWeights);
        assertEquals(Arrays.asList(false,true,false),o.selectable);assertEquals(Arrays.asList("Red"),o.names);
        for(int i=0;i<50;i++)assertEquals(0,o.winner(new Random(i)));
        assertEquals(150.0,o.winnerRotation(0),0.00001);assertEquals("0,2",WheelModel.encodeRemoved(removed));assertEquals(removed,WheelModel.decodeRemoved("0,2"));
        WheelModel.Options restored=WheelModel.regular("Blue | 3\nRed | 1\nGreen | 2",Collections.emptySet());assertEquals(Arrays.asList(3.0,1.0,2.0),restored.weights);
    }
    @Test public void greyZeroAndDepletedStockStayVisible(){
        WheelModel.Options regular=WheelModel.regular("Blue | 1\nRed | 0");assertEquals(Arrays.asList(true,false),regular.selectable);assertEquals(1,regular.inactive());
        ArrayList<WheelModel.Item> items=new ArrayList<>(Arrays.asList(new WheelModel.Item("Blue",3,3),new WheelModel.Item("Green",1,0)));
        WheelModel.Options add=WheelModel.collection(items,true);assertEquals(Arrays.asList("Blue","Green"),add.displayNames);assertEquals(Arrays.asList(false,true),add.selectable);
        items.set(0,items.get(0).move(false));assertEquals(Arrays.asList(true,true),WheelModel.collection(items,true).selectable);
    }
    @Test public void fullyRemovedWheelRemainsVisibleButCannotSpin(){
        WheelModel.Options o=WheelModel.regular("One\nTwo",new HashSet<>(Arrays.asList(0,1)));
        assertFalse(o.ready());assertEquals(2,o.inactive());assertEquals(Arrays.asList(false,false),o.selectable);
    }
}
