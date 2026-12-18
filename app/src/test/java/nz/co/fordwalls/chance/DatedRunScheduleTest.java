package nz.co.fordwalls.chance;

import java.time.*;
import java.util.*;
import org.json.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class DatedRunScheduleTest {
    private static final ZoneId Z=ZoneId.systemDefault();
    private static final long MIN=60000;
    private long at(String date,int minute){return LocalDate.parse(date).atTime(minute/60,minute%60).atZone(Z).toInstant().toEpochMilli();}
    private JSONObject timer(){
        JSONObject t=new JSONObject();TimerStore.put(t,"minMs",MIN);TimerStore.put(t,"maxMs",MIN);TimerStore.put(t,"repeat",true);return t;
    }
    private JSONObject dated(){
        JSONObject t=timer();TimerStore.put(t,"scheduledStart",true);TimerStore.put(t,"startDate","2026-12-20");TimerStore.put(t,"startMinute",420);
        TimerStore.put(t,"runLimited",true);TimerStore.put(t,"runClockEnd",true);TimerStore.put(t,"endDate","2026-12-23");TimerStore.put(t,"endMinute",1080);return t;
    }
    private JSONObject copy(JSONObject t) throws Exception{return new JSONObject(t.toString());}
    @Test public void datedStartAndEndPersistAcrossMultipleDays() throws Exception{
        JSONObject t=dated();long now=at("2026-12-19",0),start=at("2026-12-20",420),end=at("2026-12-23",1080);
        TimerStore.startRun(t,now);assertEquals("scheduled",t.optString("state"));assertEquals(start,t.optLong("startAt"));assertEquals(end,t.optLong("plannedEndAt"));assertEquals(end,TimerStore.displayedClockEnd(t));assertEquals(0,t.optLong("runEnd"));
        t=copy(t);assertFalse(TimerStore.activateScheduled(t,start-1));assertTrue(TimerStore.activateScheduled(t,start+MIN));assertEquals(end,t.optLong("runEnd"));assertEquals(start+MIN,t.optLong("due"));assertEquals(0,t.optLong("plannedEndAt"));
    }
    @Test public void sameDateEndWorksForImmediateStart(){
        JSONObject t=dated();TimerStore.put(t,"scheduledStart",false);TimerStore.put(t,"endDate","2026-12-19");
        TimerStore.startRun(t,at("2026-12-19",420));assertEquals(at("2026-12-19",1080),t.optLong("runEnd"));
    }
    @Test(expected=IllegalArgumentException.class) public void pastStartDoesNotRollToTomorrow(){
        JSONObject t=dated();TimerStore.startRun(t,at("2026-12-20",421));
    }
    @Test(expected=IllegalArgumentException.class) public void endBeforeScheduledStartIsRejected(){
        JSONObject t=dated();TimerStore.put(t,"endDate","2026-12-19");TimerStore.startRun(t,at("2026-12-19",0));
    }
    @Test(expected=IllegalArgumentException.class) public void equalStartAndEndRejected(){
        JSONObject t=dated();TimerStore.put(t,"endDate","2026-12-20");TimerStore.put(t,"endMinute",420);TimerStore.startRun(t,at("2026-12-19",0));
    }
    @Test(expected=IllegalArgumentException.class) public void immediateRunWithPastEndRejected(){
        JSONObject t=dated();TimerStore.put(t,"scheduledStart",false);TimerStore.put(t,"endDate","2026-12-19");TimerStore.startRun(t,at("2026-12-19",1081));
    }
    @Test public void delayedActivationKeepsPastCutoffRatherThanRescheduling() throws Exception{
        JSONObject t=dated();long start=at("2026-12-20",420),end=at("2026-12-23",1080);TimerStore.startRun(t,at("2026-12-19",0));t=copy(t);
        assertTrue(TimerStore.activateScheduled(t,end+MIN));assertEquals(end,t.optLong("runEnd"));assertTrue(TimerStore.runExpired(t,end+MIN));assertTrue(t.optLong("due")>=start+MIN);
    }
    @Test public void startNowKeepsExplicitEndDate(){
        JSONObject t=dated();long now=at("2026-12-19",0),end=at("2026-12-23",1080);TimerStore.startRun(t,now);
        TimerStore.beginRun(t,now+MIN);assertEquals("running",t.optString("state"));assertEquals(end,t.optLong("runEnd"));
    }
    @Test public void scheduledEditChangesEndDateWithoutRearmingStart() throws Exception{
        JSONObject t=dated();long now=at("2026-12-19",0);TimerStore.startRun(t,now);JSONObject edit=copy(t);TimerStore.put(edit,"endDate","2026-12-24");
        TimerStore.applyEdit(t,edit,now+MIN,new JSONArray());
        assertEquals(t.optLong("startAt"),edit.optLong("startAt"));assertEquals(at("2026-12-24",1080),edit.optLong("plannedEndAt"));assertEquals("scheduled",edit.optString("state"));
    }
    @Test public void scheduledEditChangesStartDateWithSameClockTime() throws Exception{
        JSONObject t=dated();long now=at("2026-12-19",0);TimerStore.startRun(t,now);JSONObject edit=copy(t);TimerStore.put(edit,"startDate","2026-12-21");
        TimerStore.applyEdit(t,edit,now+MIN,new JSONArray());assertEquals(at("2026-12-21",420),edit.optLong("startAt"));assertEquals(at("2026-12-23",1080),edit.optLong("plannedEndAt"));
    }
    @Test public void activeEditPreservesEndDateAndPendingDraw() throws Exception{
        JSONObject t=dated();TimerStore.put(t,"scheduledStart",false);long now=at("2026-12-19",0);TimerStore.startRun(t,now);JSONObject edit=copy(t);TimerStore.put(edit,"name","Changed");
        TimerStore.applyEdit(t,edit,now+1000,new JSONArray());assertEquals(t.optLong("runEnd"),edit.optLong("runEnd"));assertEquals(t.optLong("due"),edit.optLong("due"));
        JSONObject extended=copy(edit);TimerStore.put(extended,"endDate","2026-12-24");TimerStore.applyEdit(edit,extended,now+2000,new JSONArray());
        assertEquals(at("2026-12-24",1080),extended.optLong("runEnd"));assertEquals(t.optLong("due"),extended.optLong("due"));
    }
    @Test public void legacyClockEditMigratesToDisplayedDateWithoutMovingRun() throws Exception{
        JSONObject t=dated();t.remove("startDate");t.remove("endDate");TimerStore.put(t,"scheduledStart",false);
        long now=at("2026-12-19",1200),end=at("2026-12-20",1080);TimerStore.startRun(t,now);assertEquals(end,t.optLong("runEnd"));
        JSONObject edit=copy(t);TimerStore.put(edit,"endDate","2026-12-20");TimerStore.applyEdit(t,edit,now+1000,new JSONArray());assertEquals(end,edit.optLong("runEnd"));assertEquals(t.optLong("due"),edit.optLong("due"));
    }
    @Test public void legacyScheduledEditPreservesArmedStart() throws Exception{
        JSONObject t=dated();t.remove("startDate");t.remove("endDate");long now=at("2026-12-19",1200);TimerStore.startRun(t,now);
        long start=at("2026-12-20",420);assertEquals(start,t.optLong("startAt"));
        JSONObject edit=copy(t);TimerStore.put(edit,"startDate","2026-12-20");TimerStore.put(edit,"endDate","2026-12-20");
        TimerStore.applyEdit(t,edit,now+1000,new JSONArray());assertEquals(start,edit.optLong("startAt"));assertEquals(at("2026-12-20",1080),edit.optLong("plannedEndAt"));
    }
    @Test public void dateResolutionHandlesDaylightSavingWithoutRollingDate(){
        ZoneId ny=ZoneId.of("America/New_York");LocalDateTime overlap=LocalDateTime.of(2026,11,1,1,30);
        long first=overlap.toInstant(ZoneOffset.ofHours(-4)).toEpochMilli(),second=overlap.toInstant(ZoneOffset.ofHours(-5)).toEpochMilli();
        assertEquals(first,RunDuration.resolveClock("2026-11-01",first-1000,90,ny,"past"));
        assertEquals(second,RunDuration.resolveClock("2026-11-01",first,90,ny,"past"));
        try{RunDuration.resolveClock("2026-11-01",second,90,ny,"past");fail("Must not roll to tomorrow");}catch(IllegalArgumentException expected){}
    }
    @Test public void invalidDatesCannotSilentlyRoll(){
        for(String date:Arrays.asList("2026-02-30","not-a-date"))try{RunDuration.datedClock(date,420,Z);fail("Invalid date should be rejected");}catch(IllegalArgumentException expected){}
    }
}
