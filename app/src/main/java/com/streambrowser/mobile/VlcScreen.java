package com.streambrowser.mobile;

import android.content.Context;
import android.graphics.Color;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.io.IOException;
import java.util.ArrayList;
import org.videolan.libvlc.LibVLC;
import org.videolan.libvlc.Media;
import org.videolan.libvlc.MediaPlayer;
import org.videolan.libvlc.interfaces.IMedia;
import org.videolan.libvlc.util.VLCVideoLayout;

/** Full-screen player backed by VLC, for AVI/Xvid/DivX, WMV, FLV and codecs the phone lacks. */
final class VlcScreen extends FrameLayout {
 interface Host {void back();void subtitles();void options();void orientation();void videoSize();}

 private final LibVLC vlc;
 private final MediaPlayer player;
 private final VLCVideoLayout surface;
 private final LinearLayout controls;
 private final TextView title,status,elapsed,total;
 private final ImageButton playPause;
 private final SeekBar seek;
 private final Host host;
 private final Handler ui=new Handler(Looper.getMainLooper());
 private final ArrayList<Uri> subtitleFiles=new ArrayList<>();

 private Uri uri;
 private ParcelFileDescriptor file;
 private String userAgent;
 private long resumeAt,lastPosition,lastDuration;
 private float rate=1f;
 private boolean attached,dragging,ended,suspended,pauseWhenReady,fill,released;

