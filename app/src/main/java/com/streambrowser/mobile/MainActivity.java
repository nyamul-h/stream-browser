package com.streambrowser.mobile;

import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.graphics.Color;
import android.net.Uri;
import android.os.*;
import android.provider.OpenableColumns;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.webkit.*;
import android.widget.*;
import androidx.media3.common.*;
import androidx.media3.datasource.*;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.ui.PlayerView;
import java.io.*;
import java.net.URL;
import java.net.HttpURLConnection;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

@androidx.media3.common.util.UnstableApi
public class MainActivity extends Activity {
 final ArrayList<WebView> tabs=new ArrayList<>();
 final ExecutorService io=Executors.newSingleThreadExecutor();
 final Handler ui=new Handler(Looper.getMainLooper());
 final AtomicInteger generation=new AtomicInteger();
 LinearLayout root, browser, addressBar, navigationBar;
 boolean webFullscreen=false;
 FrameLayout video;
 TextView videoTitle;
 int orientationMode=0;
 FrameLayout page;
 EditText address;
 TextView status;
 ProgressBar progress;
 TextView tabButton;
 VlcScreen vlcScreen;
 HistoryStore history;
 LoopbackServer loopback;
 String watchUrl,torrentMagnet;
 int watchFile=-1,resumeFile=-1,saveTick;
 long resumeAt;
 static final int LOCAL_VIDEO=23;
 PlayerView playerView;
 ExoPlayer player;
 volatile TorrentEngine engine;
 MediaItem playing;
 int active,videoIndex=-1;
 boolean popups=true,desktop=false;
 AdBlock blocker;
 SharedPreferences prefs;
 final ArrayList<String> mediaLinks=new ArrayList<>();
 ValueCallback<Uri[]> upload;
 View customView;
 WebChromeClient.CustomViewCallback customCallback;
 static final String HOME="about:blank";
 View homeView;
 static final int SUBTITLE=20,TORRENT=21,UPLOAD=22;
 @Override public void onCreate(Bundle state) {
  super.onCreate(state);
  prefs=getSharedPreferences("browser",MODE_PRIVATE);blocker=new AdBlock(this);
  history=new HistoryStore(prefs);blocker.enabled=prefs.getBoolean("ads",true);popups=prefs.getBoolean("popups",true);
  root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(Color.rgb(10,16,27));setContentView(root);
  root.setOnApplyWindowInsetsListener((v,insets)->{applyInsets(insets);return insets;});
  browser=new LinearLayout(this);browser.setOrientation(LinearLayout.VERTICAL);root.addView(browser,new LinearLayout.LayoutParams(-1,-1));
  LinearLayout bar=row(browser);addressBar=bar;bar.setPadding(dp(10),dp(8),dp(10),dp(8));
  LinearLayout pill=new LinearLayout(this);pill.setGravity(Gravity.CENTER_VERTICAL);pill.setBackground(rounded(Color.rgb(27,44,66),28));pill.setPadding(dp(18),0,dp(4),0);bar.addView(pill,new LinearLayout.LayoutParams(0,dp(56),1));
  address=new EditText(this);address.setSingleLine(true);address.setTextColor(Color.WHITE);address.setTextSize(16);address.setHintTextColor(Color.rgb(144,161,184));address.setHint("Search, website or magnet link");address.setInputType(17);address.setImeOptions(EditorInfo.IME_ACTION_GO);address.setBackgroundColor(Color.TRANSPARENT);address.setSelectAllOnFocus(true);pill.addView(address,new LinearLayout.LayoutParams(0,-1,1));
  ImageButton reload=new ImageButton(this);reload.setImageResource(R.drawable.nav_reload);reload.setBackgroundColor(Color.TRANSPARENT);reload.setContentDescription("Reload page");reload.setOnClickListener(v->web().reload());pill.addView(reload,new LinearLayout.LayoutParams(dp(48),dp(48)));
  address.setOnEditorActionListener((v,a,event)->{navigate(address.getText().toString());return true;});
  progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);browser.addView(progress,new LinearLayout.LayoutParams(-1,dp(3)));
  page=new FrameLayout(this);browser.addView(page,new LinearLayout.LayoutParams(-1,0,1));
  LinearLayout nav=row(browser);navigationBar=nav;nav.setBackgroundColor(Color.rgb(17,28,45));nav.setPadding(dp(4),dp(6),dp(4),dp(6));
  navButton(nav,R.drawable.nav_back,"Back",()->{if(web().canGoBack())web().goBack();});
  navButton(nav,R.drawable.nav_forward,"Forward",()->{if(web().canGoForward())web().goForward();});
  navButton(nav,R.drawable.nav_home,"Home",()->web().loadUrl(HOME));
  tabButton=navButton(nav,R.drawable.nav_tabs,"Tabs",this::showTabs);
  navButton(nav,R.drawable.nav_history,"History",this::showHistory);
  navButton(nav,R.drawable.nav_menu,"Menu",this::menu);
  video=new FrameLayout(this);video.setBackgroundColor(Color.BLACK);video.setVisibility(View.GONE);root.addView(video,new LinearLayout.LayoutParams(-1,-1));
  playerView=(PlayerView)getLayoutInflater().inflate(R.layout.stream_player,video,false);video.addView(playerView);
  playerView.setShowSubtitleButton(true);playerView.setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING);
  playerView.setControllerShowTimeoutMs(3500);
  videoTitle=playerView.findViewById(R.id.video_title);
  status=playerView.findViewById(R.id.video_status);
  playerView.findViewById(R.id.player_back).setOnClickListener(v->showVideo(false));
  playerView.findViewById(R.id.player_subtitles).setOnClickListener(v->subtitleMenu());
  playerView.findViewById(R.id.player_options).setOnClickListener(v->playerOptions());
  playerView.findViewById(R.id.player_rotate).setOnClickListener(v->orientationMenu());
  addTab(HOME);
  handleIntent(getIntent());
  ui.post(ticker);
 }
 int dp(int value){return (int)(value*getResources().getDisplayMetrics().density+0.5f);}
 LinearLayout row(LinearLayout parent){LinearLayout r=new LinearLayout(this);r.setGravity(Gravity.CENTER_VERTICAL);parent.addView(r,new LinearLayout.LayoutParams(-1,-2));return r;}
 android.graphics.drawable.GradientDrawable rounded(int color,int radius){android.graphics.drawable.GradientDrawable d=new android.graphics.drawable.GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
 /** Toolbar item: 28dp icon over a label, in a 64dp touch target. Returns the label. */
 TextView navButton(LinearLayout parent,int icon,String label,Runnable action){
  LinearLayout item=new LinearLayout(this);item.setOrientation(LinearLayout.VERTICAL);item.setGravity(Gravity.CENTER);item.setContentDescription(label);
  ImageView image=new ImageView(this);image.setImageResource(icon);item.addView(image,new LinearLayout.LayoutParams(dp(28),dp(28)));
  TextView name=new TextView(this);name.setText(label);name.setTextSize(11);name.setSingleLine(true);name.setTextColor(Color.rgb(176,192,214));name.setGravity(Gravity.CENTER);item.addView(name);
  android.util.TypedValue ripple=new android.util.TypedValue();getTheme().resolveAttribute(android.R.attr.selectableItemBackgroundBorderless,ripple,true);item.setBackgroundResource(ripple.resourceId);
  item.setClickable(true);item.setFocusable(true);item.setOnClickListener(v->action.run());parent.addView(item,new LinearLayout.LayoutParams(0,dp(64),1));return name;
 }
 WebView web(){return tabs.get(active);}
 @Override protected void onNewIntent(Intent intent){super.onNewIntent(intent);setIntent(intent);handleIntent(intent);}
 void handleIntent(Intent intent){
  Uri data=intent==null?null:intent.getData();if(data==null)return;
  if("content".equals(data.getScheme()))openLocal(data);else navigate(data.toString());
 }
 void addTab(String initialUrl){
  if(tabs.size()>=12){toast("Close a tab first (12 tab limit)");return;}
  WebView w=new WebView(this);w.setBackgroundColor(Color.WHITE);
  WebSettings s=w.getSettings();s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);s.setSupportMultipleWindows(true);s.setJavaScriptCanOpenWindowsAutomatically(false);s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);s.setSafeBrowsingEnabled(true);s.setBuiltInZoomControls(true);s.setDisplayZoomControls(false);
  CookieManager.getInstance().setAcceptThirdPartyCookies(w,false);
  w.setWebViewClient(new WebViewClient(){
   @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){
    if(!r.isForMainFrame())return false;
    String u=r.getUrl().toString();
    if(u.startsWith("magnet:")){confirmTorrent(u,null);return true;}
    if(u.startsWith("streambrowser://webfullscreen?")){if(v==web())enterWebFullscreen("true".equals(Uri.parse(u).getQueryParameter("wide")));return true;}
    if(u.startsWith("streambrowser://play?")){String media=Uri.parse(u).getQueryParameter("url");if(v==web()&&http(media)&&isMedia(media))playUrl(media);return true;}
    if(HOME.equals(u))return false;
    if(!http(u))return true;
    if(isTorrent(u)){fetchTorrent(u);return true;}
    if(isMedia(u)){playUrl(u);return true;}
    return false;
   }
   @Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest r){
    if(!r.isForMainFrame() && blocker.blocks(r.getUrl()))return new WebResourceResponse("text/plain","UTF-8",new ByteArrayInputStream(new byte[0]));
    String u=r.getUrl().toString();if(http(u)&&isMedia(u)&&!"ts".equals(MediaFiles.extension(Uri.parse(u).getPath())))ui.post(()->{if(!mediaLinks.contains(u)&&mediaLinks.size()<50)mediaLinks.add(u);});
    return null;
   }
   @Override public void onPageStarted(WebView v,String u,android.graphics.Bitmap b){if(v==web()){if(webFullscreen)exitWebFullscreen();address.setText(HOME.equals(u)?"":u);mediaLinks.clear();updateHome(u);}}
   @Override public void onPageFinished(WebView v,String u){if(v==web()){address.setText(HOME.equals(u)?"":u);updateHome(u);}if(http(u)){history.put(HistoryStore.PAGES,u,-1,v.getTitle(),-1,0);installVideoCapture(v);}}
  });
  w.setWebChromeClient(new WebChromeClient(){
   @Override public void onProgressChanged(WebView v,int p){if(v==web()){progress.setProgress(p);progress.setVisibility(p==100||webFullscreen?View.GONE:View.VISIBLE);}}
   @Override public boolean onCreateWindow(WebView v,boolean dialog,boolean gesture,Message result){
    if(popups||!gesture){toast("Pop-up blocked");return false;}
    addTab("about:blank");((WebView.WebViewTransport)result.obj).setWebView(web());result.sendToTarget();return true;
   }
   @Override public boolean onShowFileChooser(WebView v,ValueCallback<Uri[]> callback,FileChooserParams params){
    if(upload!=null)upload.onReceiveValue(null);upload=callback;
    Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(pick,UPLOAD);return true;
   }
   @Override public void onShowCustomView(View view,CustomViewCallback callback){if(customView!=null){callback.onCustomViewHidden();return;}customView=view;customCallback=callback;browser.setVisibility(View.GONE);video.setVisibility(View.GONE);root.addView(view,new LinearLayout.LayoutParams(-1,-1));if(!webFullscreen)setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);applyFullscreen();}
   @Override public void onHideCustomView(){hideCustom();}
  });
  w.setDownloadListener((url,ua,disposition,mime,length)->{
   if(url.startsWith("magnet:"))confirmTorrent(url,null);
   else if(isTorrent(url)||"application/x-bittorrent".equals(mime))fetchTorrent(url);
   else if(isMedia(url)||(mime!=null&&mime.startsWith("video/"))||MediaFiles.isVideo(URLUtil.guessFileName(url,disposition,mime)))playUrl(url,URLUtil.guessFileName(url,disposition,mime),mime);
   else new AlertDialog.Builder(this).setTitle("Download file?").setMessage(url).setPositiveButton("Download",(d,x)->download(url,ua,mime,disposition)).setNegativeButton("Cancel",null).show();
  });
  tabs.add(w);active=tabs.size()-1;attach();w.loadUrl(initialUrl);
 }
 void attach(){page.removeAllViews();page.addView(web(),new FrameLayout.LayoutParams(-1,-1));address.setText(HOME.equals(web().getUrl())?"":web().getUrl());updateHome(web().getUrl());tabButton.setText("Tabs · "+tabs.size());}
 void showTabs(){String[] titles=new String[tabs.size()+2];for(int i=0;i<tabs.size();i++)titles[i]=(i==active?"• ":"")+(tabs.get(i).getTitle()==null?"New tab":tabs.get(i).getTitle());titles[tabs.size()]="+ New tab";titles[tabs.size()+1]="Close current tab";new AlertDialog.Builder(this).setTitle("Tabs").setItems(titles,(d,i)->{if(i<tabs.size()){active=i;attach();}else if(i==tabs.size())addTab(HOME);else{WebView old=web();page.removeView(old);tabs.remove(active);old.destroy();if(tabs.isEmpty())addTab(HOME);else{active=Math.min(active,tabs.size()-1);attach();}}}).show();}
 static boolean http(String u){return u!=null&&(u.startsWith("https://")||u.startsWith("http://"));}
 static boolean isTorrent(String u){String p=Uri.parse(u).getPath();return p!=null&&p.toLowerCase(Locale.ROOT).endsWith(".torrent");}
 static boolean isMedia(String u){return MediaFiles.isVideo(Uri.parse(u).getPath());}
 void navigate(String value){String u=value.trim();if(u.isEmpty())return;
  address.clearFocus();((android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(address.getWindowToken(),0);
  if(u.startsWith("magnet:")){confirmTorrent(u,null);return;}
  if(!http(u)){if(u.contains("://")){toast("Unsupported address");return;}u=Navigation.looksLikeAddress(u)?"https://"+u:Navigation.searchUrl(prefs.getInt("searchEngine",0),u);}
  if(isTorrent(u)){fetchTorrent(u);return;}if(isMedia(u)){playUrl(u);return;}web().loadUrl(u);
 }
 void updateHome(String url){
  if(homeView!=null){page.removeView(homeView);homeView=null;}
  if(!HOME.equals(url))return;
  homeView=new StartPage(this,prefs.getInt("searchEngine",0),new StartPage.Actions(){
   public void search(String query){navigate(query);}
   public void engine(int index){prefs.edit().putInt("searchEngine",index).apply();}
   public void open(String url){navigate(url);}
   public void action(int index){if(index==0)prompt("Paste a magnet or video link",MainActivity.this::navigate);if(index==1)saved("bookmarks");if(index==2)showHistory();}
  });page.addView(homeView,new FrameLayout.LayoutParams(-1,-1));
 }
 void searchEngineMenu(){new AlertDialog.Builder(this).setTitle("Search engine").setSingleChoiceItems(new String[]{"Google","DuckDuckGo","YouTube"},prefs.getInt("searchEngine",0),(d,i)->{prefs.edit().putInt("searchEngine",i).apply();updateHome(web().getUrl());d.dismiss();}).show();}
 void installVideoCapture(WebView view){
  try(InputStream in=getAssets().open("video-capture.js")){view.evaluateJavascript(new String(limited(in,65536),java.nio.charset.StandardCharsets.UTF_8),null);}catch(IOException ignored){}
 }

 void menu(){String[] items={"Paste magnet / address","Open .torrent file","Detected videos ("+mediaLinks.size()+")","Return to player","Bookmarks","Bookmark this page","History","Ad blocking: "+(blocker.enabled?"ON":"OFF"),"Pop-up blocking: "+(popups?"ON":"OFF"),"Desktop site: "+(desktop?"ON":"OFF"),"Clear torrent cache","About","Search engine","Reload page","Fullscreen website video","Open video from phone"};new AlertDialog.Builder(this).setTitle("Stream Browser").setItems(items,(d,i)->{switch(i){
  case 0: prompt("Website or magnet link",this::navigate);break;
  case 1:pick(TORRENT);break;
  case 2:if(mediaLinks.isEmpty())toast("No direct video links detected yet");else new AlertDialog.Builder(this).setTitle("Videos").setItems(mediaLinks.toArray(new String[0]),(a,b)->playUrl(mediaLinks.get(b))).show();break;
  case 3:showVideo(true);break;
  case 4:saved("bookmarks");break;
  case 5:if(http(web().getUrl())){remember("bookmarks",web().getUrl());toast("Bookmarked");}break;
  case 6:showHistory();break;
  case 15:pick(LOCAL_VIDEO);break;
  case 7:blocker.enabled=!blocker.enabled;prefs.edit().putBoolean("ads",blocker.enabled).apply();web().reload();break;
  case 8:popups=!popups;prefs.edit().putBoolean("popups",popups).apply();break;
  case 9:desktop=!desktop;web().getSettings().setUserAgentString(desktop?"Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0.0.0 Safari/537.36":WebSettings.getDefaultUserAgent(this));web().getSettings().setUseWideViewPort(desktop);web().reload();break;
  case 10:new AlertDialog.Builder(this).setTitle("Delete downloaded torrent data?").setMessage("Playback will stop. Browser data is kept.").setPositiveButton("Delete",(a,b)->{stopPlayback();io.execute(()->{deleteTree(new File(getFilesDir(),"torrents"));ui.post(()->toast("Torrent cache cleared"));});}).setNegativeButton("Cancel",null).show();break;
  case 12:searchEngineMenu();break;
  case 13:web().reload();break;
  case 14:enterWebFullscreen(true);break;
  case 11:new AlertDialog.Builder(this).setTitle("Stream Browser · Android beta").setMessage("Tabs, bookmarks, history, downloads, video and torrent streaming.\n\nAVI and other older formats play with the VLC engine (libVLC, LGPL).\n\nSubtitles: embedded tracks, torrent subtitle files, or your own SRT/VTT/ASS file.\n\nPlayback and torrents pause in the background. Torrent data uses phone storage; clear it from this menu.\n\nHost-based ad blocking is partial, not uBlock Origin. DRM and unsupported codecs may not play.\n\nBlocked requests: "+blocker.count.get()).setPositiveButton("OK",null).show();break;
 }}).show();}
 interface TextAction{void accept(String s);}
 void prompt(String title,TextAction a){EditText e=new EditText(this);e.setSingleLine();new AlertDialog.Builder(this).setTitle(title).setView(e).setPositiveButton("Open",(d,x)->a.accept(e.getText().toString())).setNegativeButton("Cancel",null).show();}
 void remember(String key,String url){LinkedHashSet<String>s=new LinkedHashSet<>(Arrays.asList(prefs.getString(key,"").split("\n")));s.remove("");s.remove(url);s.add(url);while(s.size()>100)s.remove(s.iterator().next());prefs.edit().putString(key,String.join("\n",s)).apply();}
 void saved(String key){String value=prefs.getString(key,"");if(value.isEmpty()){toast("Nothing saved yet");return;}String[] urls=value.split("\n");new AlertDialog.Builder(this).setTitle(key).setItems(urls,(d,i)->navigate(urls[i])).setNeutralButton("Clear",(d,i)->prefs.edit().remove(key).apply()).show();}
 void download(String url,String ua,String mime,String disposition){try{if(!http(url))throw new IOException("Only HTTP downloads supported");DownloadManager.Request r=new DownloadManager.Request(Uri.parse(url));r.addRequestHeader("User-Agent",ua);String cookie=CookieManager.getInstance().getCookie(url);if(cookie!=null)r.addRequestHeader("Cookie",cookie);r.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);r.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS,URLUtil.guessFileName(url,disposition,mime));((DownloadManager)getSystemService(DOWNLOAD_SERVICE)).enqueue(r);toast("Download started");}catch(Exception e){error(e);}}
 void confirmTorrent(String magnet,byte[] bytes){new AlertDialog.Builder(this).setTitle("Stream torrent?").setMessage("Torrent streaming downloads to your phone and uploads pieces to peers. Keep the app open while watching.").setPositiveButton("Stream",(d,x)->startTorrent(magnet,bytes)).setNegativeButton("Cancel",(d,x)->resumeFile=-1).setOnCancelListener(d->resumeFile=-1).show();}
 void startTorrent(String magnet,byte[] bytes){
  stopPlayback();torrentMagnet=magnet;showVideo(true);status.setText("Finding torrent metadata…");int gen=generation.incrementAndGet();
  io.execute(()->{TorrentEngine e=null;try{
   if(gen!=generation.get())return;
   e=new TorrentEngine(new File(getFilesDir(),"torrents"));engine=e;e.open(magnet,bytes);
   if(gen!=generation.get()){e.close();return;}
   ui.post(()->{if(gen!=generation.get())return;int wanted=resumeFile;resumeFile=-1;if(wanted>=0&&engine.videos().contains(wanted))playTorrent(wanted);else chooseVideo();});
  }catch(Throwable ex){if(e!=null)e.close();if(gen==generation.get()){engine=null;ui.post(()->error(ex));}}});
 }
 void fetchTorrent(String url){new AlertDialog.Builder(this).setTitle("Open torrent link?").setMessage(url).setPositiveButton("Open",(d,x)->{String cookie=CookieManager.getInstance().getCookie(url);io.execute(()->{try{HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();c.setConnectTimeout(15000);c.setReadTimeout(15000);if(cookie!=null)c.setRequestProperty("Cookie",cookie);try(InputStream in=c.getInputStream()){byte[] bytes=limited(in,10*1024*1024);ui.post(()->confirmTorrent(null,bytes));}finally{c.disconnect();}}catch(Exception e){ui.post(()->error(e));}});}).setNegativeButton("Cancel",null).show();}
 void chooseVideo(){TorrentEngine e=engine;if(e==null||e.info==null){toast("Open a torrent first");return;}List<Integer> files=e.videos();if(files.isEmpty()){status.setText("No supported video files in this torrent");return;}String[] labels=new String[files.size()];for(int i=0;i<files.size();i++)labels[i]=e.name(files.get(i));new AlertDialog.Builder(this).setTitle("Choose video").setItems(labels,(d,i)->playTorrent(files.get(i))).setNegativeButton("Cancel",null).show();}
 void playUrl(String url){playUrl(url,null,null);}
 void playUrl(String url,String name,String mime){
  if(!http(url)){toast("This video needs its website player");return;}
  hideCustom();for(WebView tab:tabs)tab.evaluateJavascript("document.querySelectorAll('video,audio').forEach(v=>v.pause())",null);stopPlayback();
  String title=name!=null&&MediaFiles.isVideo(name)?name:mediaTitle(Uri.parse(url));
  watch(url,-1,title);
  if(MediaFiles.needsVlc(title)||MediaFiles.needsVlc(Uri.parse(url).getPath())||MediaFiles.needsVlcMime(mime))playVlc(Uri.parse(url),title,resumeAt);
  else play(MediaItem.fromUri(url),title,resumeAt);
 }
 void openLocal(Uri uri){
  hideCustom();stopPlayback();
  try(ParcelFileDescriptor check=getContentResolver().openFileDescriptor(uri,"r")){
   if(check==null)throw new IOException();
  }catch(IOException|SecurityException gone){toast("That file is no longer available. Open it again from the menu.");showVideo(false);return;}
  String name=displayName(uri,"Video");
  try{getContentResolver().takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(SecurityException ignored){/* One-time grant from another app. */}
  watch(uri.toString(),-1,name);
  if(MediaFiles.needsVlc(name)||MediaFiles.needsVlcMime(getContentResolver().getType(uri)))playVlc(uri,name,resumeAt);
  else play(MediaItem.fromUri(uri),name,resumeAt);
 }
 void playTorrent(int index){
  TorrentEngine e=engine;if(e==null||e.info==null){toast("Open a torrent first");return;}
  savePosition();releasePlayers();videoIndex=index;e.select(index);
  String name=new File(e.name(index)).getName();
  watch(torrentMagnet!=null?torrentMagnet:"magnet:?xt=urn:btih:"+e.info.infoHash(),index,name);
  Uri uri=Uri.parse("torrent://video/"+index);
  if(MediaFiles.needsVlc(name))playVlc(uri,name,resumeAt);else play(MediaItem.fromUri(uri),name,resumeAt);
 }
 /** Records what is about to play and looks up where it was left. */
 void watch(String url,int file,String title){
  watchUrl=url;watchFile=file;
  HistoryStore.Entry old=history.find(url,file);
  resumeAt=old==null?0:MediaFiles.resumePosition(old.position,old.duration);
  history.put(HistoryStore.WATCHED,url,file,title,-1,0);
  if(resumeAt>0)toast("Resuming from "+MediaFiles.time(resumeAt));
 }
 void savePosition(){
  if(watchUrl==null)return;
  long position=0,duration=0;
  if(vlcScreen!=null){position=vlcScreen.position();duration=vlcScreen.duration();}
  else if(player!=null){position=player.getCurrentPosition();duration=player.getDuration();}
  // A duration of zero or less means the video never loaded or is a live stream.
  if(duration>0)history.put(HistoryStore.WATCHED,watchUrl,watchFile,null,position,duration);
 }
 void releasePlayers(){
  if(player!=null){playerView.setPlayer(null);player.release();player=null;}
  if(loopback!=null){loopback.close();loopback=null;} // first, so VLC is not left waiting on a read
  if(vlcScreen!=null){video.removeView(vlcScreen);vlcScreen.release();vlcScreen=null;}
  playerView.setVisibility(View.VISIBLE);
 }
 void playVlc(Uri uri,String title,long position){
  releasePlayers();playing=null;
  try{
   String agent=null;ParcelFileDescriptor descriptor=null;Uri target=uri;
   if("torrent".equals(uri.getScheme())){
    if(engine==null)throw new IOException("Torrent stopped");
    loopback=new LoopbackServer(new TorrentHttpSource(engine));target=Uri.parse(loopback.url(Integer.parseInt(uri.getLastPathSegment())));
   }else if("content".equals(uri.getScheme())){
    descriptor=getContentResolver().openFileDescriptor(uri,"r");if(descriptor==null)throw new IOException("Cannot open this file");
   }else agent=WebSettings.getDefaultUserAgent(this);
   playerView.setVisibility(View.GONE);
   vlcScreen=new VlcScreen(this,new VlcScreen.Host(){
    public void back(){showVideo(false);}
    public void subtitles(){subtitleMenu();}
    public void options(){playerOptions();}
    public void orientation(){orientationMenu();}
    public void videoSize(){applyVideoOrientation();}
   });
   video.addView(vlcScreen,new FrameLayout.LayoutParams(-1,-1));
   showVideo(true);vlcScreen.open(target,descriptor,title,agent,position);
   vlcScreen.setStatus(engine==null?"VLC engine":"Connecting to peers…");
   getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
  }catch(Throwable ex){releasePlayers();showVideo(false);error(ex);}
 }
 /** Hands the current video to VLC when the built-in player cannot decode it. */
 void switchToVlc(ExoPlayer failed){
  if(failed!=player||playing==null||playing.localConfiguration==null)return;
  Uri uri=playing.localConfiguration.uri;long position=failed.getCurrentPosition()>0?failed.getCurrentPosition():resumeAt;
  String title=videoTitle.getText().toString();
  playVlc(uri,title,position);toast("Switched to VLC engine for this video");
 }
 void play(MediaItem item,String title,long position){
  releasePlayers();
  TorrentEngine e=engine;
  DefaultHttpDataSource.Factory http=new DefaultHttpDataSource.Factory().setUserAgent(WebSettings.getDefaultUserAgent(this)).setConnectTimeoutMs(15000).setReadTimeoutMs(30000);
  // Native playback uses public media URLs; authenticated videos can stay in WebView.
  DataSource.Factory normal=new DefaultDataSource.Factory(this,http);
  DataSource.Factory source=()->new RoutingSource(e,normal);
  player=new ExoPlayer.Builder(this).setMediaSourceFactory(new DefaultMediaSourceFactory(source)).build();
  player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon().setPreferredTextLanguages("bn","en").setSelectUndeterminedTextLanguage(true).build());
  ExoPlayer current=player;
  player.addListener(new Player.Listener(){@Override public void onVideoSizeChanged(VideoSize size){applyVideoOrientation();}
   @Override public void onTracksChanged(Tracks tracks){
    // An unsupported track raises no error; it just plays silent or black.
    boolean noAudio=tracks.containsType(C.TRACK_TYPE_AUDIO)&&!tracks.isTypeSupported(C.TRACK_TYPE_AUDIO);
    boolean noVideo=tracks.containsType(C.TRACK_TYPE_VIDEO)&&!tracks.isTypeSupported(C.TRACK_TYPE_VIDEO);
    if(noAudio||noVideo)ui.post(()->switchToVlc(current));
   }
   @Override public void onPlayerError(PlaybackException ex){
    // 3xxx: container/parsing, 4xxx: decoding.
    if(ex.errorCode>=3000&&ex.errorCode<5000){ui.post(()->switchToVlc(current));return;}
    playerView.showController();status.setText("Playback failed: "+ex.getErrorCodeName()+". Check the connection or peers.");}});
  playerView.setPlayer(player);playing=item;
  videoTitle.setText(title);
  status.setText(e==null?"Streaming video":"Connecting to peers…");player.setMediaItem(item);player.prepare();if(position>0)player.seekTo(position);player.play();showVideo(true);getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
 }
 void showHistory(){new HistoryScreen(this,history,(entry,watched)->{
  if(!watched){navigate(entry.url);return;}
  Uri uri=Uri.parse(entry.url);
  if("content".equals(uri.getScheme()))openLocal(uri);
  else if(entry.url.startsWith("magnet:")){resumeFile=entry.file;confirmTorrent(entry.url,null);}
  else playUrl(entry.url,entry.title,null);
 }).show();}
 void subtitleMenu(){
  if(vlcScreen!=null){new AlertDialog.Builder(this).setTitle("Subtitles and audio").setItems(new String[]{"Choose subtitle track","Subtitle from this torrent","Choose subtitle file","Turn subtitles off","Choose audio track"},(d,i)->{if(vlcScreen==null)return;if(i==0)vlcScreen.chooseTrack(false);if(i==1)torrentSubtitle();if(i==2)pick(SUBTITLE);if(i==3)vlcScreen.subtitlesOff();if(i==4)vlcScreen.chooseTrack(true);}).show();return;}
  new AlertDialog.Builder(this).setTitle("Subtitles").setItems(new String[]{"Embedded tracks (player CC button)","Subtitle from this torrent","Choose subtitle file","Turn subtitles off"},(d,i)->{if(i==0){playerView.showController();toast("Tap CC to select an available subtitle track");}if(i==1)torrentSubtitle();if(i==2)pick(SUBTITLE);if(i==3&&player!=null)player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_TEXT,true).build());}).show();}
 void torrentSubtitle(){TorrentEngine e=engine;if(e==null||e.info==null){toast("No active torrent");return;}List<Integer> files=e.subtitles();if(files.isEmpty()){toast("No subtitle files in this torrent. Try embedded tracks or a local file.");return;}String[] labels=new String[files.size()];for(int i=0;i<files.size();i++)labels[i]=e.name(files.get(i));new AlertDialog.Builder(this).setTitle("Available subtitles").setItems(labels,(d,i)->{int f=files.get(i);if(e.size(f)>5*1024*1024){toast("Subtitle file exceeds 5 MB");return;}e.handle.filePriority(f,org.libtorrent4j.Priority.TOP_PRIORITY);addSubtitle(Uri.parse("torrent://subtitle/"+f),e.name(f));}).show();}
 void addSubtitle(Uri uri,String name){
  if(vlcScreen!=null){addVlcSubtitle(uri,name);return;}
  if(player==null||playing==null){toast("Play a video first");return;}String n=name.toLowerCase(Locale.ROOT);String mime=n.endsWith(".vtt")?MimeTypes.TEXT_VTT:n.endsWith(".ass")||n.endsWith(".ssa")?MimeTypes.TEXT_SSA:MimeTypes.APPLICATION_SUBRIP;
  MediaItem.SubtitleConfiguration sub=new MediaItem.SubtitleConfiguration.Builder(uri).setMimeType(mime).setLabel(name).setSelectionFlags(C.SELECTION_FLAG_DEFAULT).build();
  long position=player.getCurrentPosition();boolean run=player.getPlayWhenReady();MediaItem item=playing.buildUpon().setSubtitleConfigurations(Collections.singletonList(sub)).build();play(item,videoTitle.getText().toString(),position);player.setPlayWhenReady(run);
 }
 void addVlcSubtitle(Uri uri,String name){
  VlcScreen screen=vlcScreen;
  if("torrent".equals(uri.getScheme())){if(loopback!=null)screen.addSubtitle(Uri.parse(loopback.url(Integer.parseInt(uri.getLastPathSegment()))));return;}
  // VLC cannot read content:// subtitle addresses, so copy the file into the cache.
  io.execute(()->{try(InputStream in=getContentResolver().openInputStream(uri)){
    String extension=MediaFiles.extension(name);
    File copy=new File(getCacheDir(),"subtitle."+(extension.matches("srt|vtt|ssa|ass")?extension:"srt"));
    try(OutputStream out=new FileOutputStream(copy)){out.write(limited(in,5*1024*1024));}
    ui.post(()->{if(screen==vlcScreen)screen.addSubtitle(Uri.fromFile(copy));});
   }catch(Exception e){ui.post(()->error(e));}});
 }
 void pick(int code){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");i.addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);startActivityForResult(i,code);}
 @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);Uri uri=data==null?null:data.getData();if(request==UPLOAD){if(upload!=null)upload.onReceiveValue(result==RESULT_OK&&uri!=null?new Uri[]{uri}:null);upload=null;return;}if(result!=RESULT_OK||uri==null)return;
  if(request==LOCAL_VIDEO)openLocal(uri);
  if(request==SUBTITLE)addSubtitle(uri,displayName(uri,"subtitle.srt"));
  if(request==TORRENT)io.execute(()->{try(InputStream in=getContentResolver().openInputStream(uri)){byte[] bytes=limited(in,10*1024*1024);ui.post(()->confirmTorrent(null,bytes));}catch(Exception e){ui.post(()->error(e));}});
 }
 String displayName(Uri u,String fallback){try(Cursor c=getContentResolver().query(u,null,null,null,null)){if(c!=null&&c.moveToFirst())return c.getString(c.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME));}catch(Exception ignored){}return fallback;}
 static byte[] limited(InputStream in,int max)throws IOException{ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(out.size()+n>max)throw new IOException("File too large");out.write(b,0,n);}return out.toByteArray();}
 String mediaTitle(Uri uri){String name=uri.getLastPathSegment();return name==null||name.isEmpty()?"Stream Browser":name;}
 void playerOptions(){new AlertDialog.Builder(this).setTitle("Playback").setItems(new String[]{"Playback speed","Fit / fill screen","Choose torrent video","Stop playback","Play with VLC engine"},(d,i)->{if(i==0)speedMenu();if(i==4){if(player!=null)switchToVlc(player);else toast("Already using VLC");}if(i==1&&vlcScreen!=null)toast(vlcScreen.toggleFill()?"Fill screen":"Fit · full picture");else if(i==1){boolean fit=playerView.getResizeMode()==androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT;playerView.setResizeMode(fit?androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_ZOOM:androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT);toast(fit?"Fill screen · edges cropped":"Fit · full picture");}if(i==2)chooseVideo();if(i==3){stopPlayback();showVideo(false);}}).show();}
 void speedMenu(){final float[] rates={0.5f,0.75f,1f,1.25f,1.5f,2f};String[] names={"0.5×","0.75×","Normal · 1×","1.25×","1.5×","2×"};int selected=2;float current=vlcScreen!=null?vlcScreen.rate():player!=null?player.getPlaybackParameters().speed:1f;for(int n=0;n<rates.length;n++)if(current==rates[n])selected=n;new AlertDialog.Builder(this).setTitle("Playback speed").setSingleChoiceItems(names,selected,(d,i)->{if(vlcScreen!=null)vlcScreen.setRate(rates[i]);else if(player!=null)player.setPlaybackSpeed(rates[i]);d.dismiss();}).show();}
 void orientationMenu(){new AlertDialog.Builder(this).setTitle("Video orientation").setSingleChoiceItems(new String[]{"Auto · match video","Landscape","Portrait","Follow phone rotation"},orientationMode,(d,i)->{orientationMode=i;applyVideoOrientation();d.dismiss();}).show();}
 void applyVideoOrientation(){
  if(video==null||video.getVisibility()!=View.VISIBLE)return;
  int requested=android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED;
  if(orientationMode==1)requested=android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE;
  else if(orientationMode==2)requested=android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT;
  else if(orientationMode==0&&vlcScreen!=null){int[] size=vlcScreen.videoDimensions();if(size==null)return;requested=size[0]>size[1]?android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE:android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT;}
  else if(orientationMode==0&&player!=null){VideoSize size=player.getVideoSize();if(size.width>0&&size.height>0)requested=size.width*size.pixelWidthHeightRatio>size.height?android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE:android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT;}
  if(getRequestedOrientation()!=requested)setRequestedOrientation(requested);
 }
 boolean fullscreen(){return customView!=null||webFullscreen||(video!=null&&video.getVisibility()==View.VISIBLE);}
 void applyInsets(WindowInsets insets){
  int left=insets.getSystemWindowInsetLeft(),top=insets.getSystemWindowInsetTop(),right=insets.getSystemWindowInsetRight(),bottom=insets.getSystemWindowInsetBottom();
  if(Build.VERSION.SDK_INT>=28&&insets.getDisplayCutout()!=null){DisplayCutout cutout=insets.getDisplayCutout();left=Math.max(left,cutout.getSafeInsetLeft());top=Math.max(top,cutout.getSafeInsetTop());right=Math.max(right,cutout.getSafeInsetRight());bottom=Math.max(bottom,cutout.getSafeInsetBottom());}
  // Only the controls avoid the camera cutout; the video surface must reach both edges.
  if(fullscreen())root.setPadding(0,0,0,0);else root.setPadding(left,top,right,bottom);
  if(playerView!=null){View controls=playerView.findViewById(androidx.media3.ui.R.id.exo_controller);if(controls!=null)controls.setPadding(left,top,right,bottom);}
  if(vlcScreen!=null)vlcScreen.setControlsPadding(left,top,right,bottom);
 }
 void applyFullscreen(){
  boolean full=fullscreen();Window window=getWindow();root.setBackgroundColor(full?Color.BLACK:Color.rgb(10,16,27));
  if(Build.VERSION.SDK_INT>=28){WindowManager.LayoutParams attrs=window.getAttributes();attrs.layoutInDisplayCutoutMode=Build.VERSION.SDK_INT>=30?WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS:WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;window.setAttributes(attrs);}
  if(Build.VERSION.SDK_INT>=30){window.setDecorFitsSystemWindows(false);WindowInsetsController controller=window.getInsetsController();if(controller!=null){controller.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);if(full)controller.hide(WindowInsets.Type.systemBars());else controller.show(WindowInsets.Type.systemBars());}}
  else window.getDecorView().setSystemUiVisibility(full?View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_LAYOUT_STABLE:View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
  if(full)window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
  if(full)root.setPadding(0,0,0,0);root.requestApplyInsets();
 }
 void enterWebFullscreen(boolean wide){webFullscreen=true;addressBar.setVisibility(View.GONE);navigationBar.setVisibility(View.GONE);progress.setVisibility(View.GONE);setRequestedOrientation(wide?android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE:android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT);applyFullscreen();toast("Fullscreen · press Back to show browser controls");}
 void exitWebFullscreen(){webFullscreen=false;addressBar.setVisibility(View.VISIBLE);navigationBar.setVisibility(View.VISIBLE);setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);applyFullscreen();}
 void showVideo(boolean show){if(webFullscreen)exitWebFullscreen();browser.setVisibility(show?View.GONE:View.VISIBLE);video.setVisibility(show?View.VISIBLE:View.GONE);
  if(show){applyVideoOrientation();if(vlcScreen!=null){vlcScreen.restore();vlcScreen.showControls();}else playerView.showController();}
  else {savePosition();if(player!=null)player.pause();if(vlcScreen!=null)vlcScreen.suspend();setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);}
  applyFullscreen();
 }
 @Override public void onWindowFocusChanged(boolean focused){super.onWindowFocusChanged(focused);if(focused&&root!=null)applyFullscreen();}
 @Override public void onConfigurationChanged(android.content.res.Configuration config){super.onConfigurationChanged(config);if(root!=null)applyFullscreen();}

 void stopPlayback(){savePosition();watchUrl=null;torrentMagnet=null;generation.incrementAndGet();releasePlayers();playing=null;orientationMode=0;setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);TorrentEngine e=engine;engine=null;if(e!=null){e.closed=true;io.execute(e::close);}status.setText("Open a magnet link or video to start");getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);}
 final Runnable ticker=new Runnable(){public void run(){if(engine!=null&&(player==null||player.getPlayerError()==null)){String text=engine.info==null?"Finding torrent metadata… "+engine.diagnostic:engine.status();status.setText(text);if(vlcScreen!=null)vlcScreen.setStatus(text);}if(++saveTick%5==0&&video.getVisibility()==View.VISIBLE)savePosition();ui.postDelayed(this,1000);}};
 void error(Throwable e){if(isFinishing()||isDestroyed())return;status.setText("Error: "+e.getMessage());new AlertDialog.Builder(this).setTitle("Couldn't complete that").setMessage(e.getMessage()==null?e.toString():e.getMessage()).setPositiveButton("OK",null).show();}
 void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
 void hideCustom(){if(customView!=null){View previous=customView;WebChromeClient.CustomViewCallback callback=customCallback;customView=null;customCallback=null;root.removeView(previous);browser.setVisibility(View.VISIBLE);exitWebFullscreen();if(callback!=null)callback.onCustomViewHidden();}}

 @Override public void onBackPressed(){if(customView!=null){hideCustom();return;}if(webFullscreen){exitWebFullscreen();return;}if(video.getVisibility()==View.VISIBLE){showVideo(false);return;}if(web().canGoBack())web().goBack();else super.onBackPressed();}
 @Override protected void onStop(){super.onStop();savePosition();if(player!=null)player.pause();if(vlcScreen!=null)vlcScreen.suspend();if(engine!=null)engine.session.pause();for(WebView w:tabs)w.onPause();}
 @Override protected void onStart(){super.onStart();if(engine!=null)engine.session.resume();if(vlcScreen!=null&&video.getVisibility()==View.VISIBLE)vlcScreen.restore();for(WebView w:tabs)w.onResume();}
 @Override protected void onDestroy(){ui.removeCallbacks(ticker);stopPlayback();for(WebView w:tabs)w.destroy();io.shutdown();super.onDestroy();}
 static void deleteTree(File f){File[] list=f.listFiles();if(list!=null)for(File x:list)deleteTree(x);f.delete();}
 static final class RoutingSource implements DataSource {
  final TorrentEngine engine;final DataSource.Factory normal;DataSource delegate;
  RoutingSource(TorrentEngine e,DataSource.Factory n){engine=e;normal=n;}
  public void addTransferListener(TransferListener l){}
  public long open(DataSpec s)throws IOException{if("torrent".equals(s.uri.getScheme())){if(engine==null)throw new IOException("Torrent stopped");delegate=new TorrentDataSource(engine);}else delegate=normal.createDataSource();return delegate.open(s);}
  public int read(byte[] b,int o,int l)throws IOException{return delegate.read(b,o,l);}
  public Uri getUri(){return delegate==null?null:delegate.getUri();}
  public Map<String,List<String>> getResponseHeaders(){return delegate==null?Collections.emptyMap():delegate.getResponseHeaders();}
  public void close()throws IOException{if(delegate!=null)delegate.close();}
 }
}
