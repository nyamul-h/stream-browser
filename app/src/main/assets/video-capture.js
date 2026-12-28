(()=>{
 if(window.__streamBrowserCapture)return;
 window.__streamBrowserCapture=true;
 let lastGesture=0;
 document.addEventListener('pointerdown',event=>{if(event.isTrusted)lastGesture=Date.now();},true);
 document.addEventListener('keydown',event=>{if(event.isTrusted)lastGesture=Date.now();},true);
 document.addEventListener('play',event=>{
  const video=event.target;
  if(!(video instanceof HTMLVideoElement)||Date.now()-lastGesture>1800)return;
  const src=video.currentSrc||video.src;
  try{
   const url=new URL(src,location.href);
   lastGesture=0;
   if(/^https?:$/.test(url.protocol)&&/\.(mp4|mkv|webm|m3u8|mpd|m4v|mov|3gp|avi|divx|wmv|flv|mpg|mpeg|ogv)$/i.test(url.pathname)){
    location.href='streambrowser://play?url='+encodeURIComponent(url.href);
   }else if(/^https?:$/.test(url.protocol)||url.protocol==='blob:'){
    // Keep website-owned playback intact, but remove browser chrome.
    location.href='streambrowser://webfullscreen?wide='+(video.videoWidth>video.videoHeight);
   }
  }catch(ignored){}
 },true);
})();
