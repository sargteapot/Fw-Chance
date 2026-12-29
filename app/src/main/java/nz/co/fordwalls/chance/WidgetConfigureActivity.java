package nz.co.fordwalls.chance;

import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.graphics.Color;
import android.os.Bundle;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import org.json.*;

public class WidgetConfigureActivity extends Activity {
    private int widgetId=AppWidgetManager.INVALID_APPWIDGET_ID;private ShortcutTarget selected;
    private final List<ShortcutTarget> all=new ArrayList<>(),shown=new ArrayList<>();
    private EditText label,count,sides;private LinearLayout dice;private TextView selection;private Button save;private BaseAdapter adapter;
    private int dp(int n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    private TextView text(String value,int size){TextView v=new TextView(this);v.setText(value);v.setTextColor(0xfff4f7ff);v.setTextSize(size);v.setPadding(0,dp(6),0,dp(6));return v;}
    private EditText field(LinearLayout p,String hint,boolean numeric){EditText v=new EditText(this);v.setSingleLine(true);v.setTextColor(0xfff4f7ff);v.setHintTextColor(0xffaabbd0);v.setHint(hint);v.setContentDescription(hint);if(numeric)v.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);p.addView(v,new LinearLayout.LayoutParams(-1,dp(52)));return v;}
    @Override public void onCreate(Bundle state){
        super.onCreate(state);setResult(RESULT_CANCELED);
        if(!ChanceWidget.supported(this)){Toast.makeText(this,"Home-screen widgets are unavailable on this device",Toast.LENGTH_LONG).show();finish();return;}
        widgetId=getIntent().getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,AppWidgetManager.INVALID_APPWIDGET_ID);
        if(widgetId!=AppWidgetManager.INVALID_APPWIDGET_ID&&!ChanceWidget.ours(this,widgetId)){finish();return;}
        JSONObject cfg=ChanceWidget.config(this,widgetId);
        try{selected=ShortcutTarget.parse(state!=null?state.getString("target"):getIntent().hasExtra(ChanceWidget.TARGET)?getIntent().getStringExtra(ChanceWidget.TARGET):cfg.optJSONObject("target")==null?"":cfg.optJSONObject("target").toString());}catch(IllegalArgumentException ignored){}
        all.addAll(ShortcutTarget.choices(WheelStore.read(this),WheelSequence.read(this),ChanceWidget.timers(this)));
        if(selected!=null&&all.stream().noneMatch(t->t.key().equals(selected.key())))all.add(0,selected);
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(18),dp(12),dp(18),dp(12));root.setBackgroundColor(0xff101925);setContentView(root);
        if(android.os.Build.VERSION.SDK_INT>=30){getWindow().setDecorFitsSystemWindows(false);root.setOnApplyWindowInsetsListener((view,insets)->{android.graphics.Insets edges=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());view.setPadding(dp(18)+edges.left,dp(12)+edges.top,dp(18)+edges.right,dp(12)+edges.bottom);return insets;});root.requestApplyInsets();}
        root.addView(text(widgetId==AppWidgetManager.INVALID_APPWIDGET_ID?"Add FW Chance widget":"Set up widget",25));root.addView(text("Choose what one tap will open.",15));
        EditText search=field(root,"Search tools, wheels, sequences or timers",false);
        ListView list=new ListView(this);list.setDividerHeight(dp(1));root.addView(list,new LinearLayout.LayoutParams(-1,0,1));
        adapter=new BaseAdapter(){public int getCount(){return shown.size();}public Object getItem(int i){return shown.get(i);}public long getItemId(int i){return i;}
            public View getView(int i,View old,ViewGroup parent){ShortcutTarget target=shown.get(i);LinearLayout row=new LinearLayout(WidgetConfigureActivity.this);row.setOrientation(LinearLayout.VERTICAL);row.setPadding(dp(10),dp(5),dp(10),dp(5));row.setBackgroundColor(selected!=null&&selected.key().equals(target.key())?0xff244862:0xff19283a);row.addView(text(target.name,16));TextView category=text(target.category(),12);category.setTextColor(0xffaabbd0);row.addView(category);return row;}};
        list.setAdapter(adapter);list.setOnItemClickListener((p,v,i,id)->{selected=shown.get(i);refreshSelection();adapter.notifyDataSetChanged();});
        selection=text("Choose a destination",15);root.addView(selection);
        dice=new LinearLayout(this);dice.setOrientation(LinearLayout.HORIZONTAL);root.addView(dice);
        LinearLayout left=new LinearLayout(this),right=new LinearLayout(this);left.setOrientation(LinearLayout.VERTICAL);right.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMarginEnd(dp(8));dice.addView(left,lp);dice.addView(right,new LinearLayout.LayoutParams(0,-2,1));
        left.addView(text("Number of dice",13));right.addView(text("Sides per die",13));count=field(left,"Number of dice",true);sides=field(right,"Sides per die",true);
        label=field(root,"Widget name (optional)",false);label.setFilters(new InputFilter[]{new InputFilter.LengthFilter(60)});label.setText(state!=null?state.getString("label",""):cfg.optString("label",getIntent().getStringExtra(ChanceWidget.LABEL)==null?"":getIntent().getStringExtra(ChanceWidget.LABEL)));
        count.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_NEXT);sides.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_NEXT);
        label.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);label.setOnEditorActionListener((v,action,event)->{if(action==android.view.inputmethod.EditorInfo.IME_ACTION_DONE){save();return true;}return false;});
        save=new Button(this);save.setText(widgetId==AppWidgetManager.INVALID_APPWIDGET_ID?"Add widget":"Save widget");root.addView(save,new LinearLayout.LayoutParams(-1,dp(52)));save.setOnClickListener(v->save());
        search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int f){}public void onTextChanged(CharSequence s,int a,int b,int c){filter(s.toString());}public void afterTextChanged(Editable e){}});
        filter("");refreshSelection();if(state!=null){count.setText(state.getString("count",count.getText().toString()));sides.setText(state.getString("sides",sides.getText().toString()));}
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
    }
    private void filter(String value){shown.clear();String q=value.toLowerCase(Locale.ROOT).trim();for(ShortcutTarget t:all)if((t.name+" "+t.category()).toLowerCase(Locale.ROOT).contains(q))shown.add(t);adapter.notifyDataSetChanged();}
    private void refreshSelection(){selection.setText(selected==null?"Choose a destination":selected.name+" • "+selected.category());save.setEnabled(selected!=null);dice.setVisibility(selected!=null&&"dice".equals(selected.kind)?View.VISIBLE:View.GONE);if(selected!=null){count.setText(Integer.toString(selected.count));sides.setText(Integer.toString(selected.sides));}}
    private ShortcutTarget chosen(){if(selected==null)throw new IllegalArgumentException("Choose a destination");if(!"dice".equals(selected.kind))return selected;try{return ShortcutTarget.dice(Integer.parseInt(count.getText().toString()),Integer.parseInt(sides.getText().toString()));}catch(NumberFormatException e){throw new IllegalArgumentException("Enter whole dice counts and sides");}}
    private void save(){try{
        ShortcutTarget target=chosen();if(!target.available(WheelStore.read(this),WheelSequence.read(this),ChanceWidget.timers(this)))throw new IllegalArgumentException("That destination was removed. Choose another.");
        String name=label.getText().toString().trim();
        if(widgetId==AppWidgetManager.INVALID_APPWIDGET_ID){
            if(ChanceWidget.requestPin(this,target,name)){Toast.makeText(this,"Confirm Add on your home screen",Toast.LENGTH_LONG).show();finish();}
            else new AlertDialog.Builder(this).setTitle("Add from your home screen").setMessage("Long-press an empty area of your home screen, choose Widgets, then FW Chance. Choose this destination during setup.").setPositiveButton("OK",null).show();
        }else{ChanceWidget.save(this,widgetId,target,name);setResult(RESULT_OK,new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,widgetId));finish();}
    }catch(IllegalArgumentException|IllegalStateException e){Toast.makeText(this,e.getMessage(),Toast.LENGTH_LONG).show();}}
    @Override protected void onSaveInstanceState(Bundle out){super.onSaveInstanceState(out);if(selected!=null)out.putString("target",selected.json().toString());out.putString("label",label.getText().toString());out.putString("count",count.getText().toString());out.putString("sides",sides.getText().toString());}
}
