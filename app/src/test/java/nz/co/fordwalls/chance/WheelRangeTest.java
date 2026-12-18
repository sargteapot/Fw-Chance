package nz.co.fordwalls.chance;

import java.util.*;
import org.json.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class WheelRangeTest {
    private JSONObject regular(String raw,boolean remove){
        JSONObject r=new JSONObject();TimerStore.put(r,"id","exercise");TimerStore.put(r,"name","Exercise");TimerStore.put(r,"entries",raw);TimerStore.put(r,"removeWinner",remove);return r;
    }
    @Test public void independentInclusiveDraws(){
        Random rng=new Random(23);Set<Integer> seen=new HashSet<>();
        for(int i=0;i<500;i++){String result=WheelModel.resolveLabel("Do (1-10) squats",rng);int n=Integer.parseInt(result.split(" ")[1]);assertTrue(n>=1&&n<=10);seen.add(n);}
        assertEquals(10,seen.size());
        for(int i=0;i<100;i++){String[] fields=WheelModel.resolveLabel("(-40--1) (-5-4) (5-5)",rng).split(" ");int negative=Integer.parseInt(fields[0]),mixed=Integer.parseInt(fields[1]);assertTrue(negative>=-40&&negative<=-1);assertTrue(mixed>=-5&&mixed<=4);assertEquals("5",fields[2]);}
        assertEquals("Normal label",WheelModel.resolveLabel("Normal label",rng));
    }
    @Test public void olderInvalidOrTrackedLabelIsSafe(){
        for(String label:Arrays.asList("Do (10-1)","Do (balance:-5-4)","Do (quota:1-5)")){
            assertEquals(label,WheelModel.resolveLabel(label,new Random(1)));
            try{WheelModel.validateLabel(label);fail("Should reject invalid range");}catch(IllegalArgumentException expected){}
        }
    }
    @Test public void savedWheelPreservesTemplateAndRemovalIndex(){
        String raw="Do (1-10) squats | 3\nNever selects | 0";
        JSONObject r=regular(raw,true);
        WheelStore.Spin spin=WheelStore.spin(new WheelStore.Choice(r,true),new Random(42));
        assertEquals(spin.result,spin.label);
        assertTrue(spin.label.matches("Do ([1-9]|10) squats"));
        assertEquals("Do (1-10) squats",spin.options.names.get(spin.winner));
        assertEquals(3d,spin.options.weights.get(spin.winner),0d);
        assertEquals(raw,r.optString("entries"));
        assertEquals("0",r.optString("removed"));
        assertFalse(new WheelStore.Choice(r,true).options().ready());
    }
    @Test public void linkedStockNameIsLiteral(){
        JSONObject r=regular("",false);TimerStore.put(r,"collection",true);
        TimerStore.put(r,"items",WheelStore.itemsJson(Arrays.asList(new WheelModel.Item("Toy (1-10)",2,0))));
        WheelStore.Spin spin=WheelStore.spin(new WheelStore.Choice(r,true),new Random(1));
        assertEquals("Toy (1-10)",spin.label);
        assertEquals(1,WheelStore.items(r).get(0).owned);
        assertEquals("Toy (1-10)",WheelStore.items(r).get(0).name);
    }
    @Test public void resolvedRoundIsPersistedAndBecomesTaskWithoutReroll() throws Exception {
        JSONObject r=regular("Do (1-10) squats",false);JSONArray records=new JSONArray().put(r);
        JSONObject t=new JSONObject();TimerStore.put(t,"pendingWheel","exercise");TimerStore.put(t,"wheelName","Exercise");TimerStore.put(t,"spinNames",new JSONArray());
        WheelStore.Spin spin=WheelStore.spin(new WheelStore.Choice(r,true),new Random(7));
        WheelRoundSummary.record(t,spin);t=new JSONObject(t.toString());
        assertEquals(Collections.singletonList(spin.label),WheelRoundSummary.names(t));
        String result=WheelRoundSummary.finish(t,records);
        assertEquals("Exercise\n"+spin.label+"\n\nTotal: 1",result);
        TimerStore.put(t,"timedTask",true);TimerStore.put(t,"taskMinMs",1000);TimerStore.put(t,"taskMaxMs",1000);
        TimerStore.beginResult(t,result,false,records);
        assertEquals(result,t.optString("result"));
        assertFalse(t.optString("result").contains("(1-10)"));
    }
}
