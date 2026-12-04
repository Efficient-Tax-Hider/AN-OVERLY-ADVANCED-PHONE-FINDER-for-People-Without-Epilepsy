package com.example.phonefinder;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.graphics.LinearGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.util.Log;
import android.view.MotionEvent;
import java.io.IOException;
import android.view.View;
import java.util.Random;

public class MainActivity extends Activity {
 private final Handler handler=new Handler(); private final Random random=new Random();
 private boolean active=false, torchOn=false, hebrew=false; private MediaPlayer player; private Vibrator vibrator; private CameraManager cameras; private String flashId; private Screen screen; private int frame=0;
 private static final String TAG = "PhoneFinder";
 private AudioManager audioManager;
 private int previousAlarmVolume = -1;

 private final Runnable pulse=new Runnable(){public void run(){if(!active)return; frame=1+random.nextInt(4); screen.invalidate();
   torchOn=!torchOn; setTorch(torchOn); if(vibrator!=null && vibrator.hasVibrator()) {long duration=50+random.nextInt(260); if(Build.VERSION.SDK_INT>=26) vibrator.vibrate(VibrationEffect.createOneShot(duration,VibrationEffect.DEFAULT_AMPLITUDE)); else vibrator.vibrate(duration);}
   handler.postDelayed(this, 110+random.nextInt(300)); }};
 @Override public void onCreate(Bundle state){super.onCreate(state); audioManager=(AudioManager)getSystemService(AUDIO_SERVICE); setVolumeControlStream(AudioManager.STREAM_ALARM); hebrew=getPreferences(MODE_PRIVATE).getBoolean("hebrew",false); getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION); vibrator=(Vibrator)getSystemService(VIBRATOR_SERVICE); cameras=(CameraManager)getSystemService(CAMERA_SERVICE); findFlash(); screen=new Screen(this);setContentView(screen);}
 private void findFlash(){try{for(String id:cameras.getCameraIdList()){CameraCharacteristics c=cameras.getCameraCharacteristics(id); if(Boolean.TRUE.equals(c.get(CameraCharacteristics.FLASH_INFO_AVAILABLE)) && Integer.valueOf(CameraCharacteristics.LENS_FACING_BACK).equals(c.get(CameraCharacteristics.LENS_FACING))){flashId=id;return;}}}catch(Exception ignored){}}
 private void setTorch(boolean on){if(flashId!=null)try{cameras.setTorchMode(flashId,on);}catch(Exception ignored){}}
 private void startAlarm() {
  if (active) return;
  active = true;
  try (AssetFileDescriptor asset = getResources().openRawResourceFd(R.raw.alarm)) {
   player = new MediaPlayer();
   player.setAudioAttributes(new AudioAttributes.Builder()
       .setUsage(AudioAttributes.USAGE_ALARM)
       .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
       .build());
   player.setDataSource(asset.getFileDescriptor(), asset.getStartOffset(), asset.getLength());
   player.setLooping(true);
   player.setOnErrorListener((mediaPlayer, code, extra) -> {
    Log.w(TAG, "Alarm playback error: " + code + "/" + extra);
    stopAudio();
    return true;
   });
   player.prepare();
   raiseAlarmVolume();
   player.start();
  } catch (IOException | RuntimeException error) {
   Log.w(TAG, "Unable to start alarm audio", error);
   stopAudio();
  }
  pulse.run();
 }

 private void raiseAlarmVolume() {
  int stream = AudioManager.STREAM_ALARM;
  if (audioManager == null || audioManager.isVolumeFixed()) return;
  int current = audioManager.getStreamVolume(stream);
  int maximum = audioManager.getStreamMaxVolume(stream);
  if (current == maximum) return;
  try {
   audioManager.setStreamVolume(stream, maximum, 0);
   if (audioManager.getStreamVolume(stream) == maximum) previousAlarmVolume = current;
  } catch (SecurityException error) {
   Log.w(TAG, "Android did not allow the alarm volume change", error);
  }
 }

 private void stopAudio() {
  if (player != null) {
   player.release();
   player = null;
  }
  if (previousAlarmVolume < 0) return;
  int stream = AudioManager.STREAM_ALARM;
  int saved = previousAlarmVolume;
  previousAlarmVolume = -1;
  try {
   // Keep any volume adjustment the user made while the alarm was playing.
   if (audioManager.getStreamVolume(stream) == audioManager.getStreamMaxVolume(stream)) {
    audioManager.setStreamVolume(stream, saved, 0);
   }
  } catch (SecurityException error) {
   Log.w(TAG, "Android did not allow restoring the alarm volume", error);
  }
 }

 private void stopAlarm() {
  active = false;
  handler.removeCallbacks(pulse);
  setTorch(false);
  torchOn = false;
  if (vibrator != null) vibrator.cancel();
  stopAudio();
  frame = 0;
  if (screen != null) screen.invalidate();
 }

 private CharSequence infoWithLink(String message){
  String heading="CODE AND CONTACT ME";
  String profile="Efficient-Tax-Hider";
  android.text.SpannableString content=new android.text.SpannableString(message+"\n\n"+heading+"\n"+profile+" on GitHub");
  int headingStart=message.length()+2;
  content.setSpan(new android.text.style.StyleSpan(Typeface.BOLD),headingStart,headingStart+heading.length(),0);
  content.setSpan(new android.text.style.URLSpan("https://github.com/Efficient-Tax-Hider"),headingStart+heading.length()+1,content.length(),0);
  return content;
 }
 private void info(){
  String title=hebrew?"איבדת את הפלאפון?":"Lost your phone?";
  String message=hebrew?"אין בעיה!!!!! פשוט לוחצים על הכפתור האדום הגדול ואנחנו נעזור לך למצוא אותו. כן... בשמחה.":"No problem!!!!! Just press the big red button and we’ll help you find it. YUP...";
  AlertDialog dialogBox=new AlertDialog.Builder(this).setTitle(title).setMessage(infoWithLink(message)).setPositiveButton(hebrew?"הבנתי":"GOT IT",null).setNeutralButton(hebrew?"English":"עברית",(dialog,which)->{hebrew=!hebrew;getPreferences(MODE_PRIVATE).edit().putBoolean("hebrew",hebrew).apply();screen.invalidate();info();}).show();
  android.widget.TextView details=dialogBox.findViewById(android.R.id.message);
  if(details!=null) details.setMovementMethod(android.text.method.LinkMovementMethod.getInstance());
 }
 @Override protected void onPause(){stopAlarm();super.onPause();}
 @Override public void onBackPressed(){if(active)stopAlarm();else super.onBackPressed();}
 private class Screen extends View {
  final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
  final Typeface medium=Typeface.create("sans-serif-medium",Typeface.NORMAL);
  final Typeface bold=Typeface.create("sans-serif",Typeface.BOLD);
  final int[] colors={Color.rgb(63,72,204),Color.BLACK,Color.rgb(255,242,0),Color.WHITE,Color.rgb(249,10,255)};
  final Shader metal=new LinearGradient(130,341,290,565,new int[]{0xff92959d,0xffeceef2,0xff71757f,0xffd4d6dc},null,Shader.TileMode.CLAMP);
  final Shader red=new LinearGradient(170,358,248,551,new int[]{0xffdf3932,0xffbf181b,0xff9b0c15,0xff5b0813},new float[]{0,.30f,.76f,1},Shader.TileMode.CLAMP);
  float scale,left,top;
  Screen(Context context){
   super(context);
   setContentDescription("Big red button. Tap to start or stop the alarm.");
  }
  private void oval(Canvas canvas,float l,float t,float r,float b,int color,Shader shader){
   paint.setColor(color);
   paint.setShader(shader);
   canvas.drawOval(l,t,r,b,paint);
   paint.setShader(null);
  }
  @Override protected void onDraw(Canvas canvas){
   super.onDraw(canvas);
   canvas.drawColor(colors[frame]);
   scale=Math.min(getWidth()/433f,getHeight()/780f);
   left=(getWidth()-433*scale)/2;
   top=0;
   float height=getHeight()/scale;
   float center=height*.73f;
   canvas.save();
   canvas.translate(left,top);
   canvas.scale(scale,scale);
   int ink=frame==0?0xffd3ecff:(frame==2||frame==3?0xff171824:Color.WHITE);
   paint.setTextAlign(Paint.Align.CENTER);
   paint.setTypeface(bold);
   paint.setColor(ink);
   paint.setTextSize(19);
   canvas.drawText(hebrew?"אפליקציה מתקדמת מדי":"AN OVERLY ADVANCED",216,55,paint);
   paint.setTextSize(hebrew?53:69);
   canvas.drawText(hebrew?"למציאת":"PHONE",216,124,paint);
   canvas.drawText(hebrew?"הפלאפון":"FINDER",216,191,paint);
   paint.setTypeface(medium);
   paint.setTextSize(19);
   canvas.drawText(hebrew?"(לאנשים בלי אפילפסיה)":"(for People Without Epilepsy)",216,230,paint);
   paint.setTypeface(bold);
   paint.setTextSize(28);
   canvas.drawText(hebrew?"איבדת את הפלאפון?":"LOST YOUR PHONE?",216,center-157,paint);

   canvas.save();
   canvas.translate(0,center-456);
   oval(canvas,86,347,346,580,0x42000000,null);
   oval(canvas,86,339,346,573,0xff272a32,null);
   oval(canvas,88,341,344,570,Color.WHITE,metal);
   oval(canvas,101,352,331,560,0xff49242b,null);
   oval(canvas,106,357,326,554,Color.WHITE,red);
   paint.setStyle(Paint.Style.STROKE);
   paint.setStrokeWidth(3);
   paint.setStrokeCap(Paint.Cap.ROUND);
   paint.setColor(0xfff77870);
   canvas.drawArc(117,367,315,543,200,76,false,paint);
   paint.setStyle(Paint.Style.FILL);
   paint.setColor(Color.WHITE);
   paint.setTextSize(33);
   canvas.drawText(hebrew?(active?"לחץ לעצירה":"לחץ כאן"):(active?"STOP":"CLICK HERE"),216,466,paint);
   canvas.restore();

   if(!active){
    paint.setColor(ink);
    paint.setTypeface(medium);
    paint.setTextSize(23);
    canvas.drawText(hebrew?"מידע":"Info",216,center+151,paint);
   }
   canvas.restore();
  }
  @Override public boolean onTouchEvent(MotionEvent event){
   if(event.getAction()!=MotionEvent.ACTION_UP || scale<=0)return true;
   float x=(event.getX()-left)/scale;
   float y=event.getY()/scale-getHeight()/scale*.73f;
   if(x>=86 && x<=346 && y>=-117 && y<=124){
    performClick();
    if(active)stopAlarm();else startAlarm();
   }else if(!active && x>=145 && x<=288 && y>124 && y<=177){
    info();
   }
   return true;
  }
  @Override public boolean performClick(){super.performClick();return true;}
 }
}
