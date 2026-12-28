package com.streambrowser.mobile;

import java.util.*;

/** File-type rules shared by links, torrents and local files. */
final class MediaFiles {
 private MediaFiles(){}
 /** Formats the built-in Media3 player handles well. */
 private static final List<String> NATIVE=Arrays.asList("mp4","mkv","webm","m4v","mov","ts","m3u8","mpd","3gp");
 /** Formats sent straight to the VLC engine. */
 private static final List<String> VLC=Arrays.asList("avi","divx","wmv","asf","flv","f4v","mpg","mpeg","vob","m2ts","mts","ogv","ogm","rm","rmvb","3g2","mxf","dv");

 static String extension(String name){
  if(name==null)return "";
  int dot=name.lastIndexOf('.');
  return dot<0||name.indexOf('/',dot)>=0?"":name.substring(dot+1).toLowerCase(Locale.ROOT);
 }
 static boolean isVideo(String name){String e=extension(name);return NATIVE.contains(e)||VLC.contains(e);}
 static boolean needsVlc(String name){return VLC.contains(extension(name));}
 static boolean needsVlcMime(String mime){
  if(mime==null)return false;
  String m=mime.toLowerCase(Locale.ROOT);
  return m.contains("avi")||m.contains("msvideo")||m.contains("x-ms-wmv")||m.contains("x-flv");
 }
 static String time(long ms){
  long s=Math.max(0,ms)/1000;
  return s>=3600?String.format(Locale.ROOT,"%d:%02d:%02d",s/3600,s/60%60,s%60):String.format(Locale.ROOT,"%d:%02d",s/60,s%60);
 }
 /** Saved position worth resuming: past the first 10 s and not at the credits. */
 static long resumePosition(long position,long duration){
  return position<10000||(duration>0&&position>duration-15000)?0:position;
 }
}
