package nz.co.fordwalls.chance;
import java.util.*;
import org.json.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class SpecificWheelTest {
    private JSONObject regular(String id,String name,boolean finite){
        JSONObject r=new JSONObject();TimerStore.put(r,"id",id);TimerStore.put(r,"name",name);TimerStore.put(r,"entries","Red\nBlue");TimerStore.put(r,"removeWinner",finite);return r;
    }
    private JSONObject linked(long total,long owned){
        JSONObject r=new JSONObject();TimerStore.put(r,"id","collection");TimerStore.put(r,"name","Strings");TimerStore.put(r,"collection",true);
        TimerStore.put(r,"items",WheelStore.itemsJson(Arrays.asList(new WheelModel.Item("Yellow",total,owned))));return r;
    }
    @Test public void targetsIncludeOrdinaryWheelsAndAllLinkedModesEvenWhenEmpty(){
        JSONArray records=new JSONArray().put(regular("candy","Candy",false)).put(linked(2,0));
        List<WheelStore.AlarmTarget> targets=WheelStore.alarmTargets(records);
        assertEquals(4,targets.size());assertEquals("candy",targets.get(0).id);assertEquals("collection:add",targets.get(1).id);assertEquals("collection:remove",targets.get(2).id);assertEquals("collection:both",targets.get(3).id);
    }
    @Test public void pinnedWheelNeverChoosesAnotherAndSurvivesSavedData() throws Exception {
        JSONArray records=new JSONArray().put(regular("candy","Candy",false)).put(regular("exercise","Exercise",false)).put(linked(3,1));
        JSONObject timer=new JSONObject();TimerStore.put(timer,"wheelMode",true);TimerStore.put(timer,"wheelSpecific",true);TimerStore.put(timer,"wheels",WheelStore.specificSelection(records,"exercise"));
        timer=new JSONObject(timer.toString());assertTrue(timer.optBoolean("wheelSpecific"));assertEquals(1,timer.optJSONArray("wheels").length());assertEquals("exercise",WheelStore.singleTargetId(records,timer.optJSONArray("wheels")));
        for(int i=0;i<1000;i++)assertEquals("exercise",WheelStore.chooseAlarm(records,timer.optJSONArray("wheels"),new Random(i)).id);
    }
    @Test public void pinnedEmptyDirectionNeverFallsBackToAnotherWheel(){
        JSONArray records=new JSONArray().put(regular("candy","Candy",false)).put(linked(2,0));
        JSONArray selected=WheelStore.specificSelection(records,"collection:remove");
        assertNull(WheelStore.chooseAlarm(records,selected,new Random(1)));assertFalse(WheelStore.allSelectedFiniteExhausted(records,selected));
        assertEquals("collection:add",WheelStore.chooseAlarm(records,WheelStore.specificSelection(records,"collection:both"),new Random(1)).id);
        WheelStore.spin(WheelStore.choice(records,"collection:add"),new Random(2));
        assertEquals("collection:remove",WheelStore.chooseAlarm(records,selected,new Random(3)).id);
    }
    @Test public void pinnedFiniteWheelStopsAfterExhaustionDespiteOtherReadyWheels(){
        JSONArray records=new JSONArray().put(regular("candy","Candy",true)).put(regular("exercise","Exercise",false));
        JSONArray selected=WheelStore.specificSelection(records,"candy");
        WheelStore.spin(WheelStore.choice(records,"candy"),new Random(1));WheelStore.spin(WheelStore.choice(records,"candy"),new Random(2));
        JSONObject timer=new JSONObject();TimerStore.put(timer,"wheelMode",true);TimerStore.put(timer,"wheelSpecific",true);TimerStore.put(timer,"wheels",selected);
        assertNull(WheelStore.chooseAlarm(records,selected,new Random(4)));assertTrue(TimerStore.finiteWheelExhausted(timer,records));
    }
    @Test public void legacySingleSelectionPrefillsButMultipleTargetsRemainUnselected(){
        JSONArray records=new JSONArray().put(regular("candy","Candy",false)).put(linked(2,1));
        assertEquals("collection:both",WheelStore.singleTargetId(records,new JSONArray().put("collection:add").put("collection:remove")));
        assertEquals("collection:remove",WheelStore.singleTargetId(records,new JSONArray().put("collection:remove")));
        assertEquals("candy",WheelStore.singleTargetId(records,new JSONArray().put("candy")));
        assertEquals("",WheelStore.singleTargetId(records,new JSONArray().put("candy").put("collection:both")));
    }
    @Test(expected=IllegalArgumentException.class) public void missingWheelCannotBeSaved(){
        WheelStore.specificSelection(new JSONArray().put(regular("candy","Candy",false)),"missing");
    }
}
