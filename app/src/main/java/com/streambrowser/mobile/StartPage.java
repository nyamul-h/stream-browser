package com.streambrowser.mobile;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.*;

/** Offline native start page: no remote scripts, feeds or privileged JavaScript bridge. */
final class StartPage extends ScrollView {
 interface Actions {void search(String query);void engine(int index);void open(String url);void action(int index);}
 final int ink=Color.rgb(239,245,255),muted=Color.rgb(144,161,184),accent=Color.rgb(138,188,255);
 final LinearLayout content;
 final TextView[] chips=new TextView[3];
 final EditText query;
 StartPage(Context context,int selected,Actions actions){
  super(context);setFillViewport(true);setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff14283e,0xff0a101b,0xff0b1421}));
  content=new LinearLayout(context);content.setOrientation(LinearLayout.VERTICAL);content.setPadding(dp(24),dp(32),dp(24),dp(28));addView(content,new ScrollView.LayoutParams(-1,-2));
  TextView brand=text("S T R E A M   B R O W S E R",11,accent);brand.setTypeface(null,Typeface.BOLD);content.addView(brand);gap(30);
  TextView mark=text("▶",27,0xff0b1727);mark.setGravity(Gravity.CENTER);mark.setBackground(shape(0xff93c5fd,18));content.addView(mark,new LinearLayout.LayoutParams(dp(60),dp(60)));gap(22);
  TextView title=text("Your window to\neverything.",34,ink);title.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));title.setLineSpacing(0,1.03f);content.addView(title);
  gap(10);content.addView(text("Search the web. Find a video. Press play.",14,muted));gap(28);
  LinearLayout search=new LinearLayout(context);search.setGravity(Gravity.CENTER_VERTICAL);search.setPadding(dp(14),dp(6),dp(6),dp(6));search.setBackground(shape(0xff1b2c42,20));content.addView(search,new LinearLayout.LayoutParams(-1,dp(62)));
  query=new EditText(context);query.setSingleLine(true);query.setTextColor(ink);query.setHintTextColor(muted);query.setTextSize(15);query.setBackgroundColor(Color.TRANSPARENT);query.setPadding(0,0,dp(6),0);query.setImeOptions(EditorInfo.IME_ACTION_SEARCH);query.setInputType(android.text.InputType.TYPE_CLASS_TEXT);search.addView(query,new LinearLayout.LayoutParams(0,-1,1));
  TextView go=text("→",24,0xff0b1727);go.setGravity(Gravity.CENTER);go.setContentDescription("Search or open address");go.setBackground(shape(0xff93c5fd,16));search.addView(go,new LinearLayout.LayoutParams(dp(48),dp(48)));click(go,()->actions.search(query.getText().toString()));
  query.setOnEditorActionListener((v,a,e)->{if(a==EditorInfo.IME_ACTION_SEARCH){actions.search(query.getText().toString());return true;}return false;});gap(12);
  LinearLayout engines=new LinearLayout(context);content.addView(engines);String[] names={"Google","DuckDuckGo","YouTube"};
  for(int i=0;i<3;i++){final int index=i;TextView chip=text(names[i],12,muted);chip.setGravity(Gravity.CENTER);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(48),1);lp.setMargins(i==0?0:dp(6),0,0,0);engines.addView(chip,lp);chips[i]=chip;click(chip,()->{select(index);actions.engine(index);});}
  select(selected);gap(28);TextView quick=text("YOUR SHORTCUTS",10,muted);quick.setLetterSpacing(.16f);content.addView(quick);gap(12);
  LinearLayout shortcuts=new LinearLayout(context);content.addView(shortcuts);
  card(shortcuts,"↗","Open stream","Magnet or video",()->actions.action(0));card(shortcuts,"☆","Bookmarks","Saved websites",()->actions.action(1));
  gap(10);LinearLayout more=new LinearLayout(context);content.addView(more);card(more,"▶","YouTube","Explore videos",()->actions.open("https://www.youtube.com"));card(more,"◷","History","Pick up browsing",()->actions.action(2));
  gap(26);TextView footer=text("MADE FOR EXPLORING",10,0xff63809e);footer.setLetterSpacing(.18f);content.addView(footer);
  setFocusableInTouchMode(true);requestFocus();
 }
 void select(int index){if(index<0||index>2)index=0;for(int i=0;i<chips.length;i++){chips[i].setBackground(shape(i==index?0xff294467:0xff111e30,14));chips[i].setTextColor(i==index?ink:muted);chips[i].setSelected(i==index);chips[i].setContentDescription(chips[i].getText()+(i==index?", selected search engine":", select search engine"));}query.setHint("Search "+chips[index].getText()+" or enter URL");}
 void card(LinearLayout row,String icon,String title,String subtitle,Runnable action){LinearLayout card=new LinearLayout(getContext());card.setOrientation(LinearLayout.VERTICAL);card.setPadding(dp(16),dp(16),dp(12),dp(16));card.setBackground(shape(0xff142237,18));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);if(row.getChildCount()>0)lp.leftMargin=dp(10);row.addView(card,lp);card.addView(text(icon,22,accent));TextView name=text(title,14,ink);name.setPadding(0,dp(10),0,dp(4));card.addView(name);card.addView(text(subtitle,11,muted));card.setContentDescription(title+", "+subtitle);click(card,action);}
 void click(View view,Runnable action){view.setClickable(true);view.setFocusable(true);view.setOnClickListener(v->action.run());android.util.TypedValue value=new android.util.TypedValue();getContext().getTheme().resolveAttribute(android.R.attr.selectableItemBackground,value,true);view.setForeground(getContext().getDrawable(value.resourceId));}
 TextView text(String value,int size,int color){TextView v=new TextView(getContext());v.setText(value);v.setTextSize(size);v.setTextColor(color);return v;}
 GradientDrawable shape(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
 void gap(int height){content.addView(new View(getContext()),new LinearLayout.LayoutParams(1,dp(height)));}
 int dp(int value){return (int)(value*getResources().getDisplayMetrics().density+.5f);}
}
