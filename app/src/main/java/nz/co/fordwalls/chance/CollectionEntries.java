package nz.co.fordwalls.chance;

import java.util.*;

/** Validates and appends collection entries atomically. */
final class CollectionEntries {
    static List<WheelModel.Item> put(List<WheelModel.Item> existing,int index,WheelModel.Item item){
        if(index<-1||index>=existing.size())throw new IllegalArgumentException("Item is no longer available");
        List<WheelModel.Item> next=new ArrayList<>(existing);
        if(index<0)next.add(item);else next.set(index,item);
        validate(next);return next;
    }
    static void validate(List<WheelModel.Item> items){
        if(items.size()>WheelModel.MAX)throw new IllegalArgumentException("Maximum "+WheelModel.MAX+" collection items");
        Set<String> unique=new HashSet<>();
        for(WheelModel.Item i:items)if(!unique.add(i.name.toLowerCase(Locale.ROOT)))throw new IllegalArgumentException("Duplicate item: "+i.name+". Edit the existing item to change its quantity.");
    }
    static List<WheelModel.Item> append(List<WheelModel.Item> existing,String raw){
        List<WheelModel.Item> next=new ArrayList<>(existing);
        for(String line:raw.split("\\r?\\n")){
            if(line.trim().isEmpty())continue;
            String[] p=line.split("\\|",-1);if(p.length>3)throw new IllegalArgumentException("Use item | total | owned on each line");
            long total=p.length>1&&!p[1].trim().isEmpty()?Picker.stock(p[1]):1;
            long owned=p.length>2&&!p[2].trim().isEmpty()?Picker.stock(p[2]):0;
            next.add(new WheelModel.Item(p[0],total,owned));
            if(next.size()>WheelModel.MAX)throw new IllegalArgumentException("Maximum "+WheelModel.MAX+" collection items");
        }
        if(next.size()==existing.size())throw new IllegalArgumentException("Enter at least one item");
        validate(next);return next;
    }
}
