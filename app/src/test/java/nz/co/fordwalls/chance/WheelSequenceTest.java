package nz.co.fordwalls.chance;
import java.util.*;
import org.json.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class WheelSequenceTest {
    private JSONObject o(Object... pairs){return WheelSequence.obj(pairs);}
    private JSONArray a(JSONObject... rows){JSONArray a=new JSONArray();for(JSONObject row:rows)a.put(row);return a;}
    private JSONObject wheel(String id,String entries){return o("id",id,"name",id,"entries",entries);}
    private JSONObject candidate(String target,int min,int max,JSONObject... rules){return o("target",target,"label",target,"min",min,"max",max,"rules",a(rules));}
    private JSONObject stage(String id,boolean all,JSONObject... choices){return o("id",id,"name",id,"all",all,"choices",a(choices));}
    private JSONObject sequence(JSONObject... stages){return o("id","sequence","name","Branching example","stages",a(stages));}
    private JSONObject result(String stage,String value){return o("kind","result","source",stage,"value",value);}
    private JSONObject stock(String item,String from,boolean owned){return o("kind","stock","collection","stock","item",item,"source",from,"owned",owned);}
    private JSONObject collection(long availableRed,long ownedRed){return o("id","stock","name","Stock","collection",true,"items",WheelStore.itemsJson(Arrays.asList(new WheelModel.Item("Red Skittles",Math.max(1,availableRed+ownedRed),ownedRed,availableRed+ownedRed==0?1:0),new WheelModel.Item("Blue Skittles",3,0))));}
    private JSONObject start(JSONObject def,JSONArray wheels){WheelSequence.validate(def,wheels);return WheelSequence.begin(def,wheels,Long.MAX_VALUE,true,new Random(33));}
    private WheelStore.Spin spin(JSONObject run,JSONArray wheels){return WheelSequence.spin(run,wheels,Long.MAX_VALUE,true,new Random(3));}
    @Test public void redRoutesToRedOnlyAndContinuesToThirdStage() throws Exception{
        JSONArray wheels=a(wheel("colour","Red"),wheel("red","Red Skittles"),wheel("blue","Blue Skittles"),wheel("number","7"));
        JSONObject def=sequence(stage("colour",false,candidate("colour",1,1)),stage("branch",false,candidate("red",1,1,result("colour","red")),candidate("blue",1,1,result("colour","Blue"))),stage("quantity",false,candidate("number",2,2)));
        JSONObject run=start(def,wheels);assertEquals("colour",run.optString("pendingWheel"));
        assertEquals("Red",spin(run,wheels).label);assertEquals("red",run.optString("pendingWheel"));
        run=new JSONObject(run.toString());assertEquals("Red Skittles",spin(run,wheels).label);assertEquals("number",run.optString("pendingWheel"));
        spin(run,wheels);assertEquals(1,run.optInt("spinsLeft"));spin(run,wheels);assertTrue(run.optBoolean("done"));assertEquals(4,run.optInt("total"));
        assertTrue(WheelSequence.summary(run).contains("7 × 2"));assertFalse(WheelSequence.summary(run).contains("Blue Skittles"));
    }
    @Test public void blueRoutesToBlueAndUsesAndConditions(){
        JSONArray wheels=a(wheel("type","Hard candy"),wheel("colour","Blue"),wheel("blue","Blue Skittles"),wheel("red","Red Skittles"),wheel("other","Chocolate"));
        JSONObject run=start(sequence(stage("type",false,candidate("type",1,1)),stage("colour",false,candidate("colour",1,1)),stage("choice",true,candidate("blue",1,1,result("colour","Blue"),result("type","Hard candy")),candidate("red",1,1,result("colour","Red")),candidate("other",1,1,result("colour","Blue"),result("type","Chocolate")))),wheels);
        spin(run,wheels);spin(run,wheels);assertEquals("blue",run.optString("pendingWheel"));spin(run,wheels);assertTrue(run.optBoolean("done"));assertEquals(3,run.optInt("total"));
    }
    @Test public void allModeUsesEligibleWheelsInListOrder(){
        JSONArray wheels=a(wheel("a","Red"),wheel("b","Blue"),wheel("c","Green"));JSONObject run=start(sequence(stage("first",true,candidate("c",1,1),candidate("a",2,2),candidate("b",1,1))),wheels);
        assertEquals("c",run.optString("pendingWheel"));spin(run,wheels);assertEquals("a",run.optString("pendingWheel"));spin(run,wheels);spin(run,wheels);assertEquals("b",run.optString("pendingWheel"));spin(run,wheels);assertTrue(run.optBoolean("done"));
    }
    @Test public void randomModeAndRandomSpinCountsReachEveryEligibleChoice(){
        JSONArray wheels=a(wheel("a","A"),wheel("b","B"));JSONObject def=sequence(stage("first",false,candidate("a",2,5),candidate("b",2,5)));Random rng=new Random(12);Set<String> chosen=new HashSet<>();Set<Integer> counts=new HashSet<>();
        for(int i=0;i<1000;i++){JSONObject run=WheelSequence.begin(def,wheels,Long.MAX_VALUE,true,rng);chosen.add(run.optString("pendingWheel"));counts.add(run.optInt("spinsLeft"));}
        assertEquals(new HashSet<>(Arrays.asList("a","b")),chosen);assertEquals(new HashSet<>(Arrays.asList(2,3,4,5)),counts);
    }
    @Test public void unavailableRedStockDoesNotUnlockRedSkittlesDespiteBlueStock(){
        JSONArray wheels=a(wheel("colour","Red"),wheel("skittles","Skittles"),wheel("other","Other"),collection(0,0));
        JSONObject def=sequence(stage("colour",false,candidate("colour",1,1)),stage("branch",true,candidate("skittles",1,1,stock("{result} Skittles","colour",false)),candidate("other",1,1)));
        JSONObject run=start(def,wheels);spin(run,wheels);assertEquals("other",run.optString("pendingWheel"));spin(run,wheels);assertTrue(run.optBoolean("done"));
        assertFalse(WheelSequence.summary(run).contains("Skittles"));
    }
    @Test public void availableVsOwnedAndLiveStock(){
        JSONArray wheels=a(wheel("colour","Red"),wheel("skittles","Skittles"),collection(1,0));
        JSONObject def=sequence(stage("colour",false,candidate("colour",1,1)),stage("branch",false,candidate("skittles",1,1,stock("{result} Skittles","colour",false))));
        JSONObject run=start(def,wheels);spin(run,wheels);assertEquals("skittles",run.optString("pendingWheel"));
        WheelStore.Spin added=WheelStore.spin(WheelStore.choice(wheels,"stock:add"),new Random(2){@Override public double nextDouble(){return 0;}});
        assertEquals("Red Skittles",added.label);
        assertFalse(WheelSequence.canSpin(run,wheels,Long.MAX_VALUE));assertTrue(WheelSequence.matches(stock("Red Skittles","",true),run,wheels));
        WheelSequence.skip(run,wheels,Long.MAX_VALUE,true,new Random(2));assertTrue(run.optBoolean("done"));
    }
    @Test public void linkedStockChangesBeforeNextStageAndReturnsOnRemove(){
        JSONArray wheels=a(collection(1,0));JSONObject def=sequence(stage("add",false,candidate("stock:add",1,1)),stage("remove",false,candidate("stock:remove",1,1,stock("{result}","add",true))));
        JSONObject run=start(def,wheels);String name=spin(run,wheels).label;assertEquals("stock:remove",run.optString("pendingWheel"));assertEquals(name,spin(run,wheels).label);assertTrue(run.optBoolean("done"));
        for(WheelModel.Item i:WheelStore.items(wheels.optJSONObject(0)))assertEquals(0,i.owned);
    }
    @Test public void quotaClampsAcrossStagesAndDoesNotSpendOnSkips(){
        JSONArray wheels=a(wheel("a","A"),wheel("b","B"),wheel("c","C"));JSONObject def=sequence(stage("first",true,candidate("a",2,2),candidate("b",3,3)),stage("third",false,candidate("c",1,1)));
        JSONObject run=WheelSequence.begin(def,wheels,4,true,new Random(3));
        WheelSequence.spin(run,wheels,4,true,new Random(3));WheelSequence.spin(run,wheels,3,true,new Random(3));
        assertEquals("b",run.optString("pendingWheel"));assertEquals(2,run.optInt("spinsLeft"));
        WheelSequence.skip(run,wheels,2,true,new Random(3));assertEquals("c",run.optString("pendingWheel"));WheelSequence.spin(run,wheels,2,true,new Random(3));assertEquals(3,run.optInt("total"));
        JSONObject strict=WheelSequence.begin(def,wheels,4,false,new Random(3));WheelSequence.spin(strict,wheels,4,false,new Random(3));WheelSequence.spin(strict,wheels,3,false,new Random(3));assertEquals("c",strict.optString("pendingWheel"));
    }
    @Test public void finiteAndLinkedExhaustionAndTimerQuota(){
        JSONObject finite=wheel("only","A");TimerStore.put(finite,"removeWinner",true);JSONArray wheels=a(finite,collection(0,0));
        JSONObject def=sequence(stage("first",false,candidate("only",1,2)));JSONObject t=o("wheelMode",true,"sequenceId","sequence","sequenceConfig",def,"quota",true,"quotaMax",2,"quotaUsed",1);
        assertFalse(TimerStore.finiteWheelExhausted(t,wheels));assertFalse(TimerStore.quotaExhausted(t));JSONObject run=start(def,wheels);spin(run,wheels);assertTrue(TimerStore.finiteWheelExhausted(t,wheels));TimerStore.put(t,"quotaUsed",2);assertTrue(TimerStore.quotaExhausted(t));
        assertFalse(WheelSequence.finiteExhausted(sequence(stage("linked",false,candidate("stock:both",1,1))),wheels));
    }
    @Test public void noMatchSkipsStageWithoutRerollingAndNoSpins(){
        JSONArray wheels=a(wheel("a","A"));JSONObject def=sequence(stage("first",false,candidate("a",1,1)),stage("second",false,candidate("a",1,1,result("first","B"))));
        JSONObject run=start(def,wheels);spin(run,wheels);assertTrue(run.optBoolean("done"));assertEquals(1,run.optInt("total"));assertTrue(WheelSequence.summary(run).contains("No eligible wheel"));
    }
    @Test public void snapshotSurvivesEditAndResume(){
        JSONArray wheels=a(wheel("a","A"),wheel("b","B"));JSONObject first=stage("first",false,candidate("a",2,2)),second=stage("second",false,candidate("b",1,1));JSONObject def=sequence(first,second);
        JSONObject run=start(def,wheels);TimerStore.put(second,"choices",a(candidate("a",5,5)));spin(run,wheels);run=WheelSequence.copy(run);spin(run,wheels);assertEquals("b",run.optString("pendingWheel"));spin(run,wheels);assertTrue(run.optBoolean("done"));
    }
    @Test(expected=IllegalArgumentException.class) public void ruleCannotReferenceFutureStage(){
        JSONArray wheels=a(wheel("a","A"));WheelSequence.validate(sequence(stage("first",false,candidate("a",1,1,result("later","A"))),stage("later",false,candidate("a",1,1))),wheels);
    }
    @Test public void taskBeginsAfterWholeSequence(){
        JSONObject run=start(sequence(stage("first",false,candidate("a",1,1))),a(wheel("a","A")));JSONObject t=o("sequenceRun",run,"timedTask",true,"taskMinMs",30000,"taskMaxMs",30000);
        TimerStore.beginResult(t,"Finished",true,new JSONArray());assertEquals("task",t.optString("state"));assertFalse(t.has("sequenceRun"));assertEquals("Finished",t.optString("result"));
    }
}
