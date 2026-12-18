package nz.co.fordwalls.chance;

import java.util.*;
import org.json.*;

/** Each timer owns its tool settings and any finite deck/stock; no mutation of standalone tools. */
final class TimerTool {
    static String type(JSONObject t){return t.optString("toolMode","");}
    static boolean enabled(JSONObject t){return AlarmTools.index(type(t))>=0;}
    static List<Picker.Item> items(JSONArray a){
        List<Picker.Item> out=new ArrayList<>();if(a==null)return out;
        for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o==null)continue;
            long stock=o.optLong("stock",1);out.add(new Picker.Item(o.optString("label"),o.optDouble("weight",1),stock,o.optLong("initial",stock)));
        }return out;
    }
    static JSONArray json(List<Picker.Item> items){
        JSONArray a=new JSONArray();for(Picker.Item i:items){JSONObject o=new JSONObject();TimerStore.put(o,"label",i.label);TimerStore.put(o,"weight",i.weight);TimerStore.put(o,"stock",i.stock);TimerStore.put(o,"initial",i.initial);a.put(o);}return a;
    }
    static long pickerAvailable(List<Picker.Item> items,int mode,boolean unique){
        if(mode==Picker.STOCK)return Picker.stockTotal(items);
        long n=0;for(Picker.Item i:items)if(mode==Picker.EQUAL||i.weight>0)n++;
        return n==0?0:unique?n:Picker.MAX_ITEMS;
    }
    static boolean finite(JSONObject t){return "cards".equals(type(t))&&!t.optBoolean("toolFreshDeck",true)||"picker".equals(type(t))&&t.optInt("toolPickMode")==Picker.STOCK;}
    static ArrayList<String> deck(JSONObject t){return Deck.restore(t.optString("toolDeck"),t.optBoolean("toolJokers"));}
    static long available(JSONObject t){
        switch(type(t)){
            case "cards":return t.optBoolean("toolFreshDeck",true)?(t.optBoolean("toolJokers")?54:52):deck(t).size();
            case "picker":return pickerAvailable(items(t.optJSONArray("toolItems")),t.optInt("toolPickMode"),t.optBoolean("toolUnique",true));
            case "teams":return Chance.lines(t.optString("toolList")).size();
            default:return 1000;
        }
    }
    static boolean exhausted(JSONObject t){return finite(t)&&available(t)==0;}
    static void validate(JSONObject t){
        String type=type(t);int lo=t.optInt("toolMin",1),hi=t.optInt("toolMax",1);
        if(lo<1||hi<lo||hi>AlarmTools.maxCount(type))throw new IllegalArgumentException("Check the tool's minimum and maximum quantity");
        if("dice".equals(type)){int a=t.optInt("toolSidesMin",6),b=t.optInt("toolSidesMax",6);if(a<2||b<a||b>1000000)throw new IllegalArgumentException("Check dice side range");}
        if("cards".equals(type)&&hi>(t.optBoolean("toolJokers")?54:52))throw new IllegalArgumentException("A deck cannot contain that many cards");
        if("picker".equals(type)){List<Picker.Item> items=items(t.optJSONArray("toolItems"));int m=t.optInt("toolPickMode");if(items.isEmpty()||items.size()>Picker.MAX_ITEMS||m<Picker.EQUAL||m>Picker.STOCK)throw new IllegalArgumentException("Add picker items");if(m!=Picker.STOCK&&available(t)<hi)throw new IllegalArgumentException("Not enough selectable items for the maximum pick count");}
        if("shuffle".equals(type)||"teams".equals(type)){List<String> list=Chance.lines(t.optString("toolList"));if("teams".equals(type)&&hi>list.size())throw new IllegalArgumentException("More teams than entries");}
    }
    static void reset(JSONObject t){
        if("cards".equals(type(t)))TimerStore.put(t,"toolDeck",String.join("\n",Deck.shuffled(t.optBoolean("toolJokers"),Chance.RNG)));
        if("picker".equals(type(t))&&t.optInt("toolPickMode")==Picker.STOCK){List<Picker.Item> all=new ArrayList<>();for(Picker.Item i:items(t.optJSONArray("toolItems")))all.add(i.reset());TimerStore.put(t,"toolItems",json(all));}
    }
    static String generate(JSONObject t,Random rng){
        validate(t);String type=type(t);int n=AlarmTools.count(t.optInt("toolMin",1),t.optInt("toolMax",1),available(t),rng);
        if(n<=0)throw new IllegalArgumentException("No stock remaining");
        switch(type){
            case "dice":return AlarmTools.dice(n,(int)Chance.integer(t.optInt("toolSidesMin",6),t.optInt("toolSidesMax",6),rng),rng);
            case "cards":{
                boolean fresh=t.optBoolean("toolFreshDeck",true);ArrayList<String> cards=fresh?Deck.shuffled(t.optBoolean("toolJokers"),rng):deck(t);
                String value=String.join("  ",Deck.draw(cards,n));if(!fresh){TimerStore.put(t,"toolDeck",String.join("\n",cards));value+="\n"+cards.size()+" cards remaining";}return value;
            }
            case "picker":{
                int mode=t.optInt("toolPickMode");Picker.Result result=Picker.draw(items(t.optJSONArray("toolItems")),n,mode,t.optBoolean("toolUnique",true),rng);
                if(mode==Picker.STOCK){TimerStore.put(t,"toolItems",json(result.items));return String.join("\n",result.labels)+"\nStock remaining: "+Picker.stockTotal(result.items);}
                return String.join("\n",result.labels);
            }
            case "coin":return AlarmTools.coin(n,rng);
            case "shuffle":return AlarmTools.list(t.optString("toolList"),0,rng);
            case "teams":return AlarmTools.list(t.optString("toolList"),n,rng);
            case "colours":return AlarmTools.colours(n,rng);
            default:throw new IllegalArgumentException("Unknown tool");
        }
    }
}
