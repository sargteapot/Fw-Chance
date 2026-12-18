package nz.co.fordwalls.chance;

import java.util.*;
import org.json.*;
import org.junit.Test;
import static org.junit.Assert.*;

/** Exercise the shared saved record across reloads, exactly as the two saved wheels do. */
public class CollectionStockTest {
    private JSONArray initial(long total,long owned) {
        JSONObject r=new JSONObject();
        TimerStore.put(r,"id","strings");TimerStore.put(r,"name","Strings");
        TimerStore.put(r,"collection",true);
        JSONObject oldItem=new JSONObject();TimerStore.put(oldItem,"name","Yellow");TimerStore.put(oldItem,"total",total);TimerStore.put(oldItem,"owned",owned);
        TimerStore.put(r,"items",new JSONArray().put(oldItem));return new JSONArray().put(r);
    }
    private JSONArray reload(JSONArray a) throws Exception {return new JSONArray(a.toString());}
    private WheelStore.Choice side(JSONArray a,boolean add){return WheelStore.choice(a,add?"strings:add":"strings:remove");}
    private WheelModel.Item item(JSONArray a){return WheelStore.items(WheelStore.find(a,"strings")).get(0);}
    @Test public void legacyStockReturnsToAddAndIsSelectableAgainAfterReload() throws Exception {
        JSONArray a=initial(1,0);assertTrue(side(a,false).returnToStock());
        WheelStore.spin(side(a,true),new Random(1));a=reload(a);
        assertFalse(side(a,true).options().ready());assertTrue(side(a,true).options().displayNames.isEmpty());assertTrue(side(a,false).options().ready());
        WheelStore.Spin removed=WheelStore.spin(side(a,false),new Random(2));assertTrue(removed.result.contains("Returned to Add stock"));a=reload(a);
        assertFalse(side(a,false).options().ready());assertTrue(side(a,false).options().displayNames.isEmpty());assertTrue(side(a,true).options().ready());
        assertEquals(Arrays.asList("Yellow"),side(a,true).options().names);
        assertEquals(1,side(a,true).availableSpins());
        WheelStore.spin(side(a,true),new Random(3));a=reload(a);
        assertEquals(1,item(a).owned);assertEquals(0,item(a).used);
    }
    @Test public void removalCanConsumeCopiesAndRestorationPreservesOwned() throws Exception {
        JSONArray a=initial(3,2);TimerStore.put(WheelStore.find(a,"strings"),"returnToStock",false);
        WheelStore.Spin result=WheelStore.spin(side(a,false),new Random(1));assertTrue(result.result.contains("Used up"));a=reload(a);
        assertEquals(1,item(a).owned);assertEquals(1,item(a).used);assertEquals(1,item(a).available(true));
        assertEquals(Arrays.asList(1.0),side(a,true).options().weights);assertEquals(Arrays.asList(1.0),side(a,false).options().weights);
        WheelStore.spin(side(a,true),new Random(2));a=reload(a);assertFalse(side(a,true).options().ready());
        assertEquals(2,item(a).owned);assertEquals(1,item(a).used);
        TimerStore.put(WheelStore.find(a,"strings"),"returnToStock",true);
        WheelStore.spin(side(a,false),new Random(3));a=reload(a);
        assertEquals(1,item(a).owned);assertEquals(1,item(a).available(true));assertEquals(1,item(a).used);
        JSONObject record=WheelStore.find(a,"strings");TimerStore.put(record,"items",WheelStore.itemsJson(WheelModel.restoreUsed(WheelStore.items(record))));a=reload(a);
        assertEquals(1,item(a).owned);assertEquals(2,item(a).available(true));assertEquals(0,item(a).used);
        assertEquals(Arrays.asList(2.0),side(a,true).options().weights);
    }
    @Test public void alarmSelectionUsesReturnedStockAndDoesNotAutoStopLinkedCollections() throws Exception {
        JSONArray a=initial(1,1);JSONArray selected=new JSONArray().put(WheelAlarmChoice.id("strings",WheelAlarmChoice.BOTH));
        WheelStore.Choice w=WheelStore.chooseAlarm(a,selected,new Random(1));assertFalse(w.add);
        WheelStore.spin(w,new Random(1));a=reload(a);
        w=WheelStore.chooseAlarm(a,selected,new Random(1));assertTrue(w.add);
        WheelStore.spin(w,new Random(1));
        TimerStore.put(WheelStore.find(a,"strings"),"returnToStock",false);
        WheelStore.spin(side(a,false),new Random(1));a=reload(a);
        assertTrue(side(a,true).options().displayNames.isEmpty());assertEquals(Arrays.asList("Yellow"),side(a,false).options().displayNames);assertEquals(Arrays.asList(false),side(a,false).options().selectable);assertNull(WheelStore.chooseAlarm(a,selected,new Random(1)));assertFalse(WheelStore.allSelectedFiniteExhausted(a,selected));
    }
    @Test public void mixedReturnAndConsumeNeverExceedTotal() {
        Random rng=new Random(17);
        WheelModel.Item i=new WheelModel.Item("Blue",20,0);
        for(int j=0;j<10000;j++){
            boolean add=rng.nextBoolean();if(i.available(add)>0)i=i.move(add,rng.nextBoolean());if(rng.nextInt(20)==0)i=i.restoreUsed();
            assertEquals(i.total,i.owned+i.used+i.available(true));assertTrue(i.available(true)>=0&&i.owned>=0&&i.used>=0);
        }
    }
}
