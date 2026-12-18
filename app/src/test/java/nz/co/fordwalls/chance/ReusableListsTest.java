package nz.co.fordwalls.chance;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
public class ReusableListsTest {
    @Test public void namedWeightedWheelLoadsIntoPickerAndPlainTools(){
        ReusableLists.Source s=ReusableLists.wheel("Snacks","Popcorn | 30\nIce | 3\nEmpty | 0");
        assertEquals(Picker.WEIGHTED,s.mode);assertEquals(30,s.items.get(0).weight,0.0);assertEquals(3,s.items.get(1).weight,0.0);
        assertEquals("Popcorn\nIce\nEmpty",s.plain(500));assertEquals("Popcorn | 30\nIce | 3\nEmpty | 0",s.wheel());
    }
    @Test public void teamListCanBecomeWheelPickerOrCollection(){
        ReusableLists.Source s=ReusableLists.plain("Team","Ada\nBen");
        assertEquals(Picker.EQUAL,s.mode);assertEquals("Ada\nBen",s.wheel());assertEquals(2,s.collection().size());
    }
    @Test public void collectionImportUsesConfiguredSupplyAsIndependentCopy(){
        List<WheelModel.Item> inventory=Arrays.asList(new WheelModel.Item("Blue",3,1,1),new WheelModel.Item("Red",2,2));
        ReusableLists.Source s=ReusableLists.collection("Toys",inventory);
        assertEquals(Picker.STOCK,s.mode);assertEquals("Blue | 3\nRed | 2",s.wheel());
        List<WheelModel.Item> imported=s.collection();assertEquals(3,imported.get(0).available(true));assertEquals(0,imported.get(0).owned);
        Picker.Result picked=Picker.draw(s.items,1,Picker.STOCK,true,new Random(1));assertEquals(4,Picker.stockTotal(picked.items));assertEquals(5,Picker.stockTotal(s.items));assertEquals(1,inventory.get(0).owned);
    }
    @Test public void pickerStockCopiesRemainingWeightAndInitialRestock(){
        ReusableLists.Source s=new ReusableLists.Source("Snacks","Picker",Picker.STOCK,Arrays.asList(new Picker.Item("A",1,2,5),new Picker.Item("B",1,0,3)));
        assertEquals("A | 2\nB | 0",s.wheel());assertEquals(5,s.collection().get(0).total);
    }
    @Test(expected=IllegalArgumentException.class) public void noSilentTruncationForLargeLists(){
        List<Picker.Item> items=new ArrayList<>();for(int i=0;i<101;i++)items.add(new Picker.Item("item "+i));new ReusableLists.Source("Large","Picker",Picker.EQUAL,items).wheel();
    }
}
