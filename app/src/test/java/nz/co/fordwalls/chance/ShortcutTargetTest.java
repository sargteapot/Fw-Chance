package nz.co.fordwalls.chance;

import java.util.*;
import org.json.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class ShortcutTargetTest {
    private JSONObject o(Object... p){return WheelSequence.obj(p);}
    private JSONArray wheels(){return new JSONArray().put(o("id","normal","name","Ordinary wheel","entries","Red\nBlue")).put(o("id","stock","name","Stock","collection",true,"items",new JSONArray()));}
    private JSONArray sequences(){return new JSONArray().put(o("id","sequence","name","Evening sequence"));}
    private JSONArray timers(){return new JSONArray().put(o("id","timer","name","Reminder","state","paused"));}
    @Test public void allMainToolsAndSpecificTargetsAreOffered(){
        List<ShortcutTarget> all=ShortcutTarget.choices(wheels(),sequences(),timers());
        for(String page:ShortcutTarget.TOOLS)assertTrue(page,all.stream().anyMatch(t->t.kind.equals("tool")&&t.id.equals(page)));
        for(String id:Arrays.asList("normal","stock:add","stock:remove","stock:both"))assertTrue(id,all.stream().anyMatch(t->t.kind.equals("wheel")&&t.id.equals(id)));
        assertTrue(all.stream().anyMatch(t->t.kind.equals("sequence")&&t.id.equals("sequence")));assertTrue(all.stream().anyMatch(t->t.kind.equals("timer")&&t.id.equals("timer")));
        assertTrue(all.stream().anyMatch(t->t.kind.equals("dice")&&t.count==2&&t.sides==6));
    }
    @Test public void independentWidgetConfigurationsRoundTrip() throws Exception {
        ShortcutTarget a=new ShortcutTarget("wheel","normal","First wheel"),b=ShortcutTarget.dice(3,20),c=new ShortcutTarget("sequence","sequence","Sequence");
        JSONObject prefs=o("home.widget.10",o("target",a.json(),"label","My wheel"),"home.widget.11",o("target",b.json(),"label",""),"home.widget.12",o("target",c.json(),"label","Evening"));
        prefs=new JSONObject(prefs.toString());assertEquals(a.key(),ShortcutTarget.parse(prefs.getJSONObject("home.widget.10").getJSONObject("target")).key());assertEquals(3,ShortcutTarget.parse(prefs.getJSONObject("home.widget.11").getJSONObject("target")).count);assertEquals(c.key(),ShortcutTarget.parse(prefs.getJSONObject("home.widget.12").getJSONObject("target")).key());
    }
    @Test public void renamedWheelKeepsItsStableTarget(){
        JSONArray wheels=wheels();ShortcutTarget target=new ShortcutTarget("wheel","normal","Old name");TimerStore.put(wheels.optJSONObject(0),"name","New name");assertTrue(target.available(wheels,sequences(),timers()));assertEquals("New name",target.currentName(wheels,sequences(),timers()));assertEquals("New name",ShortcutTarget.widgetTitle("",target,wheels,sequences(),timers()));assertEquals("My label",ShortcutTarget.widgetTitle("My label",target,wheels,sequences(),timers()));
    }
    @Test public void deletedTargetDoesNotSwitchToAnotherObjectAtSameIndex(){
        JSONArray remaining=new JSONArray().put(o("id","different","name","Other wheel","entries","A"));ShortcutTarget target=new ShortcutTarget("wheel","normal","Original");assertFalse(target.available(remaining,sequences(),timers()));assertEquals("normal",target.id);assertFalse(new ShortcutTarget("sequence","gone","Gone").available(wheels(),sequences(),timers()));assertFalse(new ShortcutTarget("timer","gone","Gone").available(wheels(),sequences(),timers()));
    }
    @Test public void diceWidgetsKeepTheirOwnSettingsAndBounds(){
        ShortcutTarget first=ShortcutTarget.dice(1,6),second=ShortcutTarget.dice(3,20);assertNotEquals(first.key(),second.key());ShortcutTarget restored=ShortcutTarget.parse(second.json().toString());assertEquals(3,restored.count);assertEquals(20,restored.sides);assertEquals("3 × D20",restored.name);assertEquals(1000000,ShortcutTarget.dice(100,1000000).sides);
        for(int[] n:new int[][]{{0,6},{101,6},{1,1},{1,1000001}})try{ShortcutTarget.dice(n[0],n[1]);fail(Arrays.toString(n));}catch(IllegalArgumentException expected){}
    }
    @Test public void invalidNavigationKindsAndToolsAreRejected(){
        for(String kind:Arrays.asList("spin","start","command","delete",""))try{new ShortcutTarget(kind,"normal","Name");fail(kind);}catch(IllegalArgumentException expected){}
        try{ShortcutTarget.tool("Delete everything");fail();}catch(IllegalArgumentException expected){}
        for(String json:new String[]{null,"","invalid json"})try{ShortcutTarget.parse(json);fail();}catch(IllegalArgumentException expected){}
    }
    @Test public void onlyMatchingUnfinishedSequenceResumes(){
        ShortcutTarget target=new ShortcutTarget("sequence","sequence","Evening");JSONObject run=o("sequenceId","sequence","session","session","done",false,"spinsLeft",3,"wheelWaitUntil",999999,"wheelWaitHidden",true);
        String before=run.toString();assertTrue(ShortcutTarget.resumeSequence(target,run));assertEquals(before,run.toString());TimerStore.put(run,"done",true);assertFalse(ShortcutTarget.resumeSequence(target,run));TimerStore.put(run,"done",false);TimerStore.put(run,"sequenceId","another");assertFalse(ShortcutTarget.resumeSequence(target,run));assertFalse(ShortcutTarget.resumeSequence(target,null));
    }
    @Test public void buildingAndResolvingTargetsNeverChangesStockOrRuns(){
        JSONArray wheels=wheels(),sequences=sequences(),timers=timers();String before=wheels.toString()+sequences.toString()+timers.toString();
        for(ShortcutTarget t:ShortcutTarget.choices(wheels,sequences,timers)){assertTrue(t.available(wheels,sequences,timers));assertNotNull(t.currentName(wheels,sequences,timers));ShortcutTarget.parse(t.json().toString());}
        assertEquals(before,wheels.toString()+sequences.toString()+timers.toString());
    }
    @Test public void unicodeNamesAndDirectionChoicesRemainDistinct(){
        JSONArray wheels=new JSONArray().put(o("id","a/b?c","name","My wheel — Kaiārahi","entries","A"));ShortcutTarget target=new ShortcutTarget("wheel","a/b?c","Old");assertTrue(ShortcutTarget.parse(target.json().toString()).available(wheels,sequences(),timers()));assertEquals("My wheel — Kaiārahi",target.currentName(wheels,sequences(),timers()));assertNotEquals(new ShortcutTarget("wheel","stock:add","Add").key(),new ShortcutTarget("wheel","stock:remove","Remove").key());
    }
    @Test public void emptyButExistingWheelsRemainNavigable(){ShortcutTarget target=new ShortcutTarget("wheel","stock:remove","Remove");assertTrue(target.available(wheels(),sequences(),timers()));assertTrue(new ShortcutTarget("wheel","stock:both","Both").available(wheels(),sequences(),timers()));assertFalse(new ShortcutTarget("wheel","normal:both","Bad direction").available(wheels(),sequences(),timers()));}
}
