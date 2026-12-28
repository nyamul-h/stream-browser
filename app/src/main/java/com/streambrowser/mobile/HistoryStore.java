package com.streambrowser.mobile;

import android.content.SharedPreferences;
import java.util.*;
import org.json.*;

/** Watched videos and visited pages, newest first, kept in app-private preferences. */
final class HistoryStore {
 static final String WATCHED="watched",PAGES="pages";
 static final class Entry {
  String url="",title="";
  int file=-1;              // video index inside a torrent
  long time,position,duration;
  boolean same(String u,int f){return url.equals(u)&&file==f;}
 }
 private final SharedPreferences prefs;
 HistoryStore(SharedPreferences prefs){this.prefs=prefs;migrate();}

 List<Entry> list(String kind){
  List<Entry> out=new ArrayList<>();
  try{
   JSONArray all=new JSONArray(prefs.getString(kind,"[]"));
   for(int i=0;i<all.length();i++){
    JSONObject o=all.getJSONObject(i);Entry e=new Entry();
    e.url=o.getString("url");e.title=o.optString("title");e.file=o.optInt("file",-1);
    e.time=o.optLong("time");e.position=o.optLong("position");e.duration=o.optLong("duration");out.add(e);
   }
  }catch(JSONException ignored){}
  return out;
 }
 private void save(String kind,List<Entry> entries){
  JSONArray all=new JSONArray();
  try{
   for(Entry e:entries)all.put(new JSONObject().put("url",e.url).put("title",e.title).put("file",e.file)
     .put("time",e.time).put("position",e.position).put("duration",e.duration));
  }catch(JSONException ignored){}
  prefs.edit().putString(kind,all.toString()).apply();
 }
 Entry find(String url,int file){
  for(Entry e:list(WATCHED))if(e.same(url,file))return e;
  return null;
 }
 /** Moves an item to the top, keeping the saved position unless a new one is given. */
 void put(String kind,String url,int file,String title,long position,long duration){
  List<Entry> entries=list(kind);Entry entry=new Entry();entry.url=url;entry.file=file;
  for(Iterator<Entry> i=entries.iterator();i.hasNext();){
   Entry old=i.next();
   if(old.same(url,file)){entry=old;i.remove();}
  }
  if(title!=null&&!title.isEmpty())entry.title=title;
  if(position>=0)entry.position=position;
  if(duration>0)entry.duration=duration;
  entry.time=System.currentTimeMillis();entries.add(0,entry);
  while(entries.size()>(WATCHED.equals(kind)?100:300))entries.remove(entries.size()-1);
  save(kind,entries);
 }
 void remove(String kind,Entry target){
  List<Entry> entries=list(kind);
  for(Iterator<Entry> i=entries.iterator();i.hasNext();)if(i.next().same(target.url,target.file))i.remove();
  save(kind,entries);
 }
 void clear(String kind){prefs.edit().remove(kind).apply();}
 /** Keeps the history saved by version 0.4 (one URL per line, oldest first). */
 private void migrate(){
  String old=prefs.getString("history","");
  if(old.isEmpty())return;
  List<Entry> entries=new ArrayList<>();
  for(String url:old.split("\n"))if(!url.isEmpty()){Entry e=new Entry();e.url=url;entries.add(0,e);}
  save(PAGES,entries);prefs.edit().remove("history").apply();
 }
}
