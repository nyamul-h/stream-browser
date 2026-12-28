package com.streambrowser.mobile;

import android.net.Uri;
import androidx.media3.common.C;
import androidx.media3.datasource.DataSpec;
import java.io.*;

/** Feeds the loopback server through the same piece-aware reader the built-in player uses. */
@androidx.media3.common.util.UnstableApi
final class TorrentHttpSource implements LoopbackServer.Source {
 private final TorrentEngine engine;
 TorrentHttpSource(TorrentEngine engine){this.engine=engine;}
 @Override public long size(int index){return engine.size(index);}
 @Override public InputStream open(int index,long position) throws IOException {
  TorrentDataSource data=new TorrentDataSource(engine);
  data.open(new DataSpec(Uri.parse("torrent://video/"+index),position,C.LENGTH_UNSET));
  return new InputStream(){
   @Override public int read() throws IOException {byte[] one=new byte[1];return read(one,0,1)<0?-1:one[0]&255;}
   @Override public int read(byte[] b,int off,int len) throws IOException {int n=data.read(b,off,len);return n==C.RESULT_END_OF_INPUT?-1:n;}
   @Override public void close() throws IOException {data.close();}
  };
 }
}
