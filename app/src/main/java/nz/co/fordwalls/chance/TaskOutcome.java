package nz.co.fordwalls.chance;

/** Preserve the old visible result format while exposing structured history. */
final class TaskOutcome {
    final String status,task,consequence;
    TaskOutcome(String status,String task,String consequence){this.status=status;this.task=task;this.consequence=consequence;}
    static TaskOutcome legacy(String result){
        boolean failed=result.startsWith("Task failed: "),completed=result.startsWith("Task completed: ");
        if(!failed&&!completed)return null;
        String task=result.substring((failed?"Task failed: ":"Task completed: ").length()),consequence="";
        String marker="\nConsequence: ";int split=task.indexOf(marker);
        if(failed&&split>=0){consequence=task.substring(split+marker.length());task=task.substring(0,split);}
        return new TaskOutcome(failed?"failed":"completed",task,consequence);
    }
}
