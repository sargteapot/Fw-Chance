package nz.co.fordwalls.chance;

import java.util.*;
import java.time.*;
import org.json.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class RunScheduleTest {
    private static final long MIN=60000;
    private static final ZoneId Z=ZoneId.of("Pacific/Auckland");
    private static long at(ZoneId z,int y,int m,int d,int h,int min){return LocalDateTime.of(y,m,d,h,min).atZone(z).toInstant().toEpochMilli();}
    private JSONObject timer(){
        JSONObject t=new JSONObject();
        TimerStore.put(t,"minMs",3*MIN);TimerStore.put(t,"maxMs",30*MIN);TimerStore.put(t,"repeat",true);
        TimerStore.put(t,"runLimited",true);TimerStore.put(t,"runMinMs",60*MIN);TimerStore.put(t,"runMaxMs",60*MIN);
        return t;
    }
    private JSONObject copy(JSONObject t) throws Exception{return new JSONObject(t.toString());}
    private ActiveHours always(){return new ActiveHours(false,0,0,127,Z);}
    @Test public void adaptiveClampsAndRemainsRandom(){
        Random rng=new Random(13);Set<Long> seen=new HashSet<>();long now=10000000,end=now+5*MIN;
        for(int i=0;i<500;i++){long due=RunDuration.nextDue(now,3*MIN,30*MIN,end,true,always(),rng);assertTrue(due>=now+3*MIN&&due<end);seen.add(due);}
        assertTrue(seen.size()>50);
        assertEquals(end,RunDuration.nextDue(now,6*MIN,30*MIN,end,true,always(),rng));
        assertEquals(now+30*MIN,RunDuration.nextDue(now,30*MIN,30*MIN,end,false,always(),rng));
    }
    @Test public void adaptiveCountsOnlyActiveTimeAndNeverCrossesClosingBoundary(){
        long now=at(Z,2026,12,18,17,55),end=at(Z,2026,12,19,6,3);
        ActiveHours hours=new ActiveHours(true,360,1080,127,Z);Random rng=new Random(17);
        for(int i=0;i<200;i++){long due=RunDuration.nextDue(now,3*MIN,30*MIN,end,true,hours,rng);assertTrue(due<end&&hours.isActive(due));assertTrue(hours.remaining(now,due)>=3*MIN);}
        long closing=at(Z,2026,12,18,18,0);
        assertEquals(closing,RunDuration.nextDue(now,5*MIN,30*MIN,closing,true,hours,rng));
        assertEquals(closing,RunDuration.nextDue(closing-MIN,3*MIN,30*MIN,closing,true,hours,rng));
    }
    @Test public void nextClockHandlesOvernightAndDaylightSaving(){
        long morning=at(Z,2026,12,18,7,0);
        assertEquals(at(Z,2026,12,18,18,0),RunDuration.nextClock(morning,1080,Z));
        assertEquals(at(Z,2026,12,19,6,0),RunDuration.nextClock(morning,360,Z));
        // New Zealand spring-forward skips 02:30; java.time moves it to 03:30.
        assertEquals(at(Z,2026,9,27,3,30),RunDuration.nextClock(at(Z,2026,9,27,1,0),150,Z));
        ZoneId ny=ZoneId.of("America/New_York");
        LocalDateTime overlap=LocalDateTime.of(2026,11,1,1,30);
        long first=overlap.toInstant(ZoneOffset.ofHours(-4)).toEpochMilli(),second=overlap.toInstant(ZoneOffset.ofHours(-5)).toEpochMilli();
        assertEquals(second,RunDuration.nextClock(first,90,ny));
    }
    @Test public void scheduledStartSurvivesReloadAndStartsOnlyWhenDue() throws Exception{
        JSONObject t=timer();ZoneId zone=ZoneId.systemDefault();long now=at(zone,2026,12,18,5,0),start=at(zone,2026,12,18,7,0);
        TimerStore.put(t,"scheduledStart",true);TimerStore.put(t,"startMinute",420);TimerStore.startRun(t,now);
        assertEquals("scheduled",t.optString("state"));assertEquals(start,t.optLong("startAt"));assertEquals(start,t.optLong("due"));assertEquals(0,t.optLong("runEnd"));
        t=copy(t);assertFalse(TimerStore.activateScheduled(t,start-1));assertTrue(TimerStore.activateScheduled(t,start+MIN));
        assertEquals("running",t.optString("state"));assertEquals(start+60*MIN,t.optLong("runEnd"));assertTrue(t.optLong("due")>=start+3*MIN);
        assertFalse(TimerStore.activateScheduled(t,start+2*MIN));
    }
    @Test public void clockEndIsRelativeToScheduledStartAcrossMidnight() throws Exception{
        JSONObject t=timer();ZoneId zone=ZoneId.systemDefault();long now=at(zone,2026,12,18,20,0),start=at(zone,2026,12,18,22,0);
        TimerStore.put(t,"scheduledStart",true);TimerStore.put(t,"startMinute",1320);TimerStore.put(t,"runClockEnd",true);TimerStore.put(t,"endMinute",360);
        TimerStore.startRun(t,now);t=copy(t);TimerStore.activateScheduled(t,start);
        long end=at(zone,2026,12,19,6,0);assertEquals(end,t.optLong("runEnd"));
        TimerStore.pauseRun(t,start+MIN);assertEquals(end,t.optLong("runEnd"));assertTrue(TimerStore.cutoffState(t));
        TimerStore.resumeRun(t,start+5*MIN);assertEquals(end,t.optLong("runEnd"));
        TimerStore.pauseRun(t,end-MIN);TimerStore.resumeRun(t,end+MIN);assertTrue(t.optBoolean("runEnded"));assertEquals("stopped",t.optString("state"));
    }
    @Test public void durationPauseStillFreezesRunAndPendingAlert() throws Exception{
        JSONObject t=timer();TimerStore.startRun(t,10000000);long cutoff=t.optLong("runEnd"),due=t.optLong("due");TimerStore.pauseRun(t,10000000+MIN);
        t=copy(t);TimerStore.resumeRun(t,10000000+11*MIN);assertEquals(cutoff+10*MIN,t.optLong("runEnd"));assertEquals(due+10*MIN,t.optLong("due"));
    }
    @Test public void finalIsClaimedOnceAndCannotRepeat() throws Exception{
        JSONObject t=timer();long now=System.currentTimeMillis();TimerStore.startRun(t,now);long end=t.optLong("runEnd");
        TimerStore.put(t,"runFinalAlert",true);assertFalse(TimerStore.claimFinal(t,end-1));assertTrue(TimerStore.claimFinal(t,end));
        t=copy(t);assertFalse(TimerStore.claimFinal(t,end+1000));assertTrue(t.optBoolean("runEnded"));
        // Even a clock adjustment backwards cannot restart the final round.
        TimerStore.repeatOrStop(t,new JSONArray());assertEquals("stopped",t.optString("state"));
    }
    @Test public void finalRespectsOffHoursPauseAndOpenRound(){
        JSONObject t=timer();ZoneId zone=ZoneId.systemDefault();long now=at(zone,2026,12,18,17,0);
        TimerStore.put(t,"activeHours",true);TimerStore.put(t,"activeFrom",360);TimerStore.put(t,"activeTo",1080);TimerStore.put(t,"runFinalAlert",true);
        TimerStore.startRun(t,now);assertFalse(TimerStore.finalEligible(t,now+60*MIN)); // closing time is exclusive
        long end=now+10*MIN;TimerStore.put(t,"runEnd",end);assertTrue(TimerStore.finalEligible(t,end));
        for(String state:Arrays.asList("task","wheel","waiting","paused","stopped","scheduled")){TimerStore.put(t,"state",state);assertFalse(TimerStore.finalEligible(t,end));}
    }
    @Test public void ordinaryEditPreservesDrawCutoffAndHiddenSettings() throws Exception{
        JSONObject old=timer();TimerStore.put(old,"hidden",true);TimerStore.put(old,"taskHidden",true);TimerStore.startRun(old,10000000);
        JSONObject edit=copy(old);TimerStore.put(edit,"minMs",10*MIN);TimerStore.put(edit,"maxMs",20*MIN);TimerStore.put(edit,"name","Edited");TimerStore.put(edit,"hidden",false);TimerStore.put(edit,"taskHidden",false);
        TimerStore.applyEdit(old,edit,10001000,new JSONArray());
        assertEquals(old.optLong("due"),edit.optLong("due"));assertEquals(old.optLong("runEnd"),edit.optLong("runEnd"));assertEquals("running",edit.optString("state"));assertTrue(edit.optBoolean("hidden"));assertTrue(edit.optBoolean("taskHidden"));assertEquals(10*MIN,edit.optLong("minMs"));
        assertNotEquals(old.optString("generation"),edit.optString("generation"));
    }
    @Test public void changingEndRuleKeepsNextAlarmUnlessAdaptiveNeedsToFit() throws Exception{
        JSONObject old=timer();TimerStore.startRun(old,10000000);TimerStore.put(old,"due",10000000+10*MIN);
        JSONObject edit=copy(old);TimerStore.put(edit,"runMinMs",5*MIN);TimerStore.put(edit,"runMaxMs",5*MIN);TimerStore.put(edit,"runAdaptive",true);
        long now=10001000;TimerStore.applyEdit(old,edit,now,new JSONArray());
        assertEquals(now+5*MIN,edit.optLong("runEnd"));assertTrue(edit.optLong("due")>=now+3*MIN&&edit.optLong("due")<edit.optLong("runEnd"));
    }
    @Test public void stoppedEditDoesNotStartAndMayChangeHidden() throws Exception{
        JSONObject old=timer();TimerStore.put(old,"state","stopped");TimerStore.put(old,"hidden",true);JSONObject edit=copy(old);TimerStore.put(edit,"hidden",false);TimerStore.applyEdit(old,edit,10000000,new JSONArray());assertEquals("stopped",edit.optString("state"));assertFalse(edit.optBoolean("hidden"));assertEquals(0,edit.optLong("due"));
    }
    @Test public void pausedAndScheduledEditsKeepStateAndClock() throws Exception{
        JSONObject old=timer();TimerStore.startRun(old,10000000);TimerStore.pauseRun(old,10001000);
        JSONObject edit=copy(old);TimerStore.put(edit,"name","Changed");TimerStore.applyEdit(old,edit,10002000,new JSONArray());assertEquals("paused",edit.optString("state"));assertEquals(old.optLong("remaining"),edit.optLong("remaining"));assertEquals(old.optLong("runRemaining"),edit.optLong("runRemaining"));
        TimerStore.put(old,"scheduledStart",true);TimerStore.startRun(old,10000000);edit=copy(old);TimerStore.applyEdit(old,edit,10002000,new JSONArray());assertEquals("scheduled",edit.optString("state"));assertEquals(old.optLong("startAt"),edit.optLong("startAt"));
    }
    @Test(expected=IllegalArgumentException.class) public void inFlightTaskCannotBeEdited() throws Exception{
        JSONObject old=timer();TimerStore.put(old,"state","task");TimerStore.applyEdit(old,copy(old),10000000,new JSONArray());
    }
}
