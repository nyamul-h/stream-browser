package com.streambrowser.mobile;
import org.libtorrent4j.*;
import org.libtorrent4j.swig.torrent_flags_t;
import java.io.*;
import java.util.*;
/** One active torrent. Readers wait for verified pieces, including after seeks. */
final class TorrentEngine implements Closeable {
 final SessionManager session = new SessionManager();
 File root;
 volatile boolean closed;
 volatile TorrentHandle handle;
 volatile TorrentInfo info;
 volatile String diagnostic="";
 TorrentEngine(File root) { this.root=root; root.mkdirs();
  session.addListener(new AlertListener(){public int[] types(){return null;}public void alert(org.libtorrent4j.alerts.Alert<?> a){
   if(a instanceof org.libtorrent4j.alerts.SessionErrorAlert || a instanceof org.libtorrent4j.alerts.FileErrorAlert || a instanceof org.libtorrent4j.alerts.TorrentErrorAlert)diagnostic=a.message();
  }});
  SettingsPack settings=SettingsPack.defaultSettings();
  settings.setInteger(org.libtorrent4j.swig.settings_pack.int_types.aio_threads.swigValue(),2);
  settings.setInteger(org.libtorrent4j.swig.settings_pack.int_types.hashing_threads.swigValue(),2);
  settings.connectionsLimit(80);
  SessionParams params=new SessionParams(settings);params.setPosixDiskIO();session.start(params); }
 void open(String magnet,byte[] torrent) throws IOException {
  byte[] metadata=torrent!=null?torrent:session.fetchMagnet(magnet,90,root);
  if(closed) throw new IOException("Cancelled");
  if(metadata==null) throw new IOException("No torrent metadata after 90 seconds. Check peers and connection.");
  info=new TorrentInfo(metadata);
  root=new File(root,info.infoHash().toString());
  if(!root.isDirectory()&&!root.mkdirs())throw new IOException("Cannot create torrent cache");
  for(int i=0;i<info.numFiles();i++) file(i);
  Priority[] p=Priority.array(Priority.IGNORE,info.numFiles());
  session.download(info,root,null,p,null,new torrent_flags_t());
  long end=System.currentTimeMillis()+15000;
  while(!closed && System.currentTimeMillis()<end) {
   handle=session.find(info.infoHash());
   if(handle!=null && handle.isValid()) return;
   nap();
  }
  throw new IOException("Torrent could not start");
 }
 File file(int i) throws IOException {
  File f=new File(root,info.files().filePath(i)).getCanonicalFile();
  if(!f.getPath().startsWith(root.getCanonicalPath()+File.separator)) throw new IOException("Unsafe torrent file path");
  return f;
 }
 String name(int i) { return info.files().filePath(i); }
 long size(int i) { return info.files().fileSize(i); }
 List<Integer> videos() { return matching(".*\\.(mp4|mkv|webm|m4v|mov|ts|3gp|avi|divx|wmv|asf|flv|f4v|mpg|mpeg|vob|m2ts|mts|ogv|ogm|rm|rmvb|3g2|mxf|dv)$"); }
 List<Integer> subtitles() { return matching(".*\\.(srt|vtt|ssa|ass)$"); }
 List<Integer> matching(String pattern) {
  List<Integer> out=new ArrayList<>();
  for(int i=0;i<info.numFiles();i++) if(name(i).toLowerCase(Locale.ROOT).matches(pattern)) out.add(i);
  return out;
 }
 void select(int video) {
  Priority[] p=Priority.array(Priority.IGNORE,info.numFiles()); p[video]=Priority.TOP_PRIORITY;
  for(int i:subtitles()) if(size(i)<5*1024*1024) p[i]=Priority.DEFAULT;
  handle.prioritizeFiles(p);
  handle.unsetFlags(TorrentFlags.AUTO_MANAGED);handle.resume();
 }
 void await(int file,long position,int count) throws IOException {
  if(closed)throw new IOException("Torrent stopped");
  long start=info.files().fileOffset(file)+position;
  int pieceLength=info.pieceLength();
  int first=(int)(start/pieceLength),last=(int)((start+count-1)/pieceLength);
  int fileEnd=(int)((info.files().fileOffset(file)+size(file)-1)/pieceLength);
  long until=System.currentTimeMillis()+90000;
  for(int p=first;p<=last;p++) {
   handle.setPieceDeadline(p,0);
   for(int a=1;a<=8 && p+a<=fileEnd;a++) handle.setPieceDeadline(p+a,a*500);
   while(!closed && !handle.havePiece(p)) {
    if(handle.status().errorCode().isError())throw new IOException(handle.status().errorCode().getMessage());
    if(System.currentTimeMillis()>until) throw new IOException(diagnostic.isEmpty()?"Waiting for torrent peers timed out. Retry playback.":diagnostic);
    nap();
   }
   if(closed) throw new IOException("Torrent stopped");
  }
 }
 static void nap() throws IOException { try { Thread.sleep(100); } catch(InterruptedException e){Thread.currentThread().interrupt();throw new IOException("Cancelled",e);} }
 String status() {
  if(!diagnostic.isEmpty())return diagnostic;
  try { TorrentStatus s=handle.status(); return String.format(Locale.ROOT,"%d peers · %.0f KB/s · %.1f%% downloaded",s.numPeers(),s.downloadRate()/1024.0,s.progress()*100); }
  catch(Exception e) {return "Finding peers…";}
 }
 @Override public void close() { closed=true; session.stop(); }
}
