package com.streambrowser.mobile;

import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.text.*;
import android.text.format.DateUtils;
import android.view.*;
import android.widget.*;
import java.util.*;

/** Full-screen history with Watched / Browsing tabs, search, resume progress and delete. */
final class HistoryScreen extends Dialog {
 interface Actions {void open(HistoryStore.Entry entry,boolean watched);}
 private final HistoryStore store;
 private final Actions actions;
 private final List<HistoryStore.Entry> shown=new ArrayList<>();
 private final TextView[] tabs=new TextView[2];
 private EditText search;
 private TextView empty;
 private String kind=HistoryStore.WATCHED;
 private BaseAdapter adapter;

 HistoryScreen(Context context,HistoryStore store,Actions actions){
  super(context,android.R.style.Theme_Material_NoActionBar);this.store=store;this.actions=actions;
  LinearLayout root=new LinearLayout(context);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(0xff0a101b);root.setFitsSystemWindows(true);setContentView(root);

  LinearLayout header=new LinearLayout(context);header.setGravity(Gravity.CENTER_VERTICAL);header.setPadding(dp(8),dp(10),dp(8),dp(6));root.addView(header);
  ImageButton back=new ImageButton(context);back.setImageResource(R.drawable.player_back);back.setBackgroundColor(Color.TRANSPARENT);back.setPadding(dp(14),dp(14),dp(14),dp(14));back.setContentDescription("Close history");back.setScaleType(ImageView.ScaleType.FIT_CENTER);back.setOnClickListener(v->dismiss());header.addView(back,new LinearLayout.LayoutParams(dp(52),dp(52)));
  TextView heading=text("History",22,0xffeff5ff);heading.setTypeface(Typeface.DEFAULT_BOLD);header.addView(heading,new LinearLayout.LayoutParams(0,-2,1));
  TextView clear=text("Clear all",14,0xff93c5fd);clear.setPadding(dp(14),dp(14),dp(14),dp(14));header.addView(clear);
  clear.setOnClickListener(v->new AlertDialog.Builder(context).setTitle(kind.equals(HistoryStore.WATCHED)?"Clear watched videos?":"Clear browsing history?")
    .setPositiveButton("Clear",(d,w)->{store.clear(kind);refresh();}).setNegativeButton("Cancel",null).show());

  LinearLayout bar=new LinearLayout(context);bar.setPadding(dp(16),0,dp(16),dp(10));root.addView(bar);
  String[] names={"Watched","Browsing"};
  for(int i=0;i<2;i++){
   final int index=i;TextView tab=text(names[i],15,0xffeff5ff);tab.setGravity(Gravity.CENTER);tabs[i]=tab;
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(48),1);if(i>0)lp.leftMargin=dp(10);bar.addView(tab,lp);
   tab.setOnClickListener(v->{kind=index==0?HistoryStore.WATCHED:HistoryStore.PAGES;refresh();});
  }
  search=new EditText(context);search.setSingleLine(true);search.setHint("Search history");search.setHintTextColor(0xff90a1b8);search.setTextColor(0xffeff5ff);search.setTextSize(15);search.setPadding(dp(16),0,dp(16),0);search.setBackground(shape(0xff1b2c42,24));
  LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(-1,dp(50));sp.setMargins(dp(16),0,dp(16),dp(8));root.addView(search,sp);
  search.addTextChangedListener(new TextWatcher(){
   public void beforeTextChanged(CharSequence s,int a,int b,int c){}
   public void onTextChanged(CharSequence s,int a,int b,int c){refresh();}
   public void afterTextChanged(Editable e){}
  });

  empty=text("Nothing here yet",15,0xff90a1b8);empty.setGravity(Gravity.CENTER);root.addView(empty,new LinearLayout.LayoutParams(-1,dp(120)));
  ListView list=new ListView(context);list.setDivider(null);root.addView(list,new LinearLayout.LayoutParams(-1,0,1));
  adapter=new BaseAdapter(){
   public int getCount(){return shown.size();}
   public Object getItem(int i){return shown.get(i);}
   public long getItemId(int i){return i;}
   public View getView(int i,View reuse,ViewGroup parent){return row(shown.get(i));}
  };
  list.setAdapter(adapter);
  list.setOnItemClickListener((p,v,i,id)->{HistoryStore.Entry e=shown.get(i);boolean watched=kind.equals(HistoryStore.WATCHED);dismiss();actions.open(e,watched);});
  list.setOnItemLongClickListener((p,v,i,id)->{HistoryStore.Entry e=shown.get(i);
   new AlertDialog.Builder(context).setTitle("Remove from history?").setMessage(title(e)).setPositiveButton("Remove",(d,w)->{store.remove(kind,e);refresh();}).setNegativeButton("Cancel",null).show();return true;});
  refresh();
 }
 private void refresh(){
  for(int i=0;i<2;i++)tabs[i].setBackground(shape((i==0)==kind.equals(HistoryStore.WATCHED)?0xff2b5181:0xff142237,24));
  String q=search.getText().toString().trim().toLowerCase(Locale.ROOT);
  shown.clear();
  for(HistoryStore.Entry e:store.list(kind))if(q.isEmpty()||(e.title+" "+e.url).toLowerCase(Locale.ROOT).contains(q))shown.add(e);
  empty.setVisibility(shown.isEmpty()?View.VISIBLE:View.GONE);
  adapter.notifyDataSetChanged();
 }
 private static String title(HistoryStore.Entry e){return e.title.isEmpty()?e.url:e.title;}
 private View row(HistoryStore.Entry e){
  Context c=getContext();
  LinearLayout outer=new LinearLayout(c);outer.setPadding(dp(16),dp(5),dp(16),dp(5));
  LinearLayout card=new LinearLayout(c);card.setOrientation(LinearLayout.VERTICAL);card.setPadding(dp(16),dp(14),dp(16),dp(14));card.setBackground(shape(0xff142237,16));outer.addView(card,new LinearLayout.LayoutParams(-1,-2));
  TextView name=text(title(e),15,0xffeff5ff);name.setMaxLines(2);name.setEllipsize(TextUtils.TruncateAt.END);card.addView(name);
  Uri uri=Uri.parse(e.url);
  String from="content".equals(uri.getScheme())?"On this phone":"magnet".equals(uri.getScheme())?"Torrent":uri.getHost()==null?e.url:uri.getHost();
  String when=e.time==0?"":" · "+DateUtils.getRelativeTimeSpanString(e.time,System.currentTimeMillis(),DateUtils.MINUTE_IN_MILLIS);
  String at=kind.equals(HistoryStore.WATCHED)&&e.duration>0?" · "+MediaFiles.time(e.position)+" / "+MediaFiles.time(e.duration):"";
  TextView info=text(from+when+at,12,0xff90a1b8);info.setSingleLine(true);info.setPadding(0,dp(4),0,0);card.addView(info);
  if(kind.equals(HistoryStore.WATCHED)&&e.duration>0){
   ProgressBar bar=new ProgressBar(c,null,android.R.attr.progressBarStyleHorizontal);bar.setMax(1000);bar.setProgress((int)Math.min(1000,e.position*1000/e.duration));
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(6));lp.topMargin=dp(8);card.addView(bar,lp);
  }
  return outer;
 }
 private TextView text(String value,int size,int color){TextView v=new TextView(getContext());v.setText(value);v.setTextSize(size);v.setTextColor(color);return v;}
 private GradientDrawable shape(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
 private int dp(int value){return (int)(value*getContext().getResources().getDisplayMetrics().density+.5f);}
}
