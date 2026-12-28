package com.streambrowser.mobile;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.*;

/**
 * Minimal HTTP server bound to 127.0.0.1 so the VLC engine can stream (and seek in) torrent files.
 * Every URL carries a random token, so other apps cannot guess it.
 */
final class LoopbackServer implements Closeable {
 interface Source {
  long size(int index) throws IOException;
  InputStream open(int index,long position) throws IOException;
 }
 private static final Pattern RANGE=Pattern.compile("(?i)^range:\\s*bytes=(\\d+)-(\\d*)\\s*$");
 private final Source source;
 private final String token=UUID.randomUUID().toString().replace("-","");
 private final ServerSocket server;
 private final Set<Socket> clients=Collections.synchronizedSet(new HashSet<>());
 private volatile boolean closed;

 LoopbackServer(Source source) throws IOException {
  this.source=source;
  server=new ServerSocket(0,8,InetAddress.getByName("127.0.0.1"));
  start(()->{
   while(!closed){
    try{Socket client=server.accept();clients.add(client);start(()->serve(client));}
    catch(IOException e){if(!closed)close();}
   }
  });
 }
 String url(int index){return "http://127.0.0.1:"+server.getLocalPort()+"/"+token+"/"+index;}
 private static void start(Runnable work){Thread t=new Thread(work,"loopback");t.setDaemon(true);t.start();}

 private void serve(Socket client){
  try(Socket socket=client){
   BufferedReader in=new BufferedReader(new InputStreamReader(socket.getInputStream(),StandardCharsets.ISO_8859_1));
   OutputStream out=socket.getOutputStream();
   String request=in.readLine();
   if(request==null)return;
   long from=0,to=-1;boolean ranged=false;
   for(String line=in.readLine();line!=null&&!line.isEmpty();line=in.readLine()){
    Matcher m=RANGE.matcher(line);
    if(m.matches()){ranged=true;from=Long.parseLong(m.group(1));if(!m.group(2).isEmpty())to=Long.parseLong(m.group(2));}
   }
   String[] parts=request.split(" ");
   String prefix="/"+token+"/";
   if(parts.length<2||!parts[1].startsWith(prefix)){head(out,"404 Not Found",0,null);return;}
   int index=Integer.parseInt(parts[1].substring(prefix.length()));
   long size=source.size(index);
   if(to<0||to>=size)to=size-1;
   if(from>=size||from>to){head(out,"416 Range Not Satisfiable",0,"bytes */"+size);return;}
   long remaining=to-from+1;
   head(out,ranged?"206 Partial Content":"200 OK",remaining,ranged?"bytes "+from+"-"+to+"/"+size:null);
   if("HEAD".equals(parts[0]))return;
   try(InputStream data=source.open(index,from)){
    byte[] buffer=new byte[64*1024];
    while(remaining>0&&!closed){
     int n=data.read(buffer,0,(int)Math.min(buffer.length,remaining));
     if(n<0)break;
     out.write(buffer,0,n);remaining-=n;
    }
   }
  }catch(IOException|RuntimeException ignored){
   // The player drops connections on every seek; a failed read ends only this request.
  }finally{clients.remove(client);}
 }
 private static void head(OutputStream out,String status,long length,String range) throws IOException {
  String h="HTTP/1.1 "+status+"\r\nContent-Type: application/octet-stream\r\nAccept-Ranges: bytes\r\nContent-Length: "+length+"\r\n"
    +(range==null?"":"Content-Range: "+range+"\r\n")+"Connection: close\r\n\r\n";
  out.write(h.getBytes(StandardCharsets.ISO_8859_1));out.flush();
 }
 @Override public void close(){
  closed=true;
  try{server.close();}catch(IOException ignored){}
  synchronized(clients){for(Socket s:clients)try{s.close();}catch(IOException ignored){}}
 }
}
