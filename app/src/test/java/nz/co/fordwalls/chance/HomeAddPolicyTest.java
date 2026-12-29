package nz.co.fordwalls.chance;

import org.json.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class HomeAddPolicyTest {
    @Test public void launcherWithoutWidgetPinOffersWorkingShortcutRoute(){assertEquals(HomeAddPolicy.SHORTCUT,HomeAddPolicy.choose("",false,true));assertEquals(HomeAddPolicy.SHORTCUT,HomeAddPolicy.choose(HomeAddPolicy.WIDGET,false,true));}
    @Test public void supportedTypeChoiceIsRetainedAndCapabilitiesAreRechecked(){assertEquals(HomeAddPolicy.WIDGET,HomeAddPolicy.choose("",true,true));assertEquals(HomeAddPolicy.SHORTCUT,HomeAddPolicy.choose(HomeAddPolicy.SHORTCUT,true,true));assertEquals(HomeAddPolicy.WIDGET,HomeAddPolicy.choose(HomeAddPolicy.SHORTCUT,true,false));}
    @Test public void noDirectPinSupportUsesManualPicker(){assertEquals(HomeAddPolicy.MANUAL,HomeAddPolicy.choose("",false,false));assertEquals(HomeAddPolicy.MANUAL,HomeAddPolicy.choose(HomeAddPolicy.SHORTCUT,false,false));}
    @Test public void manualPickerCarriesSpecificSequenceAndNameAcrossRelaunch() throws Exception {
        ShortcutTarget target=new ShortcutTarget("sequence","sequence-fun","fun");JSONObject pending=HomeAddPolicy.pending(target,"fun",1000);String before=pending.toString();
        JSONObject restored=new JSONObject(before);ShortcutTarget selected=HomeAddPolicy.pendingTarget(restored,2000);
        assertNotNull(selected);assertEquals("sequence",selected.kind);assertEquals("sequence-fun",selected.id);assertEquals("fun",restored.optString("label"));assertEquals(before,pending.toString());
    }
    @Test public void expiredOrClockReversedPrefillIsNotReused(){JSONObject pending=HomeAddPolicy.pending(ShortcutTarget.tool("Dice"),"Dice",1000);assertNotNull(HomeAddPolicy.pendingTarget(pending,1000+HomeAddPolicy.PENDING_LIFETIME_MS));assertNull(HomeAddPolicy.pendingTarget(pending,1001+HomeAddPolicy.PENDING_LIFETIME_MS));assertNull(HomeAddPolicy.pendingTarget(pending,999));}
    @Test public void malformedPendingSelectionDoesNotBlockFreshSetup(){assertNull(HomeAddPolicy.pendingTarget(null,1000));assertNull(HomeAddPolicy.pendingTarget(new JSONObject(),1000));assertNull(HomeAddPolicy.pendingTarget(WheelSequence.obj("createdAt",1000,"target",WheelSequence.obj("kind","delete","id","all")),1001));}
    @Test public void customDiceSettingsAndOptionalTitleSurviveManualCarryover() throws Exception {JSONObject pending=new JSONObject(HomeAddPolicy.pending(ShortcutTarget.dice(3,20),"   My dice   ",1000).toString());ShortcutTarget selected=HomeAddPolicy.pendingTarget(pending,2000);assertEquals(3,selected.count);assertEquals(20,selected.sides);assertEquals("My dice",pending.optString("label"));}
}
