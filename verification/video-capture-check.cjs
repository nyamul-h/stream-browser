const fs=require('fs'),vm=require('vm'),assert=require('assert');
const script=fs.readFileSync(__dirname+'/../app/src/main/assets/video-capture.js','utf8');
function fixture(){const handlers={};class Video {constructor(src){this.currentSrc=src;this.videoWidth=1920;this.videoHeight=1080;}}
 const context={window:{},document:{addEventListener:(name,fn)=>handlers[name]=fn},Date,URL,HTMLVideoElement:Video,location:{href:'https://example.com/watch'},encodeURIComponent};vm.runInNewContext(script,context);return {context,handlers,Video};}
function play(src,gesture=true){const f=fixture();if(gesture)f.handlers.pointerdown({isTrusted:true});f.handlers.play({target:new f.Video(src)});return f.context.location.href;}
assert(play('https://cdn.example.com/video.mp4?token=a&b=c').startsWith('streambrowser://play?url='));
assert.strictEqual(play('https://cdn.example.com/video.mp4',false),'https://example.com/watch');
assert.strictEqual(play('blob:https://example.com/123'),'streambrowser://webfullscreen?wide=true');
assert.strictEqual(play('https://cdn.example.com/videoplayback?id=123'),'streambrowser://webfullscreen?wide=true');
assert.strictEqual(play('file:///sdcard/video.mp4'),'https://example.com/watch');
assert(play('https://cdn.example.com/live.m3u8').startsWith('streambrowser://play?url='));
const vertical=fixture();vertical.handlers.pointerdown({isTrusted:true});const clip=new vertical.Video('blob:https://example.com/456');clip.videoWidth=1080;clip.videoHeight=1920;vertical.handlers.play({target:clip});assert.strictEqual(vertical.context.location.href,'streambrowser://webfullscreen?wide=false');
console.log('PASS: direct media handoff, web fullscreen orientation, autoplay and file URL exclusions');
