package com.streambrowser.mobile;
import android.net.Uri;
import androidx.media3.common.C;
import androidx.media3.datasource.BaseDataSource;
import androidx.media3.datasource.DataSpec;
import java.io.*;
@androidx.media3.common.util.UnstableApi
final class TorrentDataSource extends BaseDataSource {
 private final TorrentEngine engine;
 private RandomAccessFile input;
 private Uri uri;
 private long position,remaining;
 private int index;
 private boolean started;
 TorrentDataSource(TorrentEngine e) {super(true);engine=e;}
 @Override public long open(DataSpec spec) throws IOException {
  transferInitializing(spec);uri=spec.uri;
  index=Integer.parseInt(uri.getLastPathSegment());position=spec.position;
  long size=engine.size(index);
  if(position>size) throw new EOFException("Seek beyond video");
  remaining=spec.length==C.LENGTH_UNSET?size-position:Math.min(spec.length,size-position);
  started=true;transferStarted(spec);return remaining;
 }
 @Override public int read(byte[] b,int off,int len) throws IOException {
  if(len==0)return 0;
  if(remaining==0)return C.RESULT_END_OF_INPUT;
  long absolute=engine.info.files().fileOffset(index)+position;
  int count=(int)Math.min(Math.min(len,remaining),engine.info.pieceLength()-absolute%engine.info.pieceLength());
  engine.await(index,position,count);
  long until=System.currentTimeMillis()+5000;
  while(!engine.closed) {
   try {
    if(input==null)input=new RandomAccessFile(engine.file(index),"r");
    input.seek(position);int n=input.read(b,off,count);
    if(n>0){position+=n;remaining-=n;bytesTransferred(n);return n;}
   }catch(FileNotFoundException e){ /* disk flush may still be pending */ }
   if(System.currentTimeMillis()>until)throw new IOException("Torrent disk write unavailable");
   TorrentEngine.nap();
  }
  throw new IOException("Torrent stopped");
 }
 @Override public Uri getUri(){return uri;}
 @Override public void close() throws IOException {try{if(input!=null)input.close();}finally{input=null;uri=null;if(started){started=false;transferEnded();}}}
}
