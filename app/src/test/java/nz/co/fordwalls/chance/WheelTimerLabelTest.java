package nz.co.fordwalls.chance;
import java.util.*;
import org.json.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class WheelTimerLabelTest {
    @Test public void visibleLabelUsesActualWaitAndDoesNotDrawAnIndependentNumber(){
        JSONObject record=WheelSequence.obj("id","wait","name","Wait","entries","Wait (X) min | 1 | wait:300000:600000:visible");
        Set<Long> waits=new HashSet<>();for(int i=0;i<200;i++){
            WheelStore.Spin spin=WheelStore.spin(new WheelStore.Choice(record,true),new Random(i));
            assertEquals(0,spin.waitMs%60000);assertTrue(spin.waitMs>=300000&&spin.waitMs<=600000);assertEquals("Wait "+spin.waitMs/60000+" min",spin.label);assertTrue(spin.result.startsWith(spin.label+"\n"));waits.add(spin.waitMs);
        }
        assertEquals(6,waits.size());assertTrue(waits.contains(300000L)&&waits.contains(600000L));
    }
    @Test public void unitSpellingWhitespaceAndCaseArePreserved(){
        assertEquals("Wait 7 min",WheelTimerLabel.render("Wait (X) min",420000,false));
        assertEquals("Wait 7min",WheelTimerLabel.render("Wait (x)min",420000,false));
        assertEquals("Wait 7 MINUTES",WheelTimerLabel.render("Wait ( X ) MINUTES",420000,false));
        assertEquals("Wait 420 seconds",WheelTimerLabel.render("Wait (X) seconds",420000,false));
        assertEquals("Wait 2 hrs",WheelTimerLabel.render("Wait (X) hrs",7200000,false));
        assertEquals("Wait 3 days",WheelTimerLabel.render("Wait (X) days",259200000,false));
    }
    @Test public void fractionsReflectMixedOrFixedDurationsInsteadOfRoundingToWholeMinutes(){
        assertEquals("Wait 1.5 min",WheelTimerLabel.render("Wait (X) min",90000,false));
        assertEquals("Wait 5.016667 min",WheelTimerLabel.render("Wait (X) min",301000,false));
        for(int i=0;i<50;i++){long value=WheelTimerLabel.draw(301000,305000,"Wait (X) min",new Random(i));assertTrue(value>=301000&&value<=305000);assertEquals(0,value%1000);}
    }
    @Test public void allPlaceholdersDescribeTheSameDraw(){assertEquals("Wait 7 min (420 sec)",WheelTimerLabel.render("Wait (X) min ((X) sec)",420000,false));}
    @Test public void hiddenTimerDoesNotDiscloseItsDraw(){
        JSONObject record=WheelSequence.obj("id","wait","name","Wait","entries","Wait (X) min | 1 | wait:300000:600000:hidden");
        WheelStore.Spin spin=WheelStore.spin(new WheelStore.Choice(record,true),new Random(1));assertEquals("Wait ? min",spin.label);assertTrue(spin.result.startsWith("Wait ? min\n"));assertTrue(spin.result.contains("Countdown hidden"));assertFalse(spin.result.contains(Long.toString(spin.waitMs/60000)));
    }
    @Test public void plainAndLinkedLabelsRemainLiteralWithoutATimer(){
        assertEquals("Wait (X) min",WheelTimerLabel.render("Wait (X) min",0,false));
        JSONObject record=WheelSequence.obj("id","plain","name","Plain","entries","Wait (X) min");assertEquals("Wait (X) min",WheelStore.spin(new WheelStore.Choice(record,true),new Random(1)).label);
        JSONObject stock=WheelSequence.obj("id","stock","name","Stock","collection",true,"items",WheelStore.itemsJson(Collections.singletonList(new WheelModel.Item("Wait (X) min",1,0))));assertEquals("Wait (X) min",WheelStore.spin(new WheelStore.Choice(stock,true),new Random(1)).label);
    }
    @Test public void barePlaceholderUsesFullDurationAndOtherParenthesesStayLiteral(){assertEquals("Wait 7m 0s (optional)",WheelTimerLabel.render("Wait (X) (optional)",420000,false));assertEquals("X and (XX) and 7s",WheelTimerLabel.render("X and (XX) and (X)",7000,false));}
    @Test public void rangesWithoutPlaceholderKeepWholeSecondSampling(){Set<Long> values=new HashSet<>();for(int i=0;i<100;i++)values.add(WheelTimerLabel.draw(300000,600000,"Wait (5-10) min",new Random(i)));assertTrue(values.stream().anyMatch(v->v%60000!=0));}
    @Test public void wholeHourAndDayBoundsUseTheirExplicitUnit(){for(int i=0;i<20;i++){assertEquals(0,WheelTimerLabel.draw(3600000,10800000,"Wait (X) hours",new Random(i))%3600000);assertEquals(0,WheelTimerLabel.draw(86400000,259200000,"Wait (X) days",new Random(i))%86400000);}}
    @Test public void persistedLabelAndDeadlineReferToTheSameDraw() throws Exception {
        JSONObject record=WheelSequence.obj("id","wait","name","Wait","entries","Wait (X) min | 1 | respin:2:2;wait:300000:600000:visible");WheelStore.Spin spin=WheelStore.spin(new WheelStore.Choice(record,true),new Random(8));JSONObject run=WheelSequence.obj("pendingWheel","wait","spinsLeft",2);
        WheelRoundSummary.record(run,spin);WheelWait.arm(run,spin,1000);run=new JSONObject(run.toString());assertEquals(spin.waitMs+1000,run.optLong("wheelWaitUntil"));assertEquals("Wait "+spin.waitMs/60000+" min",WheelRoundSummary.names(run).get(0));assertTrue(run.optString("wheelWaitResult").startsWith(spin.label+"\n"));
    }
}
