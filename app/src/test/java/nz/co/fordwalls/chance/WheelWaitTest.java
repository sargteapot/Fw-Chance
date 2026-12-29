package nz.co.fordwalls.chance;

import java.util.*;
import org.json.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class WheelWaitTest {
    private JSONObject o(Object... pairs){return WheelSequence.obj(pairs);}
    private JSONObject wheel(String id,String entries){return o("id",id,"name",id,"entries",entries);}
    private JSONArray wheels(String actions){return new JSONArray().put(wheel("first","Wait (5-10) minutes | 2 | "+actions)).put(wheel("second","Done"));}
    private JSONObject candidate(String id){return o("target",id,"label",id,"min",1,"max",1,"rules",new JSONArray());}
    private JSONObject start(JSONArray wheels){return WheelSequence.begin(o("name","Test","id","test","stages",new JSONArray().put(o("id","all","all",true,"choices",new JSONArray().put(candidate("first")).put(candidate("second"))))),wheels,Long.MAX_VALUE,true,new Random(1));}
    private WheelStore.Spin spin(JSONObject run,JSONArray wheels,long now){return WheelSequence.spin(run,wheels,Long.MAX_VALUE,true,new Random(1),now);}
    private JSONObject timer(JSONObject run){return o("state","wheel","event","event","sequenceRun",run,"name","Timer","timedTask",true,"taskMinMs",10000,"taskMaxMs",10000);}
    @Test public void independentTimerAndRespinsRoundTrip(){
        WheelModel.Entry e=new WheelModel.Entry("Wait (5-10) minutes | 2 | respin:2:4;wait:300000:600000:hidden");
        assertEquals(2,e.weight,0);assertTrue(e.respin);assertEquals(2,e.respinMin);assertEquals(4,e.respinMax);assertEquals(300000,e.waitMinMs);assertEquals(600000,e.waitMaxMs);assertTrue(e.waitHidden);
        assertEquals("Wait (5-10) minutes",e.label);
    }
    @Test public void timerWithoutRespinsDefersNextWheelEvenWithZeroSpinsLeft(){
        JSONArray wheels=wheels("wait:300000:600000:hidden");JSONObject run=start(wheels);WheelStore.Spin draw=spin(run,wheels,1000);
        assertEquals(0,run.optInt("spinsLeft"));assertEquals("first",run.optString("pendingWheel"));assertFalse(run.optBoolean("done"));assertEquals(1,run.optInt("queueIndex"));assertEquals(0,WheelSequence.arr(run,"results").length());
        assertFalse(WheelSequence.resumeWait(run,wheels,Long.MAX_VALUE,true,new Random(2),1000+draw.waitMs-1));
        assertTrue(WheelSequence.resumeWait(run,wheels,Long.MAX_VALUE,true,new Random(2),1000+draw.waitMs));assertEquals("second",run.optString("pendingWheel"));assertFalse(WheelWait.has(run));
    }
    @Test public void respinsAreAddedButLockedUntilTheWaitEnds(){
        JSONArray wheels=wheels("respin:2:2;wait:5000:5000:visible");JSONObject run=start(wheels);spin(run,wheels,1000);
        assertEquals(2,run.optInt("spinsLeft"));assertFalse(WheelSequence.canSpin(run,wheels,Long.MAX_VALUE));
        try{spin(run,wheels,2000);fail("Spun early");}catch(IllegalArgumentException expected){}
        assertEquals(1,run.optInt("total"));assertTrue(WheelSequence.resumeWait(run,wheels,Long.MAX_VALUE,true,new Random(2),6000));assertEquals("first",run.optString("pendingWheel"));assertEquals(2,run.optInt("spinsLeft"));assertTrue(WheelSequence.canSpin(run,wheels,Long.MAX_VALUE));
        TimerStore.put(wheels.optJSONObject(0),"entries","Normal");spin(run,wheels,7000);assertEquals("first",run.optString("pendingWheel"));spin(run,wheels,8000);assertEquals("second",run.optString("pendingWheel"));
    }
    @Test public void repeatedTimedOutcomesDrawNewWaitsOnlyOnNewSpins(){
        JSONArray wheels=wheels("respin:1:1;wait:1000:1000:hidden");JSONObject run=start(wheels);spin(run,wheels,1000);
        assertTrue(WheelSequence.resumeWait(run,wheels,Long.MAX_VALUE,true,new Random(2),2000));spin(run,wheels,5000);assertEquals(6000,run.optLong("wheelWaitUntil"));assertEquals(2,run.optInt("total"));assertEquals(1,run.optInt("spinsLeft"));
    }
    @Test public void reopeningDoesNotRedrawRandomTimerOrCounts() throws Exception {
        JSONArray wheels=wheels("respin:1:3;wait:300000:600000:hidden");JSONObject run=start(wheels);spin(run,wheels,1000);long due=run.optLong("wheelWaitUntil");int left=run.optInt("spinsLeft");String result=run.optString("wheelWaitResult");
        run=new JSONObject(run.toString());wheels=new JSONArray(wheels.toString());assertEquals(due,run.optLong("wheelWaitUntil"));assertEquals(left,run.optInt("spinsLeft"));assertEquals(result,run.optString("wheelWaitResult"));
        for(int i=0;i<5;i++)assertFalse(WheelSequence.resumeWait(run,wheels,Long.MAX_VALUE,true,new Random(i),2000));assertEquals(due,run.optLong("wheelWaitUntil"));
    }
    @Test public void skipAndFinishCannotBypassPendingWait(){
        JSONArray wheels=wheels("wait:5000:5000:hidden");JSONObject run=start(wheels);spin(run,wheels,1000);
        try{WheelSequence.skip(run,wheels,Long.MAX_VALUE,true,new Random(1));fail("Skipped wait");}catch(IllegalArgumentException expected){}
        try{WheelSequence.finish(run);fail("Finished wait");}catch(IllegalArgumentException expected){}
        assertEquals("first",run.optString("pendingWheel"));assertTrue(WheelWait.has(run));
    }
    @Test public void quotaDoesNotBypassWaitButLimitsSubsequentRespins(){
        JSONArray wheels=wheels("respin:5:5;wait:5000:5000:hidden");JSONObject run=start(wheels);WheelSequence.spin(run,wheels,1,true,new Random(1),1000);
        assertTrue(WheelWait.has(run));assertFalse(run.optBoolean("done"));assertTrue(WheelSequence.resumeWait(run,wheels,0,true,new Random(1),6000));assertTrue(run.optBoolean("done"));assertEquals("Spin quota reached",run.optString("endReason"));
    }
    @Test public void removedLastOptionStillWaitsBeforeNextWheel(){
        JSONArray wheels=wheels("respin:3:3;wait:5000:5000:visible");TimerStore.put(wheels.optJSONObject(0),"removeWinner",true);JSONObject run=start(wheels);spin(run,wheels,1000);
        assertFalse(WheelStore.choice(wheels,"first").options().ready());assertEquals("first",run.optString("pendingWheel"));assertTrue(WheelWait.has(run));
        WheelSequence.resumeWait(run,wheels,Long.MAX_VALUE,true,new Random(1),6000);assertEquals("second",run.optString("pendingWheel"));
    }
    @Test public void completedWaitIsIdempotent(){
        JSONArray wheels=wheels("wait:1000:1000:hidden");JSONObject run=start(wheels);spin(run,wheels,1000);
        assertTrue(WheelSequence.resumeWait(run,wheels,Long.MAX_VALUE,true,new Random(1),2000));String saved=run.toString();assertFalse(WheelSequence.resumeWait(run,wheels,Long.MAX_VALUE,true,new Random(8),9000));assertEquals(saved,run.toString());
    }
    @Test public void finalTimedOptionDelaysTaskDeadline(){
        JSONArray wheels=wheels("wait:5000:5000:hidden");JSONObject run=start(wheels);WheelSequence.arr(run,"queue").remove(1);spin(run,wheels,1000);JSONObject t=timer(run);TimerStore.syncSequence(t,run);
        assertFalse(TimerStore.completeWheelWait(t,wheels,5999,new Random(1)));assertEquals("wheel",t.optString("state"));assertEquals(0,t.optLong("due"));
        long before=System.currentTimeMillis();assertTrue(TimerStore.completeWheelWait(t,wheels,6000,new Random(1)));assertEquals("task",t.optString("state"));assertTrue(t.optLong("due")>=before+10000);assertFalse(t.has("sequenceRun"));assertFalse(TimerStore.completeWheelWait(t,wheels,7000,new Random(1)));
    }
    @Test public void ordinaryWheelTimerRetainsPendingRespinsAfterWait(){
        JSONArray wheels=wheels("respin:3:3;wait:5000:5000:visible");WheelStore.Spin draw=WheelStore.spin(WheelStore.choice(wheels,"first"),new Random(1));JSONObject t=o("state","wheel","pendingWheel","first","wheelName","First","spinsLeft",draw.remaining(1));WheelWait.arm(t,draw,1000);
        assertFalse(TimerStore.completeWheelWait(t,wheels,5999,new Random(1)));assertTrue(TimerStore.completeWheelWait(t,wheels,6000,new Random(1)));assertEquals("wheel",t.optString("state"));assertEquals(3,t.optInt("spinsLeft"));assertFalse(WheelWait.has(t));
    }
    @Test public void ordinaryFinalSpinWaitsBeforeTask(){
        JSONArray wheels=wheels("wait:5000:5000:visible");WheelStore.Spin draw=WheelStore.spin(WheelStore.choice(wheels,"first"),new Random(1));JSONObject t=o("state","wheel","pendingWheel","first","wheelName","First","spinsLeft",0,"timedTask",true,"taskMinMs",10000,"taskMaxMs",10000);
        WheelRoundSummary.record(t,draw);WheelWait.arm(t,draw,1000);assertFalse(TimerStore.completeWheelWait(t,wheels,5999,new Random(1)));assertTrue(TimerStore.completeWheelWait(t,wheels,6000,new Random(1)));assertEquals("task",t.optString("state"));assertTrue(t.optString("result").contains("Wait"));
    }
    @Test public void randomTimerUsesInclusiveWholeSeconds(){
        JSONArray wheels=wheels("wait:5000:7000:visible");Set<Long> values=new HashSet<>();for(int i=0;i<200;i++){WheelStore.Spin draw=WheelStore.spin(WheelStore.choice(wheels,"first"),new Random(i));assertTrue(draw.waitMs>=5000&&draw.waitMs<=7000);assertEquals(0,draw.waitMs%1000);values.add(draw.waitMs);}assertEquals(new HashSet<>(Arrays.asList(5000L,6000L,7000L)),values);
    }
    @Test public void hiddenTimerNeverDisplaysChosenTimeOrExpandedLabel(){
        JSONArray wheels=wheels("wait:300000:600000:hidden");WheelStore.Spin draw=WheelStore.spin(WheelStore.choice(wheels,"first"),new Random(1));JSONObject state=new JSONObject();WheelWait.arm(state,draw,1000);
        assertEquals("Wait (5-10) minutes",draw.label);assertTrue(draw.result.contains("Countdown hidden"));assertFalse(draw.result.contains(WheelWait.duration(draw.waitMs)));assertFalse(WheelWait.status(state,2000).contains(WheelWait.duration(draw.waitMs-1000)));
        JSONObject t=o("state","wheel","sequenceRun",state);String alert=TimerStore.alertBody(t);assertFalse(alert.contains(Long.toString(state.optLong("wheelWaitUntil"))));assertFalse(alert.contains(WheelWait.duration(draw.waitMs)));assertTrue(alert.contains("Countdown hidden"));
    }
    @Test public void visibleTimerShowsRemainingAndDuration(){
        WheelStore.Spin draw=WheelStore.spin(WheelStore.choice(wheels("wait:10000:10000:visible"),"first"),new Random(1));JSONObject state=new JSONObject();WheelWait.arm(state,draw,1000);assertTrue(draw.displayResult().contains("10s"));assertEquals("Wait remaining: 9s",WheelWait.status(state,2000));assertEquals("Timer finished • Ready to continue",WheelWait.status(state,11000));
    }
    @Test public void noTimerIsInferredFromOrdinaryLabelOrLinkedInventory(){
        JSONObject regular=wheel("a","Wait (5-10) minutes");assertEquals(0,WheelStore.spin(new WheelStore.Choice(regular,true),new Random(1)).waitMs);
        JSONObject stock=o("id","stock","name","Stock","collection",true,"items",WheelStore.itemsJson(Collections.singletonList(new WheelModel.Item("Wait 10 minutes",1,0))));assertEquals(0,WheelStore.spin(new WheelStore.Choice(stock,true),new Random(1)).waitMs);
    }
    @Test public void copyingWheelRetainsBothActions(){
        String raw="Wait | 2 | wait:300000:600000:hidden;respin:1:2";ReusableLists.Source source=ReusableLists.wheel("Waits",raw);assertEquals(raw,source.wheel());assertEquals("Wait",source.plain(100));WheelModel.Entry e=new WheelModel.Entry(source.wheel());assertTrue(e.waitHidden);assertEquals(600000,e.waitMaxMs);assertEquals(2,e.respinMax);
    }
    @Test public void invalidOrDuplicateTimersAreRejected(){
        for(String action:Arrays.asList("wait:0:1000:hidden","wait:3000:2000:hidden","wait:1001:2000:visible","wait:1000:2592001000:hidden","wait:1000:1000:unknown","wait:1000:1000:hidden;wait:1000:1000:hidden","respin:1:1;respin:2:2","wait:a:1000:visible","wait:1000:1000"))try{new WheelModel.Entry("Wait | 1 | "+action);fail(action);}catch(IllegalArgumentException expected){}
    }
    @Test public void fixedThirtyDayWaitAndSingleSecondWaitAreValid(){assertEquals(2592000000L,new WheelModel.Entry("Wait | 1 | wait:2592000000:2592000000:hidden").waitMaxMs);assertEquals(1000,new WheelModel.Entry("Wait | 1 | wait:1000:1000:visible").waitMinMs);}
    @Test public void elapsedWaitStillRequiresSettlementBeforeAnotherDraw(){JSONArray wheels=wheels("respin:1:1;wait:1000:1000:hidden");JSONObject run=start(wheels);spin(run,wheels,1000);assertFalse(WheelSequence.canSpin(run,wheels,Long.MAX_VALUE));assertTrue(WheelSequence.resumeWait(run,wheels,Long.MAX_VALUE,true,new Random(1),100000));assertTrue(WheelSequence.canSpin(run,wheels,Long.MAX_VALUE));}
    @Test public void standaloneWaitsExpireIndependentlyAndOnlyOnce() throws Exception {
        JSONObject slots=o("scratch",o("wheelWaitUntil",3000,"wheelWaitHidden",true),"saved-one",o("wheelWaitUntil",8000,"wheelWaitHidden",false));
        slots=new JSONObject(slots.toString());assertTrue(WheelWait.finishDueSlots(slots,2999).isEmpty());assertEquals(Collections.singletonList("scratch"),WheelWait.finishDueSlots(slots,3000));assertFalse(WheelWait.has(slots.optJSONObject("scratch")));assertTrue(WheelWait.has(slots.optJSONObject("saved-one")));assertTrue(WheelWait.finishDueSlots(slots,3000).isEmpty());assertEquals(Collections.singletonList("saved-one"),WheelWait.finishDueSlots(slots,8000));
    }
}
