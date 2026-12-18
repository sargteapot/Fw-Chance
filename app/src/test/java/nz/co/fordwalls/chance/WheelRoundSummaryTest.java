package nz.co.fordwalls.chance;

import java.util.*;
import org.json.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class WheelRoundSummaryTest {
    private JSONObject round(String id,String name){
        JSONObject t=new JSONObject();TimerStore.put(t,"pendingWheel",id);TimerStore.put(t,"wheelName",name);TimerStore.put(t,"spinResults","");TimerStore.put(t,"spinNames",new JSONArray());return t;
    }
    private WheelStore.Spin spin(String name){
        WheelModel.Options options=new WheelModel.Options();options.add(name,1,1,0);
        return new WheelStore.Spin("Added: "+name+"\n1 owned • 2 available",options,0);
    }
    @Test public void repeatedNamesGroupAndRoundTotalsAppearOnce(){
        JSONObject t=round("strings:add","Strings — Add");
        WheelRoundSummary.record(t,spin("Blue"));WheelRoundSummary.record(t,spin("Yellow"));WheelRoundSummary.record(t,spin("Blue"));
        assertEquals("Blue × 2\nYellow\n\nTotal added: 3",WheelRoundSummary.progress(t));
        assertEquals("Strings — Add\nBlue × 2\nYellow\n\nTotal added: 3",WheelRoundSummary.finish(t,new JSONArray()));
    }
    @Test public void finalInventoryIsSummarizedOnlyOnceAndPersisted() throws Exception {
        JSONObject t=round("strings:remove","Strings — Remove");
        JSONObject r=new JSONObject();TimerStore.put(r,"id","strings");TimerStore.put(r,"name","Strings");TimerStore.put(r,"collection",true);
        TimerStore.put(r,"items",WheelStore.itemsJson(Arrays.asList(new WheelModel.Item("Blue",4,2,0),new WheelModel.Item("Yellow",2,0,1))));
        JSONArray records=new JSONArray().put(r);
        WheelRoundSummary.record(t,spin("Blue"));WheelRoundSummary.record(t,spin("Yellow"));
        t=new JSONObject(t.toString());String result=WheelRoundSummary.finish(t,records);
        assertEquals("Strings — Remove\nBlue\nYellow\n\nTotal removed: 2\n2 owned • 3 available to add • 1 used up",result);
        TimerStore.put(t,"timedTask",true);TimerStore.put(t,"taskHidden",true);TimerStore.put(t,"taskMinMs",1000);TimerStore.put(t,"taskMaxMs",1000);
        TimerStore.beginResult(t,result,false,records);
        assertEquals("task",t.optString("state"));assertEquals(result,t.optString("result"));assertTrue(TimerStore.alertBody(t).endsWith("Completion countdown hidden"));
    }
    @Test public void partialLegacyRoundKeepsAllWinners(){
        JSONObject t=round("strings:remove","Strings — Remove");t.remove("spinNames");
        TimerStore.put(t,"spinResults","Removed: Black\nReturned to Add stock\n0 owned • 1 available\nRemoved: Blue\nUsed up (not returned)\n0 owned • 0 available • 1 used");
        WheelRoundSummary.record(t,spin("Black"));
        assertEquals(Arrays.asList("Black","Blue","Black"),WheelRoundSummary.names(t));
        assertEquals("Strings — Remove\nBlack × 2\nBlue\n\nTotal removed: 3",WheelRoundSummary.finish(t,new JSONArray()));
    }
    @Test public void plainWheelPreservesLabelsIncludingPunctuation(){
        JSONObject t=round("normal","Tasks");
        WheelRoundSummary.record(t,spin("Added: a page"));WheelRoundSummary.record(t,spin("Read 10 pages"));
        assertEquals("Tasks\nAdded: a page\nRead 10 pages\n\nTotal: 2",WheelRoundSummary.finish(t,new JSONArray()));
    }
    @Test public void emptyRoundIsReady(){assertEquals("Ready",WheelRoundSummary.progress(round("normal","Tasks")));}
}