 VlcScreen(Context context,Host host){
  super(context);this.host=host;setBackgroundColor(Color.BLACK);
  ArrayList<String> args=new ArrayList<>();args.add("--network-caching=1500");args.add("--http-reconnect");
  vlc=new LibVLC(context,args);player=new MediaPlayer(vlc);
  surface=new VLCVideoLayout(context);addView(surface,new LayoutParams(-1,-1,Gravity.CENTER));

  controls=new LinearLayout(context);controls.setOrientation(LinearLayout.VERTICAL);controls.setBackgroundResource(R.drawable.player_shade);
  addView(controls,new LayoutParams(-1,-1));

  LinearLayout top=line(controls);
  icon(top,R.drawable.player_back,"Back to browser",host::back);
  LinearLayout names=new LinearLayout(context);names.setOrientation(LinearLayout.VERTICAL);top.addView(names,new LinearLayout.LayoutParams(0,-2,1));
  title=label(names,16);title.setSingleLine(true);title.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
  status=label(names,11);status.setTextColor(0xffb8c2d1);status.setMaxLines(2);
  TextView cc=label(top,20);cc.setText("CC");cc.setGravity(Gravity.CENTER);cc.setMinWidth(dp(56));cc.setMinHeight(dp(48));cc.setContentDescription("Subtitles and audio");cc.setOnClickListener(v->host.subtitles());
  icon(top,R.drawable.player_options,"Playback options",host::options);

  LinearLayout middle=new LinearLayout(context);middle.setGravity(Gravity.CENTER);controls.addView(middle,new LinearLayout.LayoutParams(-1,0,1));
  circle(middle,R.drawable.seek_back,"Back 10 seconds",56,()->seekBy(-10000));
  playPause=circle(middle,android.R.drawable.ic_media_pause,"Play or pause",72,this::toggle);
  circle(middle,R.drawable.seek_forward,"Forward 10 seconds",56,()->seekBy(10000));

  LinearLayout bottom=line(controls);
  elapsed=label(bottom,13);
  seek=new SeekBar(context);seek.setMax(1000);bottom.addView(seek,new LinearLayout.LayoutParams(0,dp(48),1));
  total=label(bottom,13);
  icon(bottom,R.drawable.player_rotate,"Video orientation",host::orientation);
  seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
   public void onProgressChanged(SeekBar bar,int value,boolean user){if(user)elapsed.setText(MediaFiles.time(lastDuration*value/1000));}
   public void onStartTrackingTouch(SeekBar bar){dragging=true;ui.removeCallbacks(hide);}
   public void onStopTrackingTouch(SeekBar bar){dragging=false;if(lastDuration>0)seekTo(lastDuration*bar.getProgress()/1000);showControls();}
  });
  setOnClickListener(v->{if(controls.getVisibility()==VISIBLE)controls.setVisibility(GONE);else showControls();});

  player.setEventListener(event->ui.post(()->{
   if(released)return;
   switch(event.type){
    case MediaPlayer.Event.Playing:
     ended=false;player.setRate(rate);playPause.setImageResource(android.R.drawable.ic_media_pause);
     if(pauseWhenReady){pauseWhenReady=false;player.pause();}else showControls();
     break;
    case MediaPlayer.Event.Paused:playPause.setImageResource(android.R.drawable.ic_media_play);break;
    case MediaPlayer.Event.EndReached:ended=true;lastPosition=lastDuration;playPause.setImageResource(android.R.drawable.ic_media_play);controls.setVisibility(VISIBLE);break;
    case MediaPlayer.Event.EncounteredError:setStatus("VLC could not play this video. The file may be damaged or incomplete.");controls.setVisibility(VISIBLE);break;
    case MediaPlayer.Event.Vout:host.videoSize();break;
    default:break;
   }
  }));
  ui.post(tick);
 }

 /** Takes ownership of {@code descriptor}; pass null for network addresses. */
 void open(Uri media,ParcelFileDescriptor descriptor,String name,String agent,long position){
  uri=media;file=descriptor;userAgent=agent;resumeAt=position;lastPosition=position;title.setText(name);
  attach();load();
 }
 private void load(){
  Media media=file!=null?new Media(vlc,file.getFileDescriptor()):new Media(vlc,uri);
  media.setHWDecoderEnabled(true,false);
  if(userAgent!=null)media.addOption(":http-user-agent="+userAgent);
  if(resumeAt>0)media.addOption(":start-time="+resumeAt/1000);
  player.setMedia(media);media.release();
  for(Uri subtitle:subtitleFiles)player.addSlave(IMedia.Slave.Type.Subtitle,subtitle,true);
  ended=false;player.play();showControls();
 }
 private void attach(){if(!attached){player.attachViews(surface,null,true,false);attached=true;}}

 /** Releases the video surface while the player is off screen. */
 void suspend(){
  if(suspended||released||uri==null)return;
  resumeAt=ended?0:position();suspended=true;player.stop();
  if(attached){player.detachViews();attached=false;}
 }
 /** Restores the surface and returns paused at the same position. */
 void restore(){
  if(!suspended||released)return;
  suspended=false;pauseWhenReady=true;attach();load();
 }

 long position(){
  if(!suspended&&!ended){long now=player.getTime();if(now>0)lastPosition=now;}
  return lastPosition;
 }
 long duration(){return lastDuration;}
 void seekTo(long ms){
  long target=Math.max(0,lastDuration>0?Math.min(ms,lastDuration-500):ms);
  if(ended){resumeAt=target;player.stop();load();}else player.setTime(target);
  lastPosition=target;
 }
 private void seekBy(long delta){seekTo(position()+delta);showControls();}
 private void toggle(){
  if(ended){resumeAt=0;player.stop();load();return;}
  if(player.isPlaying())player.pause();else player.play();
  showControls();
 }
 void setStatus(String text){status.setText(text);}
 void setRate(float value){rate=value;player.setRate(value);}
 float rate(){return rate;}
 void addSubtitle(Uri subtitle){subtitleFiles.add(subtitle);player.addSlave(IMedia.Slave.Type.Subtitle,subtitle,true);}
 boolean toggleFill(){
  fill=!fill;player.setVideoScale(fill?MediaPlayer.ScaleType.SURFACE_FILL:MediaPlayer.ScaleType.SURFACE_BEST_FIT);return fill;
 }
 /** Width and height of the picture, or null before VLC knows them. */
 int[] videoDimensions(){
  var track=player.getCurrentVideoTrack();
  if(track==null||track.width<=0||track.height<=0)return null;
  return new int[]{track.width,track.height};
 }
 void chooseTrack(boolean audio){
  MediaPlayer.TrackDescription[] tracks=audio?player.getAudioTracks():player.getSpuTracks();
  if(tracks==null||tracks.length==0){Toast.makeText(getContext(),audio?"No audio tracks":"No subtitle tracks in this video",Toast.LENGTH_SHORT).show();return;}
  String[] names=new String[tracks.length];int selected=-1,current=audio?player.getAudioTrack():player.getSpuTrack();
  for(int i=0;i<tracks.length;i++){names[i]=tracks[i].name;if(tracks[i].id==current)selected=i;}
  new android.app.AlertDialog.Builder(getContext()).setTitle(audio?"Audio track":"Subtitles").setSingleChoiceItems(names,selected,(d,i)->{
   if(audio)player.setAudioTrack(tracks[i].id);else player.setSpuTrack(tracks[i].id);d.dismiss();}).show();
 }
 void subtitlesOff(){player.setSpuTrack(-1);}
 void setControlsPadding(int l,int t,int r,int b){controls.setPadding(l+dp(8),t+dp(8),r+dp(8),b+dp(8));}
 void showControls(){controls.setVisibility(VISIBLE);ui.removeCallbacks(hide);ui.postDelayed(hide,3500);}
 void release(){
  if(released)return;
  released=true;ui.removeCallbacksAndMessages(null);player.setEventListener(null);player.stop();
  if(attached)player.detachViews();
  player.release();vlc.release();
  if(file!=null)try{file.close();}catch(IOException ignored){}
 }

 private final Runnable hide=new Runnable(){public void run(){if(isPlaying()&&!dragging)controls.setVisibility(GONE);}};
 private boolean isPlaying(){return !released&&player.isPlaying();}
 private final Runnable tick=new Runnable(){public void run(){
  if(released)return;
  if(!suspended){
   long length=player.getLength();if(length>0)lastDuration=length;
   long now=position();
   if(!dragging){elapsed.setText(MediaFiles.time(now));seek.setProgress(lastDuration>0?(int)(now*1000/lastDuration):0);}
   total.setText(MediaFiles.time(lastDuration));
  }
  ui.postDelayed(this,500);
 }};

 private LinearLayout line(LinearLayout parent){LinearLayout l=new LinearLayout(getContext());l.setGravity(Gravity.CENTER_VERTICAL);parent.addView(l,new LinearLayout.LayoutParams(-1,-2));return l;}
 private TextView label(LinearLayout parent,int size){TextView v=new TextView(getContext());v.setTextColor(Color.WHITE);v.setTextSize(size);parent.addView(v);return v;}
 private ImageButton icon(LinearLayout parent,int drawable,String description,Runnable action){
  ImageButton b=new ImageButton(getContext());b.setImageResource(drawable);b.setContentDescription(description);b.setPadding(dp(12),dp(12),dp(12),dp(12));b.setScaleType(ImageView.ScaleType.FIT_CENTER);
  b.setBackgroundColor(Color.TRANSPARENT);parent.addView(b,new LinearLayout.LayoutParams(dp(48),dp(48)));b.setOnClickListener(v->action.run());return b;
 }
 private ImageButton circle(LinearLayout parent,int drawable,String description,int size,Runnable action){
  ImageButton b=icon(parent,drawable,description,action);b.setBackgroundResource(R.drawable.player_circle);b.setColorFilter(Color.WHITE);b.setPadding(dp(16),dp(16),dp(16),dp(16));
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(size),dp(size));lp.setMargins(dp(18),0,dp(18),0);b.setLayoutParams(lp);return b;
 }
 private int dp(int value){return (int)(value*getResources().getDisplayMetrics().density+.5f);}
}
