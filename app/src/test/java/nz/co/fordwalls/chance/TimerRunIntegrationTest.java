package nz.co.fordwalls.chance;
import java.util.*;
import org.json.*;
import org.junit.Test;
import static org.junit.Assert.*;

/** Real JSON round trips: migration defaults, persisted cutoffs and finite-tool state. */
public class TimerRunIntegrationTest {
    private JSONObject timer(){JSONObject t=new JSONObject();TimerStore.put(t,"minMs",1000);TimerStore.put(t,"maxMs",2000);TimerStore.put(t,"repeat",true);return t;}
    private JSONObject record(String id,boolean collection,boolean remove){JSONObject r=new JSONObject();TimerStore.put(r,"id",id);TimerStore.put(r,"name",id);TimerStore.put(r,"collection",collection);TimerStore.put(r,"removeWinner",remove);TimerStore.put(r,"entries","Red\nBlue");return r;}
    @Test public void legacyUnlimitedTimerAndPauseBudgetSurviveJson() throws Exception {JSONObject t=timer();TimerStore.startRun(t,10000);assertEquals(0,t.optLong("runEnd"));assertFalse(TimerStore.runExpired(t,99999999));
        TimerStore.put(t,"runLimited",true);TimerStore.put(t,"runMinMs",12000);TimerStore.put(t,"runMaxMs",12000);TimerStore.startRun(t,10000);assertEquals(22000,t.optLong("runEnd"));
        TimerStore.put(t,"runRemaining",TimerStore.runRemaining(t,14000));TimerStore.put(t,"runEnd",0);TimerStore.put(t,"remaining",1000);TimerStore.put(t,"state","paused");t=new JSONObject(t.toString());TimerStore.resumeRun(t,100000);assertEquals(108000,t.optLong("runEnd"));assertEquals(101000,t.optLong("due"));}
    @Test public void lateCompletionCannotScheduleAnotherRound(){JSONObject t=timer();TimerStore.put(t,"runLimited",true);TimerStore.put(t,"runEnd",System.currentTimeMillis()-1000);TimerStore.put(t,"state","task");TimerStore.repeatOrStop(t,new JSONArray());assertEquals("stopped",t.optString("state"));assertTrue(t.optBoolean("runEnded"));}
    @Test public void ordinaryFiniteWheelStopsButContinuousAndLinkedNeverDo(){JSONObject finite=record("finite",false,true),continuous=record("continuous",false,false),linked=record("linked",true,true);
        JSONArray records=new JSONArray().put(finite).put(continuous).put(linked);JSONArray selected=new JSONArray().put("finite");
        assertFalse(WheelStore.allSelectedFiniteExhausted(records,selected));
        WheelStore.spin(WheelStore.choice(records,"finite"),new Random(5));assertFalse(WheelStore.allSelectedFiniteExhausted(records,selected));
        WheelStore.spin(WheelStore.choice(records,"finite"),new Random(6));assertTrue(WheelStore.allSelectedFiniteExhausted(records,selected));
        assertFalse(WheelStore.allSelectedFiniteExhausted(records,new JSONArray().put("finite").put("continuous")));
        assertFalse(WheelStore.allSelectedFiniteExhausted(records,new JSONArray().put("linked:both")));
        assertFalse(WheelStore.allSelectedFiniteExhausted(records,new JSONArray().put("linked:remove")));
        JSONObject t=timer();TimerStore.put(t,"wheelMode",true);TimerStore.put(t,"wheels",selected);TimerStore.repeatOrStop(t,records);assertTrue(t.optBoolean("wheelEnded"));assertEquals("stopped",t.optString("state"));
        TimerStore.put(finite,"removed","");assertFalse(WheelStore.allSelectedFiniteExhausted(records,selected));}
    @Test public void finiteCardsUsePartialFinalDrawAndStop() throws Exception {JSONObject t=timer();TimerStore.put(t,"toolMode","cards");TimerStore.put(t,"toolFreshDeck",false);TimerStore.put(t,"toolMin",3);TimerStore.put(t,"toolMax",5);TimerStore.put(t,"toolDeck","A♠\nK♠");
        String result=TimerTool.generate(t,new Random(1));assertTrue(result.contains("A♠")&&result.contains("K♠"));t=new JSONObject(t.toString());assertTrue(TimerTool.exhausted(t));TimerStore.repeatOrStop(t,new JSONArray());assertTrue(t.optBoolean("toolEnded"));
        TimerTool.reset(t);assertEquals(52,TimerTool.available(t));assertFalse(TimerTool.exhausted(t));}
    @Test public void finitePickerCannotOverdrawAndRetainsStock() throws Exception {JSONObject t=timer();TimerStore.put(t,"toolMode","picker");TimerStore.put(t,"toolPickMode",Picker.STOCK);TimerStore.put(t,"toolMin",5);TimerStore.put(t,"toolMax",10);TimerStore.put(t,"toolItems",TimerTool.json(Arrays.asList(new Picker.Item("popcorn",1,2,2),new Picker.Item("ice",1,1,1))));
        String result=TimerTool.generate(t,new Random(2));assertTrue(result.endsWith("Stock remaining: 0"));t=new JSONObject(t.toString());assertTrue(TimerTool.exhausted(t));TimerTool.reset(t);assertEquals(3,TimerTool.available(t));}
    @Test public void freshDeckIsContinuous(){JSONObject t=timer();TimerStore.put(t,"toolMode","cards");TimerStore.put(t,"toolFreshDeck",true);TimerStore.put(t,"toolMin",52);TimerStore.put(t,"toolMax",52);for(int i=0;i<3;i++){assertEquals(52,new HashSet<>(Arrays.asList(TimerTool.generate(t,new Random(i)).split("  "))).size());assertFalse(TimerTool.exhausted(t));}}
}
