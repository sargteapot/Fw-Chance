package nz.co.fordwalls.chance;

/** Duration is based on elapsed time, never on adjustable wall-clock time. */
final class AlarmPolicy {
    static int seconds(String raw){
        try{return Math.max(30,Math.min(600,Integer.parseInt(raw)));}catch(NumberFormatException e){return 120;}
    }
    static int duration(boolean strict,boolean pending,int normal){return strict&&pending?-1:normal;}
    static long deadline(long elapsed,int seconds,boolean test){
        return seconds==-1&&!test?Long.MAX_VALUE:elapsed+Math.max(1,Math.min(600,seconds))*1000L;
    }
    static String taskStatus(boolean hidden,boolean active,String time){
        if(hidden)return active?"Task in progress • Countdown hidden":"Task paused • Off hours • Countdown hidden";
        return active?"Task in progress • "+time+" left":"Task paused • Resumes "+time;
    }
    static String taskNotice(boolean hidden,String result,String completeBy){return result+(hidden?" • Completion countdown hidden":" • Complete by "+completeBy);}
    static String pausedStatus(boolean hidden,String time){return hidden?"Paused":"Paused • "+time;}
    static boolean valid(String current,String expected,boolean silent,boolean muted,boolean active){
        return current!=null&&!current.isEmpty()&&current.equals(expected)&&!silent&&!muted&&active;
    }
}
