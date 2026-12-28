package com.streambrowser.mobile;
import android.content.Context;
import android.net.Uri;
import java.io.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
final class AdBlock {
 final Set<String> hosts=new HashSet<>();
 final AtomicInteger count=new AtomicInteger();
 volatile boolean enabled=true;
 AdBlock(Context c) {
  try(BufferedReader r=new BufferedReader(new InputStreamReader(c.getAssets().open("blocked-hosts.txt")))){
   String line;while((line=r.readLine())!=null)hosts.add(line);
  }catch(IOException ignored){}
 }
 boolean blocks(Uri uri) {
  if(!enabled)return false;
  String h=uri.getHost();if(h==null)return false;
  h=h.toLowerCase(Locale.ROOT);
  while(h.contains(".")) {
   if(hosts.contains(h)){count.incrementAndGet();return true;}
   h=h.substring(h.indexOf('.')+1);
  }
  return false;
 }
}
