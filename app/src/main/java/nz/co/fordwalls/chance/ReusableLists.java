package nz.co.fordwalls.chance;

import java.util.*;

/** Portable list snapshots; loading a copy never changes its source. */
final class ReusableLists {
    static final class Source {
        final String name,kind;final int mode;final List<Picker.Item> items;
        String wheelEntries;
        Source(String name,String kind,int mode,List<Picker.Item> items){
            this.name=name;this.kind=kind;this.mode=mode;this.items=new ArrayList<>(items);
        }
        String label(){return name+" • "+kind+" ("+items.size()+")";}
        void validateSize(int max){if(items.isEmpty()||items.size()>max)throw new IllegalArgumentException("This tool accepts 1–"+max+" entries");}
        String plain(int max){validateSize(max);ArrayList<String> names=new ArrayList<>();for(Picker.Item item:items)names.add(item.label);return String.join("\n",names);}
        String wheel(){
            validateSize(WheelModel.MAX);if(wheelEntries!=null)return wheelEntries;ArrayList<String> lines=new ArrayList<>();
            for(Picker.Item item:items){
                if(item.label.contains("|"))throw new IllegalArgumentException("Wheel labels cannot contain |. Edit the source list first.");
                double weight=mode==Picker.STOCK?item.stock:mode==Picker.WEIGHTED?item.weight:1;
                lines.add(item.label+(weight==1?"":" | "+Picker.weightText(weight)));
            }
            return String.join("\n",lines);
        }
        List<WheelModel.Item> collection(){
            validateSize(WheelModel.MAX);List<WheelModel.Item> out=new ArrayList<>();
            for(Picker.Item item:items){long total=mode==Picker.STOCK?item.initial:1;if(total==0)throw new IllegalArgumentException("Collection items need at least one copy. Edit the source list first.");
                // Import the configured supply as a new collection; no ownership/consumption state is shared.
                out.add(new WheelModel.Item(item.label,total,0));}
            CollectionEntries.validate(out);return out;
        }
    }
    static Source plain(String name,String raw){ArrayList<Picker.Item> items=new ArrayList<>();for(String line:Chance.lines(raw))items.add(new Picker.Item(line));return new Source(name,"Teams / Shuffle list",Picker.EQUAL,items);}
    static Source wheel(String name,String raw){
        ArrayList<Picker.Item> items=new ArrayList<>();
        for(String line:Chance.lines(raw)){WheelModel.Entry e=new WheelModel.Entry(line);items.add(new Picker.Item(e.label,e.weight,1,1));}
        Source source=new Source(name,"Wheel list",Picker.WEIGHTED,items);source.wheelEntries=raw;return source;
    }
    static Source collection(String name,List<WheelModel.Item> inventory){
        ArrayList<Picker.Item> items=new ArrayList<>();
        for(WheelModel.Item item:inventory)items.add(new Picker.Item(item.name,1,item.total,item.total));
        return new Source(name,"Collection (all copies)",Picker.STOCK,items);
    }
}
