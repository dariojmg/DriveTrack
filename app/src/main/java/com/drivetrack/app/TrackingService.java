package com.drivetrack.app;
import android.app.*;import android.content.*;import android.content.pm.ServiceInfo;import android.location.*;import android.os.*;import org.json.*;
public class TrackingService extends Service implements LocationListener {
 public static final String UPDATE="com.drivetrack.app.UPDATE";
 public static boolean active=false,paused=false;
 public static long pausedMs=0,pausedAt=0;
 public static long elapsedActiveMs(){return active?Math.max(0,(paused?pausedAt:System.currentTimeMillis())-started-pausedMs):0;}
 public static long started=0,movingMs=0;
 public static double distance=0,maxSpeed=0,currentSpeed=0;
 public static double lastRawSpeed=0;
 public static float speedAccuracy=Float.NaN;
 public static String filterMode="waiting";
 public static String gpsConfidenceNote="";
 private final MotionFilter motion=new MotionFilter();
 private int questionableLowSpeedSamples=0;
 private int speedMismatchSamples=0;
 private int decelerationStreak=0;
 private long brakingGraceUntil=0;
 private Location positionAnchor=null;
 private long positionAnchorAt=0;
 public static double positionSpeed=Double.NaN;
 public static int speedMismatchEvents=0;
 public static long lastAcceptedFixAgeMs(){return lastFixTime<=0?-1:System.currentTimeMillis()-lastFixTime;}
 public static double visibleSpeed(){return active&&!paused&&lastFixTime>0&&lastAcceptedFixAgeMs()<3500?currentSpeed:0;}
 public static float accuracy=0;
 public static long lastFixTime=0;
 public static int rejectedFixes=0;
 public static String locationText="Waiting for GPS";
 public static String gpsIssue="";
 public static JSONArray points=new JSONArray(),telemetry=new JSONArray();
 // Pause events stay alongside GPS telemetry without changing the journey database schema.
 // Format: ["pause", start_timestamp_ms, end_timestamp_ms].
 private static void recordPause(long from,long to){
  if(from<=0||to<from)return;
  JSONArray event=new JSONArray();event.put("pause");event.put(from);event.put(to);telemetry.put(event);
 }
 private LocationManager lm;private Location last;private long lastAt=0;private double previousValidSpeed=-1;
 public void onCreate(){super.onCreate();lm=(LocationManager)getSystemService(LOCATION_SERVICE);NotificationChannel ch=new NotificationChannel("journey","Journey tracking",NotificationManager.IMPORTANCE_LOW);((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(ch);}
 public int onStartCommand(Intent i,int flags,int id){
  if(i!=null&&"STOP".equals(i.getAction())){finish();stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();return START_NOT_STICKY;}
  String action=i==null?null:i.getAction();
  if("PAUSE".equals(action)&&active&&!paused){
   paused=true;pausedAt=System.currentTimeMillis();currentSpeed=0;filterMode="paused";last=null;lastAt=0;previousValidSpeed=-1;motion.reset();positionAnchor=null;positionAnchorAt=0;speedMismatchSamples=0;decelerationStreak=0;brakingGraceUntil=0;
   try{lm.removeUpdates(this);}catch(Exception ignored){}
   updateNotification();sendBroadcast(new Intent(UPDATE).setPackage(getPackageName()));return START_STICKY;
  }
  if("RESUME".equals(action)&&active&&paused){
   long resumedAt=System.currentTimeMillis();recordPause(pausedAt,resumedAt);
   pausedMs+=resumedAt-pausedAt;paused=false;pausedAt=0;currentSpeed=0;previousValidSpeed=-1;filterMode="acquiring";last=null;lastAt=0;positionAnchor=null;positionAnchorAt=0;speedMismatchSamples=0;decelerationStreak=0;brakingGraceUntil=0;
   updateNotification();
   try{lm.requestLocationUpdates(LocationManager.GPS_PROVIDER,1000,0,this);}catch(SecurityException ignored){}
   sendBroadcast(new Intent(UPDATE).setPackage(getPackageName()));return START_STICKY;
  }
  if(!active){started=System.currentTimeMillis();movingMs=0;pausedMs=0;pausedAt=0;paused=false;distance=0;maxSpeed=0;currentSpeed=0;rejectedFixes=0;lastFixTime=0;points=new JSONArray();telemetry=new JSONArray();last=null;lastAt=0;previousValidSpeed=-1;motion.reset();lastRawSpeed=0;speedAccuracy=Float.NaN;filterMode="acquiring";gpsConfidenceNote="";questionableLowSpeedSamples=0;speedMismatchSamples=0;positionAnchor=null;positionAnchorAt=0;positionSpeed=Double.NaN;decelerationStreak=0;brakingGraceUntil=0;speedMismatchEvents=0;active=true;getSharedPreferences("recovery",0).edit().putLong("started",started).apply();}
  updateNotification();
  gpsIssue="";
  try{
   if(!lm.isProviderEnabled(LocationManager.GPS_PROVIDER))gpsIssue="Turn on Location services";
   else lm.requestLocationUpdates(LocationManager.GPS_PROVIDER,1000,0,this);
  }catch(SecurityException err){gpsIssue="Location permission required";}
  catch(Exception err){gpsIssue="GPS provider unavailable";}
  sendBroadcast(new Intent(UPDATE).setPackage(getPackageName()));
  return START_STICKY;
 }
 private void updateNotification(){
  Notification n=new Notification.Builder(this,"journey").setContentTitle(paused?"DriveTrack paused":"DriveTrack is recording").setContentText(paused?"Journey recording is paused":"Tap to view your journey").setSmallIcon(android.R.drawable.ic_menu_mylocation).setContentIntent(PendingIntent.getActivity(this,0,new Intent(this,ModernActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT)).build();
  if(Build.VERSION.SDK_INT>=29)startForeground(9,n,ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION);else startForeground(9,n);
 }
 public void onLocationChanged(Location p){
  if(!active||paused)return;
  gpsIssue="";
  accuracy=p.hasAccuracy()?p.getAccuracy():999;
  if(accuracy>35){rejectedFixes++;return;}
  long now=p.getElapsedRealtimeNanos()/1000000L;
  boolean afterPause=last==null&&points.length()>0;
  boolean afterGap=lastAt>0&&now-lastAt>RouteGaps.LIMIT_MS;
  double rawSpeed=p.hasSpeed()?Math.max(0,p.getSpeed()):0;
  speedAccuracy=Build.VERSION.SDK_INT>=26&&p.hasSpeedAccuracy()?p.getSpeedAccuracyMetersPerSecond():Float.NaN;
  boolean speedUsable=p.hasSpeed()&&Double.isFinite(rawSpeed)&&rawSpeed<=65&&(Float.isNaN(speedAccuracy)||speedAccuracy<=5.0f);
  double speed=rawSpeed;
  if(afterGap){last=null;lastAt=0;previousValidSpeed=-1;motion.reset();positionAnchor=null;positionAnchorAt=0;positionSpeed=Double.NaN;speedMismatchSamples=0;decelerationStreak=0;brakingGraceUntil=0;}
  double motionDt=lastAt>0?Math.max(.2,(now-lastAt)/1000d):1;
  double step=last==null?0:last.distanceTo(p);
  double heading=last==null?Double.NaN:last.bearingTo(p);
  speed=motion.update(rawSpeed,speedUsable,speedAccuracy,accuracy,step,heading,motionDt);
  if(!speedUsable)rejectedFixes++;
  // Multi-second displacement speed may stay high during genuine braking.
  // Two plausible decreases are required; a one-off GPS collapse is insufficient.
  if(previousValidSpeed>=0&&lastAt>0){
   double dtSeconds=Math.max(.2,(now-lastAt)/1000d);
   double reduction=previousValidSpeed-rawSpeed;
   if(reduction>=.45*dtSeconds&&reduction<=3.0*dtSeconds)
    decelerationStreak=Math.min(5,decelerationStreak+1);
   else if(reduction<-.3*dtSeconds)decelerationStreak=0;
   else decelerationStreak=Math.max(0,decelerationStreak-1);
   if(decelerationStreak>=2)brakingGraceUntil=now+6000;
  }
  boolean brakingGrace=brakingGraceUntil>now&&rawSpeed<=Math.max(1,previousValidSpeed);
  if(last!=null){long dt=now-lastAt;float d=last.distanceTo(p);double inferred=dt>0?d/(dt/1000.0):999;
   if(dt>0&&dt<=RouteGaps.LIMIT_MS&&motion.moving&&!motion.held){
    if(inferred<65&&d>Math.max(3,accuracy*.35))distance+=d;
    if(speed>0.5)movingMs+=dt;
   }
  }
  // Compare reported GNSS speed with displacement over a wider interval, not
  // single-second position jitter. Both values are GPS-derived, so disagreement
  // marks uncertainty; it must never fabricate a replacement vehicle speed.
  if(positionAnchor==null){positionAnchor=new Location(p);positionAnchorAt=now;}
  else if(now-positionAnchorAt>=4000){
   double windowSeconds=(now-positionAnchorAt)/1000.0;
   positionSpeed=positionAnchor.distanceTo(p)/windowSeconds;
   double tolerance=Math.max(3.0,(positionAnchor.getAccuracy()+accuracy)/windowSeconds);
   boolean plausible=windowSeconds<=9&&accuracy<=20&&positionAnchor.getAccuracy()<=20;
   boolean expectedBraking=brakingGrace&&positionSpeed>rawSpeed;
   if(plausible&&!expectedBraking&&Math.abs(positionSpeed-rawSpeed)>tolerance&&
      (positionSpeed>=4.0||rawSpeed>=4.0))speedMismatchSamples++;
   else speedMismatchSamples=Math.max(0,speedMismatchSamples-1);
   if(speedMismatchSamples==2)speedMismatchEvents++;
   positionAnchor=new Location(p);positionAnchorAt=now;
  }
  // Adaptive smoothing: quick response to real acceleration/braking, calm at steady speed.
  // Time-aware alpha keeps behaviour consistent when GPS callbacks are irregular.
  if(previousValidSpeed<0){currentSpeed=speed;filterMode="new fix";}
  else {
   double dtSeconds=Math.max(.2,Math.min(3.0,(now-lastAt)/1000.0));
   double change=Math.abs(speed-currentSpeed);
   double baseAlpha=change>=2.0?.82:change>=.7?.68:.45;
   // Avoid reporting motion from minor GPS drift while stationary.
   if(speed<.6&&currentSpeed<1.5)baseAlpha=.85;
   if(!Float.isNaN(speedAccuracy)&&speedAccuracy>2.5f)baseAlpha=Math.min(baseAlpha,.55);
   double alpha=1-Math.pow(1-baseAlpha,dtSeconds);
   filterMode=baseAlpha>=.68?"responsive":"steady";
   currentSpeed=Math.max(0,currentSpeed+alpha*(speed-currentSpeed));
   if(speed<.35&&currentSpeed<.6)currentSpeed=0;
  }
  // A low GPS speed with deteriorated positional accuracy can be ambiguous,
  // especially around roundabouts. Never invent speed or distance: surface uncertainty.
  if(!brakingGrace&&speed>0.4&&speed<2.3&&accuracy>=7.0f)questionableLowSpeedSamples++;
  else questionableLowSpeedSamples=0;
  boolean suspicious=questionableLowSpeedSamples>=5||speedMismatchSamples>=2;
  gpsConfidenceNote=suspicious?"GPS speed uncertain · check vehicle speed":"";
  if(suspicious)filterMode=speedMismatchSamples>=2?"speed-position-mismatch":"low-speed-uncertain";
  else if(brakingGrace&&speed<previousValidSpeed)filterMode="braking";
  if(!motion.moving){currentSpeed=0;filterMode="stationary-lock";}
  else if(motion.held){filterMode="speed-sample-held";gpsConfidenceNote="GPS speed uncertain · check vehicle speed";}
  lastRawSpeed=rawSpeed;previousValidSpeed=speed;maxSpeed=Math.max(maxSpeed,motion.confirmedPeak);
  try{org.json.JSONArray sample=new org.json.JSONArray();
   sample.put(System.currentTimeMillis());sample.put(Math.round(rawSpeed*100.0)/100.0);
   sample.put(Math.round(currentSpeed*100.0)/100.0);sample.put(accuracy);
   sample.put(Float.isNaN(speedAccuracy)?JSONObject.NULL:Math.round(speedAccuracy*100.0)/100.0);
   sample.put(filterMode);
   sample.put(Double.isNaN(positionSpeed)?JSONObject.NULL:Math.round(positionSpeed*100.0)/100.0);
   sample.put(speedMismatchSamples);
   telemetry.put(sample);
  }catch(Exception ignored){}
  last=p;lastAt=now;lastFixTime=System.currentTimeMillis();
  locationText=String.format(java.util.Locale.US,"%.5f, %.5f",p.getLatitude(),p.getLongitude());
  try { JSONArray pair=new JSONArray();pair.put(p.getLatitude());pair.put(p.getLongitude());pair.put(System.currentTimeMillis());if(afterGap||afterPause)pair.put(afterGap?1:2);points.put(pair); } catch (JSONException ignored) {}
  getSharedPreferences("recovery",0).edit().putLong("started",started).putFloat("distance",(float)distance).putFloat("max",(float)maxSpeed).putLong("moving",movingMs).putString("points",points.toString()).apply();
  sendBroadcast(new Intent(UPDATE).setPackage(getPackageName()));
 }
 private void finish(){
  if(!active)return;
  if(paused){long stopAt=System.currentTimeMillis();recordPause(pausedAt,stopAt);pausedMs+=stopAt-pausedAt;paused=false;pausedAt=0;}
  active=false;currentSpeed=0;
  try{lm.removeUpdates(this);}catch(Exception ignored){}
  // Ignore accidental taps and journeys without meaningful GPS distance.
  if(distance>=20&&points.length()>=3)
   new TripStore(this).save(started,System.currentTimeMillis(),distance,maxSpeed,movingMs,pausedMs,points.toString(),telemetry.toString());
  getSharedPreferences("recovery",0).edit().clear().apply();
  distance=0;maxSpeed=0;currentSpeed=0;movingMs=0;accuracy=0;locationText="Waiting for GPS";lastFixTime=0;lastRawSpeed=0;speedAccuracy=Float.NaN;filterMode="waiting";gpsConfidenceNote="";questionableLowSpeedSamples=0;speedMismatchSamples=0;positionAnchor=null;positionAnchorAt=0;positionSpeed=Double.NaN;decelerationStreak=0;brakingGraceUntil=0;points=new JSONArray();telemetry=new JSONArray();last=null;lastAt=0;
  sendBroadcast(new Intent(UPDATE).setPackage(getPackageName()));
 }
 public void onDestroy(){if(active)try{lm.removeUpdates(this);}catch(Exception ignored){}super.onDestroy();}
 public IBinder onBind(Intent i){return null;}
}
