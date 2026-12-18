package nz.co.fordwalls.chance;
import java.util.*;

/** A collection is one alarm target; its eligible direction is chosen only after the target. */
final class WheelAlarmChoice {
    static final int OFF=0,BOTH=1,ADD=2,REMOVE=3;
    static String id(String base,int mode){
        switch(mode){case BOTH:return base+":both";case ADD:return base+":add";case REMOVE:return base+":remove";default:return "";}
    }
    static int mode(String base,Set<String> selections){
        boolean add=selections.contains(id(base,ADD)),remove=selections.contains(id(base,REMOVE));
        if(selections.contains(id(base,BOTH))||add&&remove)return BOTH;
        if(add)return ADD;if(remove)return REMOVE;return OFF;
    }
    static String label(int mode){switch(mode){case BOTH:return "Random Add / Remove";case ADD:return "Add only";case REMOVE:return "Remove only";default:return "Not selected";}}
    /** Inputs are null if the direction is unavailable; a disabled direction is never returned. */
    static <T> List<T> eligibleDirections(int mode,T add,T remove){
        List<T> choices=new ArrayList<>();
        if((mode==BOTH||mode==ADD)&&add!=null)choices.add(add);
        if((mode==BOTH||mode==REMOVE)&&remove!=null)choices.add(remove);
        return choices;
    }
    /** Select the logical wheel uniformly, then its concrete direction uniformly. */
    static <T> T choose(List<List<T>> groups,Random rng){
        List<List<T>> eligible=new ArrayList<>();for(List<T> g:groups)if(!g.isEmpty())eligible.add(g);
        List<T> selected=WheelModel.choose(eligible,rng);return selected==null?null:WheelModel.choose(selected,rng);
    }
}
