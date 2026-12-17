package nz.co.fordwalls.chance;
import android.content.*;
public class AlarmReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c,Intent i){
        if(TimerStore.FIRE.equals(i.getAction()))TimerStore.fire(c,i.getStringExtra("id"),i.getStringExtra("generation"));
        else if(TimerStore.ACTION.equals(i.getAction()))TimerStore.command(c,i.getStringExtra("id"),i.getStringExtra("event"),i.getStringExtra("command"));
        else TimerStore.restore(c, Intent.ACTION_BOOT_COMPLETED.equals(i.getAction()));
    }
}
