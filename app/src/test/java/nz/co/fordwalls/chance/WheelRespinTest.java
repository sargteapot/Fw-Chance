package nz.co.fordwalls.chance;

import org.json.*;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;

public class WheelRespinTest {
    private JSONObject o(Object... pairs){return WheelSequence.obj(pairs);}
    private JSONObject wheel(String id,String entries){return o("id",id,"name",id,"entries",entries);}
    private JSONObject candidate(String id,int count){return o("target",id,"label",id,"min",count,"max",count,"rules",new JSONArray());}
    private JSONObject stage(String id,boolean all,JSONObject... choices){JSONArray a=new JSONArray();for(JSONObject c:choices)a.put(c);return o("id",id,"all",all,"choices",a);}
    private JSONObject begin(JSONArray wheels,JSONObject... stages){JSONArray a=new JSONArray();for(JSONObject s:stages)a.put(s);return WheelSequence.begin(o("id","sequence","name","Respin sequence","stages",a),wheels,Long.MAX_VALUE,true,new Random(1));}
    private WheelStore.Spin spin(JSONObject run,JSONArray wheels){return WheelSequence.spin(run,wheels,Long.MAX_VALUE,true,new Random(1));}
    @Test public void respinKeepsSameWheelBeforeNextStageAndSurvivesReopen() throws Exception {
        JSONObject first=wheel("first","Plus one respin | 1 | respin"),second=wheel("second","Done");JSONArray wheels=new JSONArray().put(first).put(second);
        JSONObject run=begin(wheels,stage("one",false,candidate("first",1)),stage("two",false,candidate("second",1)));
        assertTrue(spin(run,wheels).respin);assertEquals("first",run.optString("pendingWheel"));assertEquals(1,run.optInt("spinsLeft"));
        run=new JSONObject(run.toString());wheels=new JSONArray(wheels.toString());assertTrue(spin(run,wheels).respin);assertEquals("first",run.optString("pendingWheel"));assertEquals(1,run.optInt("spinsLeft"));
        TimerStore.put(wheels.optJSONObject(0),"entries","Normal result");assertFalse(spin(run,wheels).respin);assertEquals("second",run.optString("pendingWheel"));
        spin(run,wheels);assertTrue(run.optBoolean("done"));assertEquals(4,run.optInt("total"));
    }
    @Test public void allWheelsStageWaitsForRespinBeforeAdvancingQueue(){
        JSONObject first=wheel("first","Again | 1 | respin");JSONArray wheels=new JSONArray().put(first).put(wheel("second","Done"));
        JSONObject run=begin(wheels,stage("all",true,candidate("first",1),candidate("second",1)));
        spin(run,wheels);assertEquals(1,run.optInt("queueIndex"));assertEquals("first",run.optString("pendingWheel"));
        TimerStore.put(first,"entries","Normal");spin(run,wheels);assertEquals("second",run.optString("pendingWheel"));assertEquals(2,run.optInt("queueIndex"));
    }
    @Test public void respinAddsExactlyOneToAMultipleSpinRound(){
        JSONObject first=wheel("first","Again | 1 | respin");JSONArray wheels=new JSONArray().put(first);
        JSONObject run=begin(wheels,stage("one",false,candidate("first",3)));
        spin(run,wheels);assertEquals(3,run.optInt("spinsLeft"));
        TimerStore.put(first,"entries","Normal");spin(run,wheels);assertEquals(2,run.optInt("spinsLeft"));spin(run,wheels);assertFalse(run.optBoolean("done"));spin(run,wheels);assertTrue(run.optBoolean("done"));
    }
    @Test public void timerQuotaStillCountsEveryRespin(){
        JSONArray wheels=new JSONArray().put(wheel("first","Again | 1 | respin")).put(wheel("second","Done"));
        JSONObject run=begin(wheels,stage("all",true,candidate("first",1),candidate("second",1)));
        WheelSequence.spin(run,wheels,2,true,new Random(1));assertFalse(run.optBoolean("done"));
        WheelSequence.spin(run,wheels,1,true,new Random(1));assertTrue(run.optBoolean("done"));assertEquals(2,run.optInt("total"));assertEquals("Spin quota reached",run.optString("endReason"));assertFalse(WheelSequence.canSpin(run,wheels,0));
    }
    @Test public void depletedRemovalWheelCannotRespinAndContinuesSequence(){
        JSONObject first=wheel("first","Again | 1 | respin");TimerStore.put(first,"removeWinner",true);JSONArray wheels=new JSONArray().put(first).put(wheel("second","Done"));
        JSONObject run=begin(wheels,stage("all",true,candidate("first",1),candidate("second",1)));
        assertTrue(spin(run,wheels).respin);assertEquals("0",first.optString("removed"));assertEquals("second",run.optString("pendingWheel"));assertTrue(WheelSequence.summary(run).contains("Stock or quota limit"));
    }
    @Test public void plainLabelAndCollectionItemAreNotActions(){
        JSONArray ordinary=new JSONArray().put(wheel("plain",WheelModel.RESPIN_LABEL));
        assertFalse(WheelStore.spin(WheelStore.choice(ordinary,"plain"),new Random(1)).respin);
        JSONObject stock=o("id","stock","name","Stock","collection",true,"items",WheelStore.itemsJson(Collections.singletonList(new WheelModel.Item(WheelModel.RESPIN_LABEL,1,0))));
        assertFalse(WheelStore.spin(new WheelStore.Choice(stock,true),new Random(1)).respin);assertEquals(1,WheelStore.items(stock).get(0).owned);
    }
    @Test public void actionFollowsEligibleIndexRatherThanRemovedOrDisabledPosition(){
        WheelModel.Options options=WheelModel.regular("Disabled | 0 | respin\nRemoved | 1\nAgain | 2 | respin",Collections.singleton(1));
        WheelStore.Spin spin=new WheelStore.Spin("Again",options,options.winner(new Random(1)));
        assertTrue(spin.respin);assertEquals(1,spin.remaining(1));assertEquals(2,options.indices.get(spin.winner).intValue());
    }
    @Test public void ordinaryTimerRoundCounterSharesRespinRule(){
        WheelModel.Options options=WheelModel.regular("Again | 1 | respin\nNormal");
        assertEquals(5,new WheelStore.Spin("Again",options,0).remaining(5));assertEquals(4,new WheelStore.Spin("Normal",options,1).remaining(5));
    }
    @Test public void copyingWheelPreservesExplicitAction(){
        String raw="Normal\nCustom label | 4 | respin";ReusableLists.Source source=ReusableLists.wheel("Wheel",raw);
        assertEquals(raw,source.wheel());assertEquals(1,WheelModel.regular(source.wheel()).respinMin.get(1).intValue());assertEquals("Normal\nCustom label",source.plain(100));
    }
    @Test(expected=IllegalArgumentException.class) public void invalidActionIsRejected(){WheelModel.regular("Name | 1 | unknown");}
    @Test public void fixedExtraSpinsStackWithRemainingSpinsAndStayOnSameWheel() throws Exception {
        JSONObject first=wheel("first","Wait (5-10) minutes | 2 | respin:3:3");JSONArray wheels=new JSONArray().put(first).put(wheel("second","Done"));
        JSONObject run=begin(wheels,stage("all",true,candidate("first",2),candidate("second",1)));
        WheelStore.Spin draw=spin(run,wheels);assertEquals(3,draw.respins);assertEquals(4,run.optInt("spinsLeft"));assertEquals("first",run.optString("pendingWheel"));assertTrue(draw.displayResult().contains("Extra respins: 3"));assertTrue(draw.label.startsWith("Wait "));
        run=new JSONObject(run.toString());assertEquals(4,run.optInt("spinsLeft"));TimerStore.put(first,"entries","Normal");
        for(int i=0;i<3;i++){spin(run,wheels);assertEquals("first",run.optString("pendingWheel"));}
        spin(run,wheels);assertEquals("second",run.optString("pendingWheel"));
    }
    @Test public void randomExtraCountUsesBothInclusiveBoundsAndPersistsDrawnRemaining() throws Exception {
        JSONArray wheels=new JSONArray().put(wheel("first","Wait | 2 | respin:2:5"));Set<Integer> counts=new HashSet<>();
        for(int i=0;i<200;i++){
            JSONObject run=begin(wheels,stage("one",false,candidate("first",1)));WheelStore.Spin draw=WheelSequence.spin(run,wheels,Long.MAX_VALUE,true,new Random(i));
            assertTrue(draw.respins>=2&&draw.respins<=5);counts.add(draw.respins);assertEquals(draw.respins,run.optInt("spinsLeft"));assertEquals(draw.respins,new JSONObject(run.toString()).optInt("spinsLeft"));assertTrue(draw.result.contains("Extra respins: "+draw.respins));
        }
        assertEquals(new HashSet<>(Arrays.asList(2,3,4,5)),counts);
    }
    @Test public void respinRangeCopiesWithoutLosingWeightsOrNormalLabel() {
        String raw="Wait (5-10) minutes | 2 | respin:1:4";ReusableLists.Source source=ReusableLists.wheel("Tasks",raw);WheelModel.Entry entry=new WheelModel.Entry(source.wheel());
        assertEquals(raw,source.wheel());assertEquals(2,entry.weight,0);assertEquals(1,entry.respinMin);assertEquals(4,entry.respinMax);assertEquals("Wait (5-10) minutes",source.plain(100));
    }
    @Test public void invalidCountRangesAreRejected() {
        for(String action:Arrays.asList("respin:0:1","respin:3:2","respin:1:101","respin:x:2","respin:1","respin:1:2:3")){
            try{WheelModel.regular("Wait | 1 | "+action);fail(action);}catch(IllegalArgumentException expected){}
        }
    }
    @Test public void largePendingCountCannotWrapNegative() {
        WheelModel.Options options=WheelModel.regular("Again | 1 | respin:100:100");assertEquals(Integer.MAX_VALUE,new WheelStore.Spin("Again",options,0).remaining(Integer.MAX_VALUE));
    }
}
