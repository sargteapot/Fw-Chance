package nz.co.fordwalls.chance;

import org.json.*;
import org.junit.Test;
import static org.junit.Assert.*;

/** Completion countdown visibility is independent of the actual due timestamp. */
public class TaskCountdownTest {
    private JSONObject task(boolean taskHidden,boolean reminderHidden){
        JSONObject t=new JSONObject();
        TimerStore.put(t,"state","task");TimerStore.put(t,"result","Read pages");TimerStore.put(t,"due",1734567890123L);
        TimerStore.put(t,"taskHidden",taskHidden);TimerStore.put(t,"hidden",reminderHidden);return t;
    }
    @Test public void hiddenTaskStatusNeverRevealsActiveOrPausedTime(){
        assertEquals("Task in progress • Countdown hidden",AlarmPolicy.taskStatus(true,true,"12m 34s"));
        assertEquals("Task paused • Off hours • Countdown hidden",AlarmPolicy.taskStatus(true,false,"6:00 AM"));
        assertEquals("Task in progress • 12m 34s left",AlarmPolicy.taskStatus(false,true,"12m 34s"));
        assertEquals("Task paused • Resumes 6:00 AM",AlarmPolicy.taskStatus(false,false,"6:00 AM"));
    }
    @Test public void notificationHidesDueAndIsIndependentOfReminderSetting() throws Exception {
        JSONObject hidden=new JSONObject(task(true,false).toString());
        assertEquals("Read pages • Completion countdown hidden",TimerStore.alertBody(hidden));
        assertEquals("Read pages • Completion countdown hidden",TimerStore.alertBody(task(true,true)));
        assertTrue(TimerStore.alertBody(task(false,true)).startsWith("Read pages • Complete by "));
        assertEquals(1734567890123L,hidden.optLong("due"));
    }
    @Test public void oldTimersKeepVisibleTaskDeadlineAndNonTaskAlertsHaveNoDeadline(){
        JSONObject t=task(false,true);t.remove("taskHidden");assertTrue(TimerStore.alertBody(t).contains("Complete by "));
        TimerStore.put(t,"taskHidden",true);TimerStore.put(t,"state","waiting");assertEquals("Read pages",TimerStore.alertBody(t));
    }
    @Test public void hiddenTaskStillReceivesRealFixedDeadlineAndPersistedState() throws Exception {
        JSONObject t=new JSONObject();TimerStore.put(t,"timedTask",true);TimerStore.put(t,"taskHidden",true);
        TimerStore.put(t,"taskMinMs",120000);TimerStore.put(t,"taskMaxMs",120000);
        long before=System.currentTimeMillis();TimerStore.beginResult(t,"Read pages",false,new JSONArray());long after=System.currentTimeMillis();
        assertEquals("task",t.optString("state"));long due=t.optLong("due");assertTrue(due>=before+120000&&due<=after+120000);
        JSONObject saved=new JSONObject(t.toString());assertTrue(saved.optBoolean("taskHidden"));assertEquals(due,saved.optLong("due"));
        assertEquals("Read pages • Completion countdown hidden",TimerStore.alertBody(saved));
    }
    @Test public void hiddenRandomDeadlineIsStillDrawnWithinRange(){
        JSONObject t=new JSONObject();TimerStore.put(t,"timedTask",true);TimerStore.put(t,"taskHidden",true);
        TimerStore.put(t,"taskMinMs",120000);TimerStore.put(t,"taskMaxMs",900000);
        for(int i=0;i<30;i++){long before=System.currentTimeMillis();TimerStore.beginResult(t,"Read pages",false,new JSONArray());long after=System.currentTimeMillis();long due=t.optLong("due");assertTrue(due>=before+120000&&due<=after+900000);}
    }
}
