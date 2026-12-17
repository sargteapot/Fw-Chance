package nz.co.fordwalls.chance;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class PickerTest {
    private List<Picker.Item> example(){return Arrays.asList(new Picker.Item("popcorn",30,30,30),new Picker.Item("ice",3,3,3));}
    @Test public void weightedChanceMatchesThirtyToThree(){
        List<Picker.Item> items=example();assertEquals(30.0/33,Picker.probability(items.get(0),items,Picker.WEIGHTED),1e-12);
        assertEquals(3.0/33,Picker.probability(items.get(1),items,Picker.WEIGHTED),1e-12);
        Random rng=new Random(10);int popcorn=0;
        for(int n=0;n<100;n++)for(String v:Picker.draw(items,100,Picker.WEIGHTED,false,rng).labels)if(v.equals("popcorn"))popcorn++;
        assertTrue(popcorn>=8950&&popcorn<=9250);
        assertEquals(30,items.get(0).stock);assertEquals(3,items.get(1).stock);
    }
    @Test public void uniqueWeightedSelectionUsesDistinctRows(){
        Picker.Result r=Picker.draw(example(),2,Picker.WEIGHTED,true,new Random(1));assertEquals(2,new HashSet<>(r.labels).size());
    }
    @Test public void weightedRepeatDoesNotConsumeStock(){
        List<Picker.Item> items=example();Picker.Result r=Picker.draw(items,500,Picker.WEIGHTED,false,new Random(2));
        assertEquals(500,r.labels.size());assertEquals(33,Picker.stockTotal(r.items));assertEquals(30,r.items.get(0).weight,0);
    }
    @Test public void stockSamplingIsExactAndDepletes(){
        List<Picker.Item> items=example();Picker.Result r=Picker.draw(items,33,Picker.STOCK,true,new Random(3));
        assertEquals(30,Collections.frequency(r.labels,"popcorn"));assertEquals(3,Collections.frequency(r.labels,"ice"));
        assertEquals(0,Picker.stockTotal(r.items));assertEquals(33,Picker.stockTotal(items));
        assertEquals(30,r.items.get(0).reset().stock);assertEquals(3,r.items.get(1).reset().stock);
    }
    @Test public void stockDrawsNeverPickExhaustedItem(){
        List<Picker.Item> items=Arrays.asList(new Picker.Item("popcorn",1,0,30),new Picker.Item("ice",99,3,3));
        Picker.Result r=Picker.draw(items,2,Picker.STOCK,false,new Random(4));assertEquals(Arrays.asList("ice","ice"),r.labels);
        assertEquals(1,r.items.get(1).stock);assertEquals(1,Picker.stockTotal(r.items));
    }
    @Test public void stockChanceUsesStockNotWeight(){
        List<Picker.Item> items=Arrays.asList(new Picker.Item("a",1,9,10),new Picker.Item("b",99,1,10));
        assertEquals(.9,Picker.probability(items.get(0),items,Picker.STOCK),1e-12);
        assertEquals(.01,Picker.probability(items.get(0),items,Picker.WEIGHTED),1e-12);
    }
    @Test public void stockPartialBatchThenNextBatch(){
        Picker.Result r=Picker.draw(example(),17,Picker.STOCK,false,new Random(5));
        Picker.Result s=Picker.draw(r.items,16,Picker.STOCK,false,new Random(6));
        ArrayList<String> both=new ArrayList<>(r.labels);both.addAll(s.labels);
        assertEquals(30,Collections.frequency(both,"popcorn"));assertEquals(3,Collections.frequency(both,"ice"));assertEquals(0,Picker.stockTotal(s.items));
    }
    @Test(expected=IllegalArgumentException.class) public void rejectsOverdraw(){Picker.draw(example(),34,Picker.STOCK,false,new Random(1));}
    @Test(expected=IllegalArgumentException.class) public void rejectsTooManyUnique(){Picker.draw(example(),3,Picker.WEIGHTED,true,new Random(1));}
    @Test public void zeroWeightExcludedButEqualModeStillIncludes(){
        List<Picker.Item> items=Arrays.asList(new Picker.Item("a",0,1,1),new Picker.Item("b",3,1,1));
        assertEquals(0,Collections.frequency(Picker.draw(items,25,Picker.WEIGHTED,false,new Random(1)).labels,"a"));
        assertEquals(2,new HashSet<>(Picker.draw(items,2,Picker.EQUAL,true,new Random(1)).labels).size());
    }
    @Test(expected=IllegalArgumentException.class) public void allZeroWeightsRejected(){Picker.draw(Arrays.asList(new Picker.Item("a",0,1,1)),1,Picker.WEIGHTED,false,new Random(1));}
    @Test public void hugeInventoryDoesNotExpandIntoIndividualList(){Picker.Result r=Picker.draw(Arrays.asList(new Picker.Item("a",1,1000000000,1000000000)),500,Picker.STOCK,false,new Random(1));assertEquals(999999500L,r.items.get(0).stock);}
    @Test public void decimalsAndPlainLegacyLabels(){Picker.Item i=new Picker.Item("A | B");assertEquals("A | B",i.label);assertEquals(1,i.weight,0);assertEquals(1,i.stock);assertEquals(2.5,Picker.weight("2.5"),0);assertEquals(0,Picker.stock("0"));}
    @Test(expected=IllegalArgumentException.class) public void fractionalStockRejected(){Picker.stock("2.5");}
    @Test(expected=IllegalArgumentException.class) public void negativeWeightRejected(){Picker.weight("-1");}
    @Test(expected=IllegalArgumentException.class) public void stockBeyondBaselineRejected(){new Picker.Item("a",1,2,1);}
    @Test public void wheelThirtyToThreeUsesTheSameRatio(){
        List<Double> weights=Arrays.asList(30.0,3.0);Random rng=new Random(50);int first=0;
        for(int i=0;i<10000;i++)if(Chance.weighted(weights,rng)==0)first++;
        assertTrue(first>=8950&&first<=9250);
    }
}
