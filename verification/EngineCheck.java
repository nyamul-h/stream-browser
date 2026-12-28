package com.streambrowser.mobile;
import java.io.*;
import java.nio.file.*;
public class EngineCheck {
 public static void main(String[] args)throws Exception {
  TorrentEngine e=new TorrentEngine(new File(args[0]));
  e.session.addListener(new org.libtorrent4j.AlertListener(){public int[] types(){return null;}public void alert(org.libtorrent4j.alerts.Alert<?> a){System.out.println(a.message());}});
  try {
   e.open(null,Files.readAllBytes(Path.of(args[0],"input.torrent")));e.select(0);
   System.out.println("path="+e.file(0)+" size="+e.file(0).length());
   for(int z=0;z<5;z++){System.out.println("state="+e.handle.status().state()+" error="+e.handle.status().errorCode().getMessage()+" pieces="+e.handle.status().numPieces());Thread.sleep(1000);}
   if(e.videos().size()!=1||e.size(0)!=400000)throw new AssertionError("metadata");
   for(int start:new int[]{0,16380,220003,399990,10}) {
    int len=Math.min(32,400000-start);e.await(0,start,len);
    try(RandomAccessFile f=new RandomAccessFile(e.file(0),"r")){f.seek(start);for(int i=0;i<len;i++)if(f.readUnsignedByte()!=((start+i)*37)%256)throw new AssertionError("read "+start);}
   }
   System.out.println("PASS: native session, metadata, cached-piece verification, cross-piece and backward/forward seek reads");
  }finally{e.close();}
 }
}
