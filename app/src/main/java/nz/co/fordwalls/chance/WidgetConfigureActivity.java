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
    private String addMode="";
    private RadioGroup modeChoices;private RadioButton widgetMode,shortcutMode;private TextView modeHelp;
    private EditText label,count,sides;private LinearLayout dice;private TextView selection;private Button save;private BaseAdapter adapter;
    private int dp(int n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    private TextView text(String value,int size){TextView v=new TextView(this);v.setText(value);v.setTextColor(0xfff4f7ff);v.setTextSize(size);v.setPadding(0,dp(6),0,dp(6));return v;}
    private EditText field(LinearLayout p,String hint,boolean numeric){EditText v=new EditText(this);v.setSingleLine(true);v.setTextColor(0xfff4f7ff);v.setHintTextColor(0xffaabbd0);v.setHint(hint);v.setContentDescription(hint);if(numeric)v.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);p.addView(v,new LinearLayout.LayoutParams(-1,dp(52)));return v;}
    @Override public void onCreate(Bundle state){
        super.onCreate(state);setResult(RESULT_CANCELED);
        if(!ChanceWidget.supported(this)&&!HomeShortcut.canPin(this)){Toast.makeText(this,"Home-screen additions are unavailable on this device",Toast.LENGTH_LONG).show();finish();return;}
        widgetId=getIntent().getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,AppWidgetManager.INVALID_APPWIDGET_ID);
        if(widgetId!=AppWidgetManager.INVALID_APPWIDGET_ID&&!ChanceWidget.ours(this,widgetId)){finish();return;}
        JSONObject cfg=ChanceWidget.config(this,widgetId);
        if(widgetId!=AppWidgetManager.INVALID_APPWIDGET_ID&&!cfg.has("target")&&!getIntent().hasExtra(ChanceWidget.TARGET)){
            try{JSONObject pending=new JSONObject(TimerStore.prefs(this).getString(HomeAddPolicy.PENDING,"{}"));if(HomeAddPolicy.pendingTarget(pending,System.currentTimeMillis())!=null)cfg=pending;}catch(JSONException ignored){}
        }
        addMode=state==null?"":state.getString("addMode","");
        try{selected=ShortcutTarget.parse(state!=null?state.getString("target"):getIntent().hasExtra(ChanceWidget.TARGET)?getIntent().getStringExtra(ChanceWidget.TARGET):cfg.optJSONObject("target")==null?"":cfg.optJSONObject("target").toString());}catch(IllegalArgumentException ignored){}
        all.addAll(ShortcutTarget.choices(WheelStore.read(this),WheelSequence.read(this),ChanceWidget.timers(this)));
        if(selected!=null&&all.stream().noneMatch(t->t.key().equals(selected.key())))all.add(0,selected);
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(18),dp(12),dp(18),dp(12));root.setBackgroundColor(0xff101925);setContentView(root);
        if(android.os.Build.VERSION.SDK_INT>=30){getWindow().setDecorFitsSystemWindows(false);root.setOnApplyWindowInsetsListener((view,insets)->{android.graphics.Insets edges=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());view.setPadding(dp(18)+edges.left,dp(12)+edges.top,dp(18)+edges.right,dp(12)+edges.bottom);return insets;});root.requestApplyInsets();}
        root.addView(text(widgetId==AppWidgetManager.INVALID_APPWIDGET_ID?"Add to home screen":"Set up widget",25));root.addView(text("Choose what one tap will open.",15));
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
        label=field(root,"Name (optional)",false);label.setFilters(new InputFilter[]{new InputFilter.LengthFilter(60)});label.setText(state!=null?state.getString("label",""):cfg.optString("label",getIntent().getStringExtra(ChanceWidget.LABEL)==null?"":getIntent().getStringExtra(ChanceWidget.LABEL)));
        modeHelp=text("",13);root.addView(modeHelp);modeChoices=new RadioGroup(this);modeChoices.setOrientation(LinearLayout.HORIZONTAL);
        widgetMode=new RadioButton(this);widgetMode.setId(View.generateViewId());widgetMode.setText("Widget");widgetMode.setTextColor(0xfff4f7ff);
        shortcutMode=new RadioButton(this);shortcutMode.setId(View.generateViewId());shortcutMode.setText("Shortcut icon");shortcutMode.setTextColor(0xfff4f7ff);
        modeChoices.addView(widgetMode);modeChoices.addView(shortcutMode);root.addView(modeChoices);
        modeChoices.setOnCheckedChangeListener((group,id)->{addMode=id==shortcutMode.getId()?HomeAddPolicy.SHORTCUT:HomeAddPolicy.WIDGET;updateSaveLabel();});
        count.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_NEXT);sides.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_NEXT);
        label.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);label.setOnEditorActionListener((v,action,event)->{if(action==android.view.inputmethod.EditorInfo.IME_ACTION_DONE){save();return true;}return false;});
        save=new Button(this);save.setAllCaps(false);save.setTextColor(0xff101925);save.setTextSize(16);android.graphics.drawable.GradientDrawable primary=new android.graphics.drawable.GradientDrawable();primary.setColor(0xff62b9ff);primary.setCornerRadius(dp(12));save.setBackground(primary);save.setText(widgetId==AppWidgetManager.INVALID_APPWIDGET_ID?"Add widget":"Save widget");root.addView(save,new LinearLayout.LayoutParams(-1,dp(52)));save.setOnClickListener(v->save());
        search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int f){}public void onTextChanged(CharSequence s,int a,int b,int c){filter(s.toString());}public void afterTextChanged(Editable e){}});
        filter("");refreshSelection();refreshPinOptions();if(state!=null){count.setText(state.getString("count",count.getText().toString()));sides.setText(state.getString("sides",sides.getText().toString()));}
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
    }
    private void filter(String value){shown.clear();String q=value.toLowerCase(Locale.ROOT).trim();for(ShortcutTarget t:all)if((t.name+" "+t.category()).toLowerCase(Locale.ROOT).contains(q))shown.add(t);adapter.notifyDataSetChanged();}
    private void refreshSelection(){selection.setText(selected==null?"Choose a destination":selected.name+" • "+selected.category());save.setEnabled(selected!=null);save.setAlpha(selected==null?.45f:1f);dice.setVisibility(selected!=null&&"dice".equals(selected.kind)?View.VISIBLE:View.GONE);if(selected!=null){count.setText(Integer.toString(selected.count));sides.setText(Integer.toString(selected.sides));}}
    private ShortcutTarget chosen(){if(selected==null)throw new IllegalArgumentException("Choose a destination");if(!"dice".equals(selected.kind))return selected;try{return ShortcutTarget.dice(Integer.parseInt(count.getText().toString()),Integer.parseInt(sides.getText().toString()));}catch(NumberFormatException e){throw new IllegalArgumentException("Enter whole dice counts and sides");}}
    @Override protected void onResume(){super.onResume();if(save!=null)refreshPinOptions();}
    private void updateSaveLabel(){if(save!=null)save.setText(widgetId!=AppWidgetManager.INVALID_APPWIDGET_ID?"Save widget":HomeAddPolicy.SHORTCUT.equals(addMode)?"Add shortcut":HomeAddPolicy.WIDGET.equals(addMode)?"Add widget":"Open home screen");}
    private void refreshPinOptions(){
        if(widgetId!=AppWidgetManager.INVALID_APPWIDGET_ID){modeHelp.setVisibility(View.GONE);modeChoices.setVisibility(View.GONE);updateSaveLabel();return;}
        boolean widgets=ChanceWidget.canPin(this),shortcuts=HomeShortcut.canPin(this);
        addMode=HomeAddPolicy.choose(addMode,widgets,shortcuts);
        modeChoices.setVisibility(widgets&&shortcuts?View.VISIBLE:View.GONE);widgetMode.setVisibility(widgets?View.VISIBLE:View.GONE);shortcutMode.setVisibility(shortcuts?View.VISIBLE:View.GONE);
        if(!HomeAddPolicy.MANUAL.equals(addMode))modeChoices.check(HomeAddPolicy.SHORTCUT.equals(addMode)?shortcutMode.getId():widgetMode.getId());
        modeHelp.setText(widgets&&shortcuts?"Choose a widget or a shortcut icon.":widgets?"Adds a widget for this destination.":shortcuts?"Adds a shortcut icon; widgets use the home-screen picker.":"Use Home → Widgets → FW Chance. Your selection and name will be prefilled.");
        updateSaveLabel();
    }
    private void hideKeyboard(){((android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(label.getWindowToken(),0);label.clearFocus();}
    private void rememberManual(ShortcutTarget target,String name){
        JSONObject pending=HomeAddPolicy.pending(target,name,System.currentTimeMillis());
        if(!TimerStore.prefs(this).edit().putString(HomeAddPolicy.PENDING,pending.toString()).commit())throw new IllegalStateException("Could not remember the selected destination");
    }
    private void openHome(ShortcutTarget target,String name){
        try{rememberManual(target,name);}catch(IllegalStateException e){Toast.makeText(this,e.getMessage(),Toast.LENGTH_LONG).show();return;}hideKeyboard();
        Toast.makeText(this,"Long-press Home → Widgets → FW Chance. Your selection will be ready in setup.",Toast.LENGTH_LONG).show();
        try{startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK));}catch(ActivityNotFoundException e){Toast.makeText(this,"Return to your home screen and open Widgets → FW Chance",Toast.LENGTH_LONG).show();}
    }
    private void fallback(ShortcutTarget target,String name){
        rememberManual(target,name);hideKeyboard();refreshPinOptions();
        AlertDialog.Builder dialog=new AlertDialog.Builder(this).setTitle("Add to home screen").setMessage("The launcher did not accept that home-screen request. A shortcut icon opens the same destination with one tap. You can also add a widget from Home → Widgets → FW Chance; your selection will be prefilled.").setNegativeButton("Cancel",null).setNeutralButton("Open home screen",(d,w)->openHome(target,name));
        if(HomeShortcut.canPin(this))dialog.setPositiveButton("Add shortcut",(d,w)->{try{if(HomeShortcut.request(this,target,name)){Toast.makeText(this,"Confirm Add on your home screen",Toast.LENGTH_LONG).show();finish();}else openHome(target,name);}catch(IllegalArgumentException|IllegalStateException|SecurityException e){openHome(target,name);}});
        dialog.show();
    }
    private void save(){try{
        ShortcutTarget target=chosen();if(!target.available(WheelStore.read(this),WheelSequence.read(this),ChanceWidget.timers(this)))throw new IllegalArgumentException("That destination was removed. Choose another.");
        String name=label.getText().toString().trim();hideKeyboard();
        if(widgetId==AppWidgetManager.INVALID_APPWIDGET_ID){
            addMode=HomeAddPolicy.choose(addMode,ChanceWidget.canPin(this),HomeShortcut.canPin(this));updateSaveLabel();
            if(HomeAddPolicy.MANUAL.equals(addMode)){openHome(target,name);return;}
            boolean requested=HomeAddPolicy.SHORTCUT.equals(addMode)?HomeShortcut.request(this,target,name):ChanceWidget.requestPin(this,target,name);
            if(requested){Toast.makeText(this,"Confirm Add on your home screen",Toast.LENGTH_LONG).show();finish();}else fallback(target,name);
        }else{
            ChanceWidget.save(this,widgetId,target,name);TimerStore.prefs(this).edit().remove(HomeAddPolicy.PENDING).apply();
            setResult(RESULT_OK,new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,widgetId));finish();
        }
    }catch(IllegalArgumentException|IllegalStateException|SecurityException e){Toast.makeText(this,e.getMessage(),Toast.LENGTH_LONG).show();}}
    @Override protected void onSaveInstanceState(Bundle out){super.onSaveInstanceState(out);out.putString("addMode",addMode);if(selected!=null)out.putString("target",selected.json().toString());out.putString("label",label.getText().toString());out.putString("count",count.getText().toString());out.putString("sides",sides.getText().toString());}
}
