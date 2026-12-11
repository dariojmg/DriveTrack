package com.drivetrack.app;

import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import java.util.*;
import java.text.*;
import org.json.*;

public class ModernActivity extends MainActivity {
 final int ink=0xff07111c, surface=0xff122534, accent=0xff09ded0,muted=0xff9cb6c8;
 long selectedId=-1;int exportType=0;int monthOffset=0;String searchTerm="";boolean hud=false;
 static final int DETAIL_EXPORT=880;
 LinearLayout panelRoot; TextView digitalSpeed;boolean keepAwake=true; android.webkit.WebView liveMap; TextView mapPending; TextView mapModeSpeed;
 // A low-frequency display-only reverse geocode. No journey data or GPS filtering changes.
 volatile boolean placeLookupBusy=false;
 long lastPlaceLookupAt=0;
 double lookupLat=Double.NaN,lookupLon=Double.NaN;
 String nearbyPlace="";
 double resolvedLat=Double.NaN,resolvedLon=Double.NaN;
 void updatePlaceName(){
  if(!TrackingService.active||TrackingService.lastFixTime<=0||TrackingService.points==null||
     TrackingService.points.length()==0)return;
  if(!getPreferences(0).getBoolean("showPlaceNames",true))return;
  if(placeLookupBusy)return;
  try{
   JSONArray pair=TrackingService.points.getJSONArray(TrackingService.points.length()-1);
   double lat=pair.getDouble(0),lon=pair.getDouble(1),metres=Double.NaN;
   if(!Double.isNaN(lookupLat)){
    float[] d=new float[1];android.location.Location.distanceBetween(lat,lon,lookupLat,lookupLon,d);metres=d[0];
   }
   long now=System.currentTimeMillis();
   if(now-lastPlaceLookupAt<70000 && (Double.isNaN(metres)||metres<400))return;
   if(!android.location.Geocoder.isPresent())return;
   lookupLat=lat;lookupLon=lon;lastPlaceLookupAt=now;placeLookupBusy=true;
   new Thread(()->{
    String label=null;
    try{
     android.location.Geocoder geocoder=new android.location.Geocoder(getApplicationContext(),Locale.getDefault());
     java.util.List<android.location.Address> addresses=geocoder.getFromLocation(lat,lon,1);
     if(addresses!=null&&!addresses.isEmpty()){
      android.location.Address address=addresses.get(0);
      String street=address.getThoroughfare();
      String town=address.getLocality();
      if(town==null||town.isEmpty())town=address.getSubAdminArea();
      if(town==null||town.isEmpty())town=address.getSubLocality();
      if(street!=null&&!street.isEmpty()&&town!=null&&!town.isEmpty()&&!street.equalsIgnoreCase(town))
       label=street+", "+town;
      else if(town!=null&&!town.isEmpty())label=town;
      else if(street!=null&&!street.isEmpty())label=street;
     }
    }catch(Exception ignored){}
    final String name=label;
    runOnUiThread(()->{
     if(name!=null&&!name.isEmpty()){nearbyPlace=name;resolvedLat=lat;resolvedLon=lon;}
     placeLookupBusy=false;
     if(screen==0&&currentLocationValue!=null)updatePlaceDisplay();
    });
   },"DriveTrack-place-name").start();
  }catch(Exception ignored){}
 }
 void updatePlaceDisplay(){
  if(currentLocationValue==null)return;
  String coordinates=TrackingService.active?TrackingService.locationText:"Waiting for GPS";
  if(!getPreferences(0).getBoolean("showPlaceNames",true)||nearbyPlace.isEmpty()||
     TrackingService.lastFixTime<=0){currentLocationValue.setText(coordinates);return;}
  try{
   JSONArray pair=TrackingService.points.getJSONArray(TrackingService.points.length()-1);
   float[] metres=new float[1];
   android.location.Location.distanceBetween(pair.getDouble(0),pair.getDouble(1),resolvedLat,resolvedLon,metres);
   currentLocationValue.setText(metres[0]<=650?nearbyPlace:coordinates);
  }catch(Exception ex){currentLocationValue.setText(coordinates);}
 }
 int px(int v){return (int)(v*getResources().getDisplayMetrics().density+.5f);}
 boolean motionEnabled(){return android.animation.ValueAnimator.areAnimatorsEnabled();}
 class DialScrim extends View {
  final Paint paint=new Paint(3);
  DialScrim(Context c){super(c);setClickable(false);setFocusable(false);}
  @Override protected void onDraw(Canvas canvas){
   float w=getWidth(),h=getHeight();
   float radius=Math.min(w*.45f,h*.37f);
   if(radius<=0)return;
   paint.setShader(new RadialGradient(w/2f,h*.36f,radius,
      new int[]{0xc4081827,0xa2081827,0x7a081827,0x00081827},
      new float[]{0f,.49f,.72f,1f},Shader.TileMode.CLAMP));
   canvas.drawCircle(w/2f,h*.36f,radius,paint);
   paint.setShader(null);
  }
 }

 GradientDrawable round(int color,int radius){GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(px(radius));return g;}
 TextView label(String t,int sp,int col){TextView v=new TextView(this);v.setText(t);v.setTextSize(sp);v.setTextColor(col);v.setFontFeatureSettings("tnum");return v;}
 LinearLayout.LayoutParams margin(int height,int bottom){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,height<0?height:height);p.bottomMargin=px(bottom);return p;}
 LinearLayout vertical(){LinearLayout l=new LinearLayout(this);l.setOrientation(1);return l;}
 void block(LinearLayout parent,View v,int height,int gap){parent.addView(v,margin(height,gap));}
 void headerSmall(LinearLayout parent,String heading,String sub){
  TextView title=label(heading,23,0xfff4f8fb);title.setTypeface(null,1);block(parent,title,-2,2);
  if(sub!=null){TextView desc=label(sub,12,muted);block(parent,desc,-2,10);}
 }
 Button button(String text,int color){Button b=new Button(this);b.setText(text);b.setAllCaps(false);b.setTextSize(14);b.setTypeface(null,1);b.setTextColor(-1);b.setMinHeight(0);b.setMinimumHeight(0);b.setBackgroundTintList(ColorStateList.valueOf(color));return b;}
 LinearLayout tile(String title,String value){
  LinearLayout l=vertical();l.setPadding(px(15),px(13),px(14),px(12));l.setBackground(round(surface,15));
  block(l,label(title,11,muted),-2,6);
  TextView v=label(value,23,-1);v.setTypeface(null,1);l.addView(v);return l;
 }
 void twoStats(LinearLayout holder,String a,String av,String b,String bv){
  LinearLayout row=new LinearLayout(this);
  LinearLayout left=tile(a,av),right=tile(b,bv);
  LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);p.rightMargin=px(5);row.addView(left,p);
  LinearLayout.LayoutParams q=new LinearLayout.LayoutParams(0,-2,1);q.leftMargin=px(5);row.addView(right,q);
  block(holder,row,-2,10);
 }
 // Five cohesive 24x24 rounded-stroke navigation icons, no platform emojis.
 static class NavOutlineIcon extends View {
  final int type;final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
  NavOutlineIcon(Context c,int iconType,int tint){super(c);type=iconType;p.setColor(tint);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.85f);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);}
  void line(Canvas c,float x,float y,float a,float b){c.drawLine(x,y,a,b,p);}
  void circle(Canvas c,float x,float y,float radius){c.drawCircle(x,y,radius,p);}
  void path(Canvas c,float... xy){Path q=new Path();q.moveTo(xy[0],xy[1]);for(int i=2;i<xy.length;i+=2)q.lineTo(xy[i],xy[i+1]);c.drawPath(q,p);}
  @Override protected void onDraw(Canvas original){
   super.onDraw(original);
   if(getWidth()==0||getHeight()==0)return;
   Canvas c=original;int save=c.save();
   float scale=Math.min(getWidth(),getHeight())/24f;
   c.translate((getWidth()-24*scale)/2f,(getHeight()-24*scale)/2f);c.scale(scale,scale);
   switch(type){
    case 0: // Gauge
     c.drawArc(new RectF(3,3,21,21),145,250,false,p);
     line(c,6,17,4.7f,18.3f);line(c,18,17,19.3f,18.3f);
     line(c,12,12.5f,16.4f,8.1f);circle(c,12,12.5f,1.35f);break;
    case 1: // Route
     circle(c,5.5f,18,2.1f);circle(c,18.5f,5.5f,2.1f);
     Path r=new Path();r.moveTo(7.7f,18);r.cubicTo(16.7f,18,6.7f,8,16.3f,5.5f);c.drawPath(r,p);break;
    case 2: // Bar chart
     line(c,3.5f,20.5f,20.5f,20.5f);
     c.drawRoundRect(new RectF(5,12,8,20),.7f,.7f,p);
     c.drawRoundRect(new RectF(10.5f,7.5f,13.5f,20),.7f,.7f,p);
     c.drawRoundRect(new RectF(16,3.5f,19,20),.7f,.7f,p);break;
    case 3: // Petrol pump outline
     c.drawRoundRect(new RectF(4,3.5f,14.5f,21),1.5f,1.5f,p);
     c.drawRoundRect(new RectF(6.5f,6.2f,12,11.3f),.7f,.7f,p);
     line(c,3,21,16,21);line(c,14.5f,8,17.7f,10.5f);
     Path hose=new Path();hose.moveTo(17.7f,10.5f);hose.cubicTo(20.8f,11.7f,20.5f,14.8f,20.5f,18);hose.cubicTo(20.5f,20,18.4f,20,18.4f,18.2f);c.drawPath(hose,p);
     path(c,17.7f,10.5f,18.6f,7.4f,20.5f,6.2f);break;
    default: // Settings gear
     circle(c,12,12,6.4f);circle(c,12,12,2.5f);
     for(int i=0;i<8;i++){double angle=Math.PI*i/4;float dx=(float)Math.cos(angle),dy=(float)Math.sin(angle);line(c,12+7.7f*dx,12+7.7f*dy,12+10.3f*dx,12+10.3f*dy);}
   }
   c.restoreToCount(save);
  }
 }

 @Override void init(String title){
  root=vertical();root.setBackgroundColor(ink);
  root.setOnApplyWindowInsetsListener((v,in)->{
   int top,bottom;
   if(Build.VERSION.SDK_INT>=30){android.graphics.Insets z=in.getInsets(WindowInsets.Type.statusBars()|WindowInsets.Type.navigationBars());top=z.top;bottom=z.bottom;}
   else{top=in.getSystemWindowInsetTop();bottom=in.getSystemWindowInsetBottom();}
   v.setPadding(0,top,0,bottom);return in;
  });
  setContentView(root);root.requestApplyInsets();
  LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);header.setPadding(px(16),px(8),px(16),px(11));
  if(!title.equals("Dashboard")&&!title.equals("History")&&!title.equals("Settings")&&!title.equals("Insights")&&!title.equals("Fuel")){
   TextView back=label("‹",32,accent);back.setGravity(Gravity.CENTER);back.setContentDescription("Back");
   header.addView(back,new LinearLayout.LayoutParams(px(48),px(48)));
   back.setOnClickListener(v->goBackFrom(title));
  }
  TextView brand=label("DT  DriveTrack",19,accent);brand.setTypeface(null,1);header.addView(brand,new LinearLayout.LayoutParams(0,-2,1));

  block(root,header,-2,0);
  body=vertical();body.setPadding(px(12),0,px(12),0);
  if(title.equals("Dashboard")||title.equals("HUD"))root.addView(body,new LinearLayout.LayoutParams(-1,0,1));
  else{ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.addView(body);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));}
  LinearLayout nav=new LinearLayout(this);
  nav.setPadding(px(8),px(5),px(8),px(7));nav.setBackgroundColor(0xff0b1b29);
  String[] titles={"Drive","Trips","Stats","Fuel","Settings"};
  int selected=title.equals("Dashboard")||title.equals("HUD")?0:title.equals("History")?1:title.equals("Insights")?2:title.equals("Fuel")?3:4;
  for(int i=0;i<titles.length;i++){
   final int index=i;boolean activeTab=i==selected;
   LinearLayout item=vertical();item.setGravity(Gravity.CENTER);
   item.setPadding(px(2),px(5),px(2),px(4));
   GradientDrawable tabBackground=round(activeTab?0xff193d49:0xff0b1b29,14);
   if(activeTab)tabBackground.setStroke(px(1),0xff24616a);
   item.setBackground(tabBackground);
   LinearLayout.LayoutParams imagePlacement=new LinearLayout.LayoutParams(px(27),px(27));
   imagePlacement.gravity=Gravity.CENTER_HORIZONTAL;imagePlacement.bottomMargin=px(3);
   item.addView(new NavOutlineIcon(this,index,activeTab?accent:0xff87a4b6),imagePlacement);
   TextView word=label(titles[i],11,activeTab?0xffc6f8ee:0xffa0b7c6);
   word.setTypeface(null,activeTab?1:0);word.setGravity(Gravity.CENTER);
   item.addView(word,new LinearLayout.LayoutParams(-1,px(19)));
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,px(62),1);
   lp.setMargins(px(2),0,px(2),0);nav.addView(item,lp);
   item.setClickable(true);item.setFocusable(true);item.setContentDescription(titles[i]+" tab");
   if(Build.VERSION.SDK_INT>=26)item.setTooltipText(titles[i]);
   item.setOnClickListener(v->{
    if(index==0)showDashboard();else if(index==1)showHistory();else if(index==2)showInsights();else if(index==3)showFuel();else showSettings();
   });
  }
  if(title.equals("Dashboard")||title.equals("History")||title.equals("Insights")||title.equals("Fuel")||title.equals("Settings"))root.addView(nav);
 }
 void goBackFrom(String title){
  if(title.equals("Replay"))showDetail(selectedId);
  else if(title.equals("Details"))showHistory();
   else if(title.equals("Fuel entry"))showFuel();
  else if(title.equals("Insights"))showHistory();
  else if(title.equals("HUD")){getPreferences(0).edit().putBoolean("hud",false).apply();showDashboard();}
  else showDashboard();
 }
 @Override public void onBackPressed(){
  if(screen==8)showFuel();
   else if(screen==2||screen==5)showHistory();
  else if(screen==4){getPreferences(0).edit().putBoolean("hud",false).apply();showDashboard();}
  else super.onBackPressed();
 }
 LinearLayout roundJourneyControl(int iconRes,String title,int color){
  GradientDrawable circle=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
   new int[]{lightenButton(color),color,darkenButton(color)});
  circle.setShape(GradientDrawable.OVAL);
  circle.setStroke(px(2),0xff4cf5e4);
  android.graphics.drawable.RippleDrawable ripple=new android.graphics.drawable.RippleDrawable(
    ColorStateList.valueOf(0x66ffffff),circle,null);
  LinearLayout control=vertical();
  control.setGravity(Gravity.CENTER);
  control.setBackground(ripple);
  control.setElevation(px(9));
  control.setClickable(true);
  control.setFocusable(true);
  control.setOnTouchListener((v,event)->{
   int action=event.getActionMasked();
   if(action==MotionEvent.ACTION_DOWN){
    if(motionEnabled())v.animate().scaleX(.94f).scaleY(.94f).translationZ(-px(1)).setDuration(95).start();
   }else if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL){
    if(motionEnabled())v.animate().scaleX(1f).scaleY(1f).translationZ(0).setDuration(155).start();
    if(action==MotionEvent.ACTION_UP)v.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP);
   }
   return false;
  });
  control.setContentDescription(title.equals("START")?"Start journey":title.equals("STOP")?"Stop and save journey":title+" journey");
  ImageView glyph=new ImageView(this);
  glyph.setImageResource(iconRes);
  glyph.setScaleType(ImageView.ScaleType.FIT_CENTER);
  control.addView(glyph,new LinearLayout.LayoutParams(px(30),px(39)));
  TextView caption=label(title,11,0xffffffff);caption.setTypeface(null,1);caption.setLetterSpacing(.05f);caption.setGravity(Gravity.CENTER);
  control.addView(caption,new LinearLayout.LayoutParams(-1,px(21)));
  return control;
 }
 LinearLayout journeyPill(int drawable,String title,int colour){
  LinearLayout pill=new LinearLayout(this);pill.setGravity(Gravity.CENTER);
  pill.setOrientation(LinearLayout.HORIZONTAL);pill.setPadding(px(12),0,px(12),0);
  GradientDrawable back=round(colour,28);back.setStroke(px(1),0xff4ad7d0);
  pill.setBackground(new android.graphics.drawable.RippleDrawable(ColorStateList.valueOf(0x55ffffff),back,null));
  pill.setClickable(true);pill.setFocusable(true);pill.setMinimumHeight(px(54));
  pill.setElevation(px(3));pill.setContentDescription(title+" journey");
  ImageView icon=new ImageView(this);icon.setImageResource(drawable);
  icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
  pill.addView(icon,new LinearLayout.LayoutParams(px(21),px(23)));
  TextView text=label(title,14,Color.WHITE);text.setTypeface(null,1);
  LinearLayout.LayoutParams space=new LinearLayout.LayoutParams(-2,-2);space.leftMargin=px(8);pill.addView(text,space);
  pill.setOnTouchListener((v,event)->{
   int action=event.getActionMasked();
   if(action==MotionEvent.ACTION_DOWN&&motionEnabled())v.animate().scaleX(.97f).scaleY(.95f).setDuration(95).start();
   if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL){
    if(motionEnabled())v.animate().scaleX(1f).scaleY(1f).setDuration(150).start();
    if(action==MotionEvent.ACTION_UP)v.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP);
   }return false;
  });
  return pill;
 }
 int lightenButton(int color){return Color.rgb(Math.min(255,Color.red(color)+34),Math.min(255,Color.green(color)+34),Math.min(255,Color.blue(color)+34));}
 int darkenButton(int color){return Color.rgb((int)(Color.red(color)*.74),(int)(Color.green(color)*.74),(int)(Color.blue(color)*.74));}
 @Override void showDashboard(){
  screen=0;mapModeSpeed=null;
  hud=getPreferences(0).getBoolean("hud",false);
  if(hud){showHud();return;}
  init("Dashboard");
  if(TrackingService.active&&motionEnabled()){body.setAlpha(0f);body.animate().alpha(1f).setDuration(330).start();}
  if(!TrackingService.active){
   showReadyDashboard();
   return;
  }
  LinearLayout signal=new LinearLayout(this);signal.setPadding(px(14),px(8),px(14),px(8));signal.setGravity(Gravity.CENTER_VERTICAL);
  signal.setBackground(round(surface,16));
  signal.addView(label("◉   GPS · LIVE",11,muted),new LinearLayout.LayoutParams(0,-2,1));
  gpsValue=label("Acquiring signal",12,accent);signal.addView(gpsValue);
  block(body,signal,px(40),5);
  // Two explicit view choices, separate from GPS status.
  LinearLayout switcher=new LinearLayout(this);switcher.setGravity(Gravity.CENTER);
  switcher.setPadding(px(3),px(3),px(3),px(3));switcher.setBackground(round(0xff172c3a,14));
  boolean mapSelected=getPreferences(0).getBoolean("routeFirst",false);
  for(int i=0;i<2;i++){
   final boolean selectMap=i==1;
   TextView choice=label(i==0?"◉  SPEEDOMETER":"▰  MAP + GAUGE",12,mapSelected==selectMap?0xff061c27:muted);
   choice.setTypeface(null,mapSelected==selectMap?1:0);choice.setGravity(Gravity.CENTER);
   choice.setBackground(round(mapSelected==selectMap?0xff24cbbd:0xff172c3a,11));
   LinearLayout.LayoutParams opt=new LinearLayout.LayoutParams(0,px(34),1);
   if(i==0)opt.rightMargin=px(3);switcher.addView(choice,opt);
   choice.setClickable(true);choice.setFocusable(true);
   choice.setContentDescription((selectMap?"Map and gauge":"Speedometer")+" view");
   choice.setOnClickListener(v->{if(mapSelected==selectMap)return;
    v.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP);
    getPreferences(0).edit().putBoolean("routeFirst",selectMap).apply();showDashboard();});
  }
  block(body,switcher,px(40),7);
  FrameLayout dial=new FrameLayout(this);
  dial.setBackground(round(0xff081827,22));dial.setClipToOutline(true);
  boolean routeFirst=getPreferences(0).getBoolean("routeFirst",false);
  gauge=routeFirst?null:new Gauge(this);if(gauge!=null)dial.addView(gauge,new FrameLayout.LayoutParams(-1,-1));
  if(gauge!=null&&motionEnabled()){gauge.setAlpha(0f);gauge.post(()->gauge.animate().alpha(1f).setDuration(275).start());}
  LinearLayout actions=new LinearLayout(this);actions.setGravity(Gravity.CENTER);
  // Center round console-style controls beneath the dial, consistently in every journey state.
  FrameLayout.LayoutParams frame=new FrameLayout.LayoutParams(-1,px(58),Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);
  frame.bottomMargin=px(37);frame.leftMargin=px(44);frame.rightMargin=px(44);
  dial.addView(actions,frame);
  if(!TrackingService.active){
   LinearLayout start=roundJourneyControl(R.drawable.ic_drive_start,"START",0xff00a898);
   actions.addView(start,new LinearLayout.LayoutParams(px(94),px(94)));
   start.setOnClickListener(v->{if(checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)!=android.content.pm.PackageManager.PERMISSION_GRANTED)
    requestPermissions(new String[]{android.Manifest.permission.ACCESS_FINE_LOCATION,android.Manifest.permission.ACCESS_COARSE_LOCATION},42);
    else startJourney();});
  }else{
   LinearLayout pause=journeyPill(TrackingService.paused?R.drawable.ic_drive_resume:R.drawable.ic_drive_pause,TrackingService.paused?"RESUME":"PAUSE",0xff087e79);
   LinearLayout stop=journeyPill(R.drawable.ic_drive_stop,"STOP",0xff263e49);
   LinearLayout.LayoutParams left=new LinearLayout.LayoutParams(0,px(54),1);left.rightMargin=px(9);
   actions.addView(pause,left);actions.addView(stop,new LinearLayout.LayoutParams(0,px(54),1));
   pause.setOnClickListener(v->{startService(new Intent(this,TrackingService.class).setAction(TrackingService.paused?"RESUME":"PAUSE"));handler.postDelayed(()->showDashboard(),200);});
   stop.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("Save this journey?")
    .setMessage("The trip will be saved to History and the dashboard will reset.")
    .setNegativeButton("Cancel",null).setPositiveButton("Save & stop",(d,w)->{startService(new Intent(this,TrackingService.class).setAction("STOP"));handler.postDelayed(()->showDashboard(),300);}).show());
  }
  boolean showMap=getPreferences(0).getBoolean("showLiveMap",true);
  // Let the dial take remaining space; map and stats retain guaranteed heights.
  LinearLayout.LayoutParams dialLayout=new LinearLayout.LayoutParams(-1,0,1);dialLayout.bottomMargin=px(11);body.addView(dial,dialLayout);
  dial.setElevation(px(4));
  if(showMap){
   FrameLayout mini=new FrameLayout(this);mini.setBackground(round(0xff0a2434,16));mini.setClipToOutline(true);
   liveMap=new android.webkit.WebView(this);liveMap.setBackgroundColor(surface);
   liveMap.getSettings().setJavaScriptEnabled(true);
   liveMap.getSettings().setDomStorageEnabled(false);
   mini.addView(liveMap,new FrameLayout.LayoutParams(-1,-1));
   // A vertical shade keeps the speed numerals readable over moving streets.
   View shade=new View(this);
   GradientDrawable overlayShade=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
     new int[]{0xf6081827,0xdb081827,0x66081827,0x00081827});
   shade.setBackground(overlayShade);
   if(!routeFirst)mini.addView(shade,new FrameLayout.LayoutParams(-1,-1));
   View overlay=new View(this);overlay.setClickable(true);overlay.setContentDescription("Open live map");
   mini.addView(overlay,new FrameLayout.LayoutParams(-1,-1));
   TextView mapNote=label("● LIVE TRACK",11,0xffc5f5f0);
   mapNote.setPadding(px(12),px(6),px(12),px(6));mapNote.setBackground(round(0xdd0b1b29,12));
   FrameLayout.LayoutParams notePosition=new FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM|Gravity.LEFT);
   notePosition.leftMargin=px(10);notePosition.bottomMargin=px(9);mini.addView(mapNote,notePosition);

   overlay.setOnClickListener(v->openLiveMap());
   // Slide the live map into the lower cockpit, underneath the gauge and controls.
   FrameLayout.LayoutParams mapLayout=new FrameLayout.LayoutParams(-1,-1);
   dial.addView(mini,0,mapLayout);
   // Put the soft circular scrim above the map but below speed labels/ticks.
   // It gently masks the route under the instrument instead of cutting the line off sharply.
   if(!routeFirst)dial.addView(new DialScrim(this),1,new FrameLayout.LayoutParams(-1,-1));
   else {
    // The map view has a distinct flat digital instrument, not a second analogue speedometer.
    LinearLayout instrument=vertical();instrument.setPadding(px(17),px(10),px(17),px(11));
    instrument.setBackground(round(0xd9091827,19));instrument.setElevation(px(5));
    TextView title=label("LIVE SPEED  ·  MAP VIEW",10,0xffa9c4d1);title.setLetterSpacing(.08f);
    instrument.addView(title);
    mapModeSpeed=label("0 km/h",33,0xffffffff);mapModeSpeed.setTypeface(null,1);
    instrument.addView(mapModeSpeed);
    TextView hint=label("GPS speed · route stays in view",11,0xff74ded5);
    instrument.addView(hint);
    FrameLayout.LayoutParams pos=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.LEFT);
    pos.topMargin=px(18);pos.leftMargin=px(18);dial.addView(instrument,pos);
   }
   if(TrackingService.paused){
    TextView pauseState=label("Ⅱ  PAUSED",12,0xffd5f6f1);
    pauseState.setPadding(px(12),px(7),px(12),px(7));
    pauseState.setBackground(round(0xe0264651,14));
    FrameLayout.LayoutParams statePos=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.RIGHT);
    statePos.topMargin=px(12);statePos.rightMargin=px(12);
    dial.addView(pauseState,statePos);
   }

   if(motionEnabled()){
    mini.setAlpha(0f);mini.setTranslationY(px(75));
    mini.post(()->mini.animate().translationY(0).alpha(1f).setDuration(420)
      .setInterpolator(new android.view.animation.DecelerateInterpolator()).start());
   }
   TextView pending=label("Searching for GPS satellites · Move outdoors for a stronger signal",12,0xffaec6d4);mapPending=pending;
   pending.setGravity(Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);pending.setPadding(px(18),0,px(18),px(145));
   mini.addView(pending,new FrameLayout.LayoutParams(-1,-1));
   if(TrackingService.lastFixTime>0&&TrackingService.active)pending.setVisibility(View.GONE);
   // History-proven renderer. Static north-up camera tracks latest GPS point.
   String html="<!doctype html><html><head><meta name='viewport' content='width=device-width,initial-scale=1,maximum-scale=1'>"
    +"<link rel='stylesheet' href='https://unpkg.com/leaflet@1.9.4/dist/leaflet.css'>"
    +"<style>html,body,#m{height:100%;width:100%;margin:0;background:#303942}.leaflet-container{background:#303942!important}"
    +".leaflet-tile-pane{filter:grayscale(1) invert(1) sepia(.2) hue-rotate(148deg) saturate(.75) brightness(.82) contrast(.92)}"
    +".leaflet-control-attribution{font-size:9px;background:#303942dd!important;color:#d2dee2!important;padding:1px 4px!important}.leaflet-control-attribution a{color:#c0d8df!important}</style></head>"
    +"<body><div id='m'></div><script src='https://unpkg.com/leaflet@1.9.4/dist/leaflet.js'></script>"
    +"<script>try{var m=L.map('m',{zoomControl:false,dragging:false,touchZoom:false,scrollWheelZoom:false,attributionControl:true});m.attributionControl.setPrefix(false);"
    +"L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png',{maxZoom:18,attribution:'&copy; OpenStreetMap contributors'}).addTo(m);"
    +RouteGaps.JS+"var gaps=L.layerGroup().addTo(m);var route=L.polyline([],{color:'#09ded0',weight:5,opacity:1}).addTo(m);"
    +"m.createPane('livePosition');m.getPane('livePosition').style.zIndex=650;m.getPane('livePosition').style.pointerEvents='none';var dot=L.circleMarker([53.03,-7.3],{pane:'livePosition',interactive:false,radius:7,color:'#ffffff',weight:2,fillColor:'#09ded0',fillOpacity:1});"
    +"var shown=null,hasCentred=false;"
    +"window.showRoute=function(points,speed){if(!Array.isArray(points)||!points.length)return;"
    +"var clean=points.filter(p=>Array.isArray(p)&&p.length>=2&&Number.isFinite(p[0])&&Number.isFinite(p[1]));"
    +"if(!clean.length)return;var lastPoint=clean[clean.length-1];var latest=L.latLng(lastPoint[0],lastPoint[1]);route.setLatLngs(splitRoute(clean));gapMarkers(clean,m,gaps);"
    +"if(!shown||lastPoint[3]>0||!(Number.isFinite(speed)&&speed<1.2&&shown.distanceTo(latest)<8))shown=latest;"
    +"dot.setLatLng(shown);if(!m.hasLayer(dot))dot.addTo(m);dot.bringToFront();m.invalidateSize();"
    +"var z=15;var offset=m.getSize().y*"+(routeFirst?"0":"0.16")+";"
    +"var centre=m.unproject(m.project(shown,z).subtract(L.point(0,offset)),z);"
    +"if(!hasCentred){m.setView(centre,z,{animate:false});hasCentred=true;}"
    +"else{m.panTo(centre,{animate:true,duration:0.55,easeLinearity:0.5});}};"
    +"window.moveTo=function(lat,lon){if(Number.isFinite(lat)&&Number.isFinite(lon))window.showRoute([[lat,lon]],0);};"
    +"m.setView([53.03,-7.3],13);setTimeout(function(){m.invalidateSize();},250);"
    +"}catch(err){document.getElementById('m').textContent='Map unavailable; journey recording continues';}"
    +"</script></body></html>";
   liveMap.loadDataWithBaseURL("https://appassets.androidplatform.net/",html,"text/html","UTF-8",null);
  }else {liveMap=null;mapPending=null;}
  dashboardStats=new LinearLayout(this);
  distanceValue=compactCard(dashboardStats,"DISTANCE","0.00 km",true);
  driveTimeValue=compactCard(dashboardStats,"DURATION","00:00",false);
  dashboardStats.setPadding(px(1),px(2),px(1),0);
  block(body,dashboardStats,px(70),8);
  LinearLayout place=tile("⌖   CURRENT LOCATION","Waiting for GPS");place.setPadding(px(15),px(8),px(14),px(7));
  currentLocationValue=(TextView)place.getChildAt(1);currentLocationValue.setTextSize(14);currentLocationValue.setSingleLine(true);
  currentLocationValue.setEllipsize(android.text.TextUtils.TruncateAt.END);
  block(body,place,px(65),6);
  updateDashboard();
 }
 void showReadyDashboard(){
  gpsValue=null;gauge=null;liveMap=null;mapPending=null;distanceValue=null;driveTimeValue=null;currentLocationValue=null;
  LinearLayout status=new LinearLayout(this);status.setGravity(Gravity.CENTER_VERTICAL);
  status.setPadding(px(16),px(13),px(16),px(13));status.setBackground(round(surface,17));
  status.addView(label("◉   GPS STATUS",12,muted),new LinearLayout.LayoutParams(0,-2,1));
  TextView state=label("Ready to record",12,accent);status.addView(state);
  block(body,status,px(53),8);
  LinearLayout center=vertical();center.setGravity(Gravity.CENTER);
  LinearLayout start=roundJourneyControl(R.drawable.ic_drive_start,"START",0xff029e91);
  center.addView(start,new LinearLayout.LayoutParams(px(112),px(112)));
  TextView heading=label("Ready for your journey?",24,Color.WHITE);heading.setTypeface(null,1);heading.setGravity(Gravity.CENTER);
  block(center,heading,-2,px(0));((LinearLayout.LayoutParams)heading.getLayoutParams()).topMargin=px(22);
  TextView subtitle=label("Tap Start to begin recording your drive",14,muted);
  subtitle.setGravity(Gravity.CENTER);block(center,subtitle,-2,8);
  body.addView(center,new LinearLayout.LayoutParams(-1,0,1));
  start.setOnClickListener(v->{start.animate().scaleX(.92f).scaleY(.92f).alpha(.4f).setDuration(140).withEndAction(()->{
   if(checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)!=android.content.pm.PackageManager.PERMISSION_GRANTED)
    requestPermissions(new String[]{android.Manifest.permission.ACCESS_FINE_LOCATION,android.Manifest.permission.ACCESS_COARSE_LOCATION},42);
   else startJourney();
  }).start();});
  LinearLayout recent=vertical();recent.setPadding(px(15),px(13),px(15),px(12));recent.setBackground(round(surface,19));recent.setElevation(px(4));
  LinearLayout top=new LinearLayout(this);top.setGravity(Gravity.CENTER_VERTICAL);
  TextView recentTitle=label("↗  LAST JOURNEY",11,accent);recentTitle.setLetterSpacing(.1f);
  top.addView(recentTitle,new LinearLayout.LayoutParams(0,-2,1));
  top.addView(label("VIEW HISTORY  ›",10,muted));
  block(recent,top,-2,6);
  String summary="No recorded journeys yet",when="Complete a journey to see your route";
  JSONArray trace=null;
  try(TripStore db=new TripStore(this);Cursor cursor=db.all()){
   if(cursor.moveToFirst()){
    double d=cursor.getDouble(cursor.getColumnIndexOrThrow("distance"));
    long startMs=cursor.getLong(cursor.getColumnIndexOrThrow("started"));
    long endMs=cursor.getLong(cursor.getColumnIndexOrThrow("ended"));
    summary=dist(d)+"   •   "+duration(Math.max(0,endMs-startMs));
    when=date(startMs);
    trace=new JSONArray(cursor.getString(cursor.getColumnIndexOrThrow("points")));
   }
  }catch(Exception ignored){}
  LinearLayout content=new LinearLayout(this);content.setGravity(Gravity.CENTER_VERTICAL);
  LinearLayout detail=vertical();
  TextView last=label(summary,19,Color.WHITE);last.setTypeface(null,1);block(detail,last,-2,5);
  TextView caption=label(when,11,muted);caption.setSingleLine(true);caption.setEllipsize(android.text.TextUtils.TruncateAt.END);
  block(detail,caption,-2,0);
  content.addView(detail,new LinearLayout.LayoutParams(0,-2,1));
  RouteSpark spark=new RouteSpark(this,trace);
  LinearLayout.LayoutParams imageSize=new LinearLayout.LayoutParams(px(106),px(62));imageSize.leftMargin=px(8);
  content.addView(spark,imageSize);
  block(recent,content,px(69),0);
  block(body,recent,px(120),12);recent.setOnClickListener(v->showHistory());
 }
 class RouteSpark extends View {
  final JSONArray pts; final Paint pen=new Paint(3);
  RouteSpark(Context c,JSONArray p){super(c);pts=p;setBackground(round(0xff1b3440,12));}
  @Override protected void onDraw(Canvas canvas){
   super.onDraw(canvas);int count=pts==null?0:pts.length();
   float w=getWidth(),h=getHeight();
   pen.setStyle(Paint.Style.STROKE);pen.setStrokeWidth(px(1));pen.setColor(0x3355a3ae);
   for(int i=1;i<=2;i++)canvas.drawLine(px(7),h*i/3,w-px(7),h*i/3,pen);
   if(count<2)return;
   try{
    double minLat=90,maxLat=-90,minLon=180,maxLon=-180;
    for(int i=0;i<count;i++){JSONArray pt=pts.getJSONArray(i);double lat=pt.getDouble(0),lon=pt.getDouble(1);
     minLat=Math.min(minLat,lat);maxLat=Math.max(maxLat,lat);minLon=Math.min(minLon,lon);maxLon=Math.max(maxLon,lon);}
    double scale=Math.min((w-px(18))/Math.max(.00001,maxLon-minLon),(h-px(16))/Math.max(.00001,maxLat-minLat));
    Path line=new Path();float firstX=0,firstY=0,lastX=0,lastY=0;
    for(int i=0;i<count;i++){JSONArray pt=pts.getJSONArray(i);
     float x=(float)(w/2+(pt.getDouble(1)-(minLon+maxLon)/2)*scale);
     float y=(float)(h/2-(pt.getDouble(0)-(minLat+maxLat)/2)*scale);
     if(i==0){line.moveTo(x,y);firstX=x;firstY=y;}else line.lineTo(x,y);lastX=x;lastY=y;}
    pen.setStyle(Paint.Style.STROKE);pen.setColor(accent);pen.setStrokeWidth(px(3));pen.setStrokeCap(Paint.Cap.ROUND);
    pen.setStrokeJoin(Paint.Join.ROUND);canvas.drawPath(line,pen);
    pen.setStyle(Paint.Style.FILL);pen.setColor(accent);canvas.drawCircle(firstX,firstY,px(3),pen);
    pen.setColor(0xffff637b);canvas.drawCircle(lastX,lastY,px(3),pen);
   }catch(Exception ignored){}
  }
 }
 @Override void updateDashboard(){
  updateScreenAwake();
  if(screen==0){
   if(gpsValue!=null){long age=TrackingService.lastAcceptedFixAgeMs();gpsValue.setText(!TrackingService.active?"○ Waiting for GPS":TrackingService.paused?"Ⅱ Paused":!TrackingService.gpsIssue.isEmpty()?TrackingService.gpsIssue:!TrackingService.gpsConfidenceNote.isEmpty()?"◌ "+TrackingService.gpsConfidenceNote:age<0?"○ Acquiring GPS":age>3500?"○ GPS outdated · "+(age/1000)+"s":TrackingService.accuracy<=10?"● Strong · ±"+(int)TrackingService.accuracy+"m":TrackingService.accuracy<=25?"● Fair · ±"+(int)TrackingService.accuracy+"m":"○ Weak · ±"+(int)TrackingService.accuracy+"m");}
   if(distanceValue!=null)distanceValue.setText(dist(TrackingService.distance));
   if(driveTimeValue!=null)driveTimeValue.setText(TrackingService.active?duration(TrackingService.elapsedActiveMs()):"00:00");
   if(currentLocationValue!=null){updatePlaceDisplay();updatePlaceName();}
   if(gauge!=null)gauge.invalidate();
   if(mapModeSpeed!=null)mapModeSpeed.setText(Math.round(TrackingService.visibleSpeed()*(miles?2.236936:3.6))+(miles?" mph":" km/h"));
   if(mapPending!=null){
    boolean fix=TrackingService.lastFixTime>0&&System.currentTimeMillis()-TrackingService.lastFixTime<5000;
    mapPending.setVisibility(fix?View.GONE:View.VISIBLE);
    if(!fix)mapPending.setText(!TrackingService.gpsIssue.isEmpty()?TrackingService.gpsIssue:TrackingService.lastFixTime>0?
      "GPS signal lost · Waiting for accurate coordinates":
      "Recording time "+insightDuration(System.currentTimeMillis()-TrackingService.started)+" · Waiting for first GPS fix (distance starts with GPS)");
   }
   if(liveMap!=null&&TrackingService.active&&TrackingService.lastAcceptedFixAgeMs()>=0&&TrackingService.lastAcceptedFixAgeMs()<3500)updateLiveMap();
  }else if(screen==4&&digitalSpeed!=null)digitalSpeed.setText(String.valueOf(Math.round(TrackingService.visibleSpeed()*(miles?2.236936:3.6))));
 }
 void updateLiveMap(){
  try{
   JSONArray pts=TrackingService.points;
   if(pts==null||pts.length()==0)return;
   JSONArray latest=pts.getJSONArray(pts.length()-1);
   double lat=latest.getDouble(0),lon=latest.getDouble(1);
   if(Math.abs(lat)>90||Math.abs(lon)>180)return;
   liveMap.evaluateJavascript("if(window.showRoute)window.showRoute("+pts.toString()+","+TrackingService.visibleSpeed()+");",null);
  }catch(Exception ignored){}
 }
 void openLiveMap(){
  // The full-screen live view uses the device's mapping application until a journey is saved.
  if(TrackingService.active&&TrackingService.points!=null&&TrackingService.points.length()>0){
   try{
    JSONArray point=TrackingService.points.getJSONArray(TrackingService.points.length()-1);
    android.net.Uri uri=android.net.Uri.parse("geo:"+point.getDouble(0)+","+point.getDouble(1)+"?q="+point.getDouble(0)+","+point.getDouble(1));
    startActivity(new Intent(Intent.ACTION_VIEW,uri));
   }catch(Exception e){Toast.makeText(this,"Location unavailable",Toast.LENGTH_SHORT).show();}
  }else Toast.makeText(this,"Start a journey to view your live location",Toast.LENGTH_SHORT).show();
 }
 void updateScreenAwake(){
  if(keepAwake&&TrackingService.active&&!TrackingService.paused&&(screen==0||screen==4)&&hasWindowFocus())
   getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
  else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
 }
 @Override protected void onResume(){super.onResume();keepAwake=getPreferences(0).getBoolean("keepAwake",true);updateScreenAwake();}
 @Override protected void onPause(){getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);super.onPause();}
 @Override public void onWindowFocusChanged(boolean hasFocus){super.onWindowFocusChanged(hasFocus);updateScreenAwake();}
 void showHud(){
  screen=4;init("HUD");
  TextView note=label("MINIMAL DRIVING MODE · stationary interaction only",11,muted);note.setGravity(Gravity.CENTER);block(body,note,-2,12);
  digitalSpeed=label("0",110,-1);digitalSpeed.setGravity(Gravity.CENTER);digitalSpeed.setTypeface(null,1);
  body.addView(digitalSpeed,new LinearLayout.LayoutParams(-1,0,1));
  TextView units=label(miles?"mph":"km/h",20,accent);units.setGravity(Gravity.CENTER);block(body,units,-2,20);
  Button back=button("Return to dashboard",surface);block(body,back,px(50),12);
  back.setOnClickListener(v->{getPreferences(0).edit().putBoolean("hud",false).apply();hud=false;showDashboard();});
  updateDashboard();
  handler.postDelayed(new Runnable(){public void run(){if(screen==4){updateDashboard();handler.postDelayed(this,1000);}}},1000);
 }
 static class GpsReport {
  boolean available=false;double median=Double.NaN;int count=0;long firstFix=0,signalGap=0,pauseGap=0,tail=0;String status="No GPS samples",detail="No GPS diagnostics available.";
 }
 static ArrayList<long[]> pauseIntervals(JSONArray samples,long pauseMs){
  ArrayList<long[]> ranges=new ArrayList<>();long last=0,longest=0,from=0,to=0;
  for(int i=0;i<samples.length();i++){JSONArray row=samples.optJSONArray(i);if(row==null)continue;
   if("pause".equals(row.optString(0,""))){long p=row.optLong(1,0),q=row.optLong(2,0);if(p>0&&q>=p)ranges.add(new long[]{p,q,1});continue;}
   long t=row.optLong(0,0);if(t<=0)continue;if(last>0&&t-last>longest){longest=t-last;from=last;to=t;}last=t;
  }
  if(ranges.isEmpty()&&pauseMs>30000&&longest>=30000&&Math.abs(longest-pauseMs)<=Math.max(15000,pauseMs/15))
   ranges.add(new long[]{from,to,0});
  return ranges;
 }
 static long overlap(long a,long b,ArrayList<long[]> pauses){
  long result=0;for(long[] p:pauses)result+=Math.max(0,Math.min(b,p[1])-Math.max(a,p[0]));
  return Math.min(Math.max(0,b-a),result);
 }
 GpsReport gpsReport(long started,long ended,long pausedMs,String serialized){
  GpsReport r=new GpsReport();
  try{
   JSONArray samples=new JSONArray(serialized==null?"[]":serialized);
   ArrayList<long[]> pauses=pauseIntervals(samples,pausedMs);
   ArrayList<Double> accuracyList=new ArrayList<>();long first=0,prev=0;
   for(int i=0;i<samples.length();i++){JSONArray row=samples.optJSONArray(i);if(row==null||row.length()<4||"pause".equals(row.optString(0,"")))continue;
    long t=row.optLong(0,0);double acc=row.optDouble(3,Double.NaN);if(t<=0||Double.isNaN(acc)||acc<0)continue;
    if(first==0)first=t;
    if(prev>0&&t>prev){long gap=t-prev,p=overlap(prev,t,pauses);r.signalGap=Math.max(r.signalGap,gap-p);r.pauseGap=Math.max(r.pauseGap,p);}
    prev=t;accuracyList.add(acc);
   }
   if(accuracyList.size()<2)return r;
   r.available=true;r.count=accuracyList.size();Collections.sort(accuracyList);r.median=accuracyList.get(accuracyList.size()/2);
   r.firstFix=Math.max(0,first-started);r.tail=Math.max(0,ended-prev-overlap(prev,ended,pauses));
   r.signalGap=Math.max(r.signalGap,r.tail);
   boolean warn=r.median>15||r.signalGap>10000||r.firstFix>30000;r.status=warn?"GPS: Review":"GPS: Good";
   StringBuilder d=new StringBuilder();
   d.append("Median accuracy: ").append(String.format(Locale.getDefault(),"%.1f m",r.median));
   d.append(" · First fix: ").append(insightDuration(r.firstFix));
   d.append("\nLongest GPS gap excluding pauses: ").append(insightDuration(r.signalGap));
   if(r.pauseGap>0)d.append("\nRecording paused: ").append(insightDuration(r.pauseGap)).append(!pauses.isEmpty()&&pauses.get(0)[2]==0?" (estimated for older journey)":" (recorded)");
   if(r.tail>5000)d.append("\nGPS unavailable near journey end: ").append(insightDuration(r.tail)).append(" · cause unknown");
   if(r.signalGap>5000)d.append("\nMissing GPS positions cannot be reconstructed.");
   if(warn)d.append("\nReview advised: GPS gaps, slow fix or reduced accuracy.");else d.append("\nNo major GPS reception warning.");
   r.detail=d.toString();
  }catch(Exception ignored){}return r;
 }
 @Override void showHistory(){
  screen=1;init("History");headerSmall(body,"Your journeys","All your drives, organised by date");
  try(TripStore db=new TripStore(this);Cursor c=db.all()){
   int count=0;double sum=0;long totalMs=0;
   while(c.moveToNext()){count++;sum+=c.getDouble(c.getColumnIndexOrThrow("distance"));
    totalMs+=Math.max(0,c.getLong(c.getColumnIndexOrThrow("ended"))-c.getLong(c.getColumnIndexOrThrow("started"))-c.getLong(c.getColumnIndexOrThrow("pausedms")));
   }
   twoStats(body,"TOTAL DISTANCE",dist(sum),"JOURNEYS",String.valueOf(count));
   TextView drivingTime=label("◷   "+duration(totalMs)+" recorded drive time",13,muted);block(body,drivingTime,-2,12);
  }

  LinearLayout filters=new LinearLayout(this);
  Button earlier=button("‹",surface),later=button("›",surface);
  Calendar month=Calendar.getInstance();month.add(Calendar.MONTH,monthOffset);
  TextView period=label(new SimpleDateFormat("MMMM yyyy",Locale.getDefault()).format(month.getTime()),15,-1);period.setGravity(Gravity.CENTER);
  filters.addView(earlier,new LinearLayout.LayoutParams(px(50),px(42)));
  filters.addView(period,new LinearLayout.LayoutParams(0,px(42),1));
  filters.addView(later,new LinearLayout.LayoutParams(px(50),px(42)));
  block(body,filters,px(46),8);
  earlier.setOnClickListener(v->{monthOffset--;showHistory();});
  later.setOnClickListener(v->{if(monthOffset<0){monthOffset++;showHistory();}});
  EditText search=new EditText(this);search.setSingleLine(true);search.setTextSize(14);search.setTextColor(-1);search.setHintTextColor(muted);
  search.setHint("Search journey names");search.setBackground(round(surface,12));search.setPadding(px(14),0,px(14),0);
  search.setText(searchTerm);block(body,search,px(47),8);
  LinearLayout entries=vertical();block(body,entries,-2,8);
  Runnable load=()->{
   entries.removeAllViews();
   int n=0;
   try(TripStore db=new TripStore(this);Cursor c=db.all()){
    while(c.moveToNext()){
     long start=c.getLong(c.getColumnIndexOrThrow("started"));
     Calendar t=Calendar.getInstance();t.setTimeInMillis(start);
     if(t.get(Calendar.YEAR)!=month.get(Calendar.YEAR)||t.get(Calendar.MONTH)!=month.get(Calendar.MONTH))continue;
     long id=c.getLong(c.getColumnIndexOrThrow("id"));
     String title=c.getString(c.getColumnIndexOrThrow("title"));if(title==null||title.trim().isEmpty())title="Journey · "+new SimpleDateFormat("HH:mm",Locale.getDefault()).format(new Date(start));
     if(!title.toLowerCase(Locale.ROOT).contains(searchTerm.toLowerCase(Locale.ROOT)))continue;
     n++;
     String dis=dist(c.getDouble(c.getColumnIndexOrThrow("distance")));
     double max=c.getDouble(c.getColumnIndexOrThrow("maxspeed"));
     long time=c.getLong(c.getColumnIndexOrThrow("ended"))-start-c.getLong(c.getColumnIndexOrThrow("pausedms"));
     LinearLayout card=new LinearLayout(this);card.setGravity(Gravity.CENTER_VERTICAL);card.setPadding(px(9),px(9),px(10),px(9));card.setBackground(round(surface,17));
     String geojson=c.getString(c.getColumnIndexOrThrow("points"));
     View thumbnail=new RouteThumbnail(this,geojson);
     LinearLayout.LayoutParams thumbLp=new LinearLayout.LayoutParams(px(78),px(82));thumbLp.rightMargin=px(12);
     card.addView(thumbnail,thumbLp);
     LinearLayout info=vertical();card.addView(info,new LinearLayout.LayoutParams(0,-2,1));
     LinearLayout heading=new LinearLayout(this);heading.setGravity(Gravity.CENTER_VERTICAL);
     TextView tripName=label(title,17,-1);tripName.setTypeface(null,1);
     heading.addView(tripName,new LinearLayout.LayoutParams(0,-2,1));
     TextView menu=label("⋮",25,muted);menu.setGravity(Gravity.CENTER);
     menu.setContentDescription("Options for "+title);menu.setClickable(true);
     heading.addView(menu,new LinearLayout.LayoutParams(px(44),px(42)));
     block(info,heading,-2,2);
     block(info,label(date(start)+"   ·   "+duration(time),11,muted),-2,7);
     TextView figures=label(dis+"   ·   "+speed(max)+" max",13,accent);figures.setTypeface(null,1);block(info,figures,-2,2);
     GpsReport report=gpsReport(start,c.getLong(c.getColumnIndexOrThrow("ended")),c.getLong(c.getColumnIndexOrThrow("pausedms")),c.getString(c.getColumnIndexOrThrow("telemetry")));
     block(info,label(report.status,10,report.available?(report.status.contains("Review")?0xffffbc79:0xff82dacd):muted),-2,0);
     block(entries,card,px(104),8);
     card.setOnClickListener(v->showDetail(id));
     menu.setOnClickListener(v->{
      PopupMenu popup=new PopupMenu(this,menu);
      popup.getMenu().add("View journey");
      popup.getMenu().add("Rename / add notes");
      popup.getMenu().add("Export GPX");
      popup.getMenu().add("Export CSV");
      popup.getMenu().add("Export JSON");
      popup.getMenu().add("Delete journey");
      final String editTitle=tripName.getText().toString(),editNotes=tripNotesFor(id);
      popup.setOnMenuItemClickListener(item->{
       String choice=item.getTitle().toString();
       if(choice.equals("View journey"))showDetail(id);
       else if(choice.equals("Rename / add notes"))editTrip(id,editTitle,editNotes);
       else if(choice.startsWith("Export "))exportTrip(id,choice.substring(7));
       else if(choice.equals("Delete journey"))confirmDeleteJourney(id);
       return true;
      });
      popup.show();
     });
    }
   }
   if(n==0)block(entries,label("No journeys for this month or search.",14,muted),-2,10);
  };
  search.addTextChangedListener(new android.text.TextWatcher(){
   public void beforeTextChanged(CharSequence s,int a,int c,int d){}
   public void onTextChanged(CharSequence s,int start,int before,int count){searchTerm=s.toString();load.run();}
   public void afterTextChanged(android.text.Editable e){}
  });
  load.run();
  Button insights=button("↗  View detailed statistics",surface);block(body,insights,px(45),8);insights.setOnClickListener(v->showInsights());
  Button export=button("Export journey history · JSON",surface);block(body,export,px(45),16);export.setOnClickListener(v->exportJourneys());
 }
 @Override void showDetail(long id){
  selectedId=id;screen=2;init("Details");
  try(TripStore db=new TripStore(this);Cursor c=db.one(id)){
   if(!c.moveToFirst())return;
   long started=c.getLong(c.getColumnIndexOrThrow("started")),ended=c.getLong(c.getColumnIndexOrThrow("ended"));
   long pause=c.getLong(c.getColumnIndexOrThrow("pausedms")),moving=c.getLong(c.getColumnIndexOrThrow("movingms"));
   double metres=c.getDouble(c.getColumnIndexOrThrow("distance")),max=c.getDouble(c.getColumnIndexOrThrow("maxspeed"));
   String tripTitle=c.getString(c.getColumnIndexOrThrow("title"));if(tripTitle==null||tripTitle.trim().isEmpty())tripTitle="Journey";
   String notes=c.getString(c.getColumnIndexOrThrow("notes"));if(notes==null)notes="";
   final String origTitle=tripTitle,origNotes=notes;
   headerSmall(body,tripTitle,date(started));
   GpsReport gps=gpsReport(started,ended,pause,c.getString(c.getColumnIndexOrThrow("telemetry")));
   LinearLayout gpsCard=vertical();gpsCard.setPadding(px(14),px(11),px(14),px(11));
   gpsCard.setBackground(round(surface,14));
   TextView gpsTitle=label(gps.status,14,gps.available?(gps.status.contains("Review")?0xffffbc79:0xff82dacd):muted);
   gpsTitle.setTypeface(null,1);block(gpsCard,gpsTitle,-2,6);
   block(gpsCard,label(gps.detail,12,0xffc0d1dd),-2,0);
   block(body,gpsCard,-2,11);
   if(!notes.trim().isEmpty()){
    LinearLayout noteCard=tile("NOTES",notes);
    ((TextView)noteCard.getChildAt(1)).setTextSize(14);
    block(body,noteCard,-2,10);
   }
   Button edit=button("✎  Rename / add notes",surface);block(body,edit,px(46),10);
   edit.setOnClickListener(v->editTrip(id,origTitle,origNotes));
   JSONArray coords=new JSONArray(c.getString(c.getColumnIndexOrThrow("points")));
   FrameLayout mapFrame=new FrameLayout(this);mapFrame.setBackground(round(surface,15));
   block(body,mapFrame,px(260),8);showStreetMap(mapFrame,coords);
   // A transparent preview shield allows the parent page to scroll normally. Tap to explore.
   View previewTap=new View(this);previewTap.setContentDescription("Expand journey map");
   previewTap.setClickable(true);
   mapFrame.addView(previewTap,new FrameLayout.LayoutParams(-1,-1));
   previewTap.setOnClickListener(v->openFullMap(id));
   Button replay=button("▶  Replay this journey",0xff146a67);block(body,replay,px(48),8);replay.setOnClickListener(v->showReplay(id));
   Button expandMap=button("⛶  Expand interactive map",0xff17635b);
   block(body,expandMap,px(46),8);expandMap.setOnClickListener(v->openFullMap(id));
   Button mapFallback=button("Show offline GPS trace",surface);block(body,mapFallback,px(42),12);
   mapFallback.setOnClickListener(v->{mapFrame.removeAllViews();mapFrame.addView(new RouteView(this,coords),new FrameLayout.LayoutParams(-1,-1));});
   twoStats(body,"DISTANCE",dist(metres),"TOP SPEED",speed(max));
   double[] fuelEconomy=latestFuelEconomy();
   if(fuelEconomy!=null)
    block(body,label("Estimated petrol cost: "+euro(Math.round((metres/1000d)*fuelEconomy[1]*100))+" · based on your latest full-to-full fuel rate, not measured consumption for this journey.",12,muted),-2,12);
   long effective=Math.max(0,ended-started-pause);
   twoStats(body,"ACTIVE TIME",exactDuration(effective),"MOVING AVG",speed(metres/Math.max(1,moving/1000d)));
   twoStats(body,"TOTAL ELAPSED",exactDuration(Math.max(0,ended-started)),"PAUSED",exactDuration(pause));
   LinearLayout technical=vertical();
   twoStats(technical,"OVERALL AVG",speed(metres/Math.max(1,effective/1000d)),"STOPPED",exactDuration(Math.max(0,effective-moving)));
   twoStats(technical,"MOVING",exactDuration(moving),"GPS POINTS",String.valueOf(coords.length()));
   Button detailToggle=button("Technical details   ⌄",surface);block(body,detailToggle,px(44),8);
   technical.setVisibility(View.GONE);block(body,technical,-2,5);
   detailToggle.setOnClickListener(v->{boolean opening=technical.getVisibility()!=View.VISIBLE;
    technical.setVisibility(opening?View.VISIBLE:View.GONE);
    detailToggle.setText(opening?"Technical details   ⌃":"Technical details   ⌄");
   });
   String telemetry=c.getString(c.getColumnIndexOrThrow("telemetry"));
   try{JSONArray samples=new JSONArray(telemetry==null?"[]":telemetry);
    int speedCount=0,pauseCount=0;
    for(int i=0;i<samples.length();i++){
     JSONArray row=samples.optJSONArray(i);
     if(row==null)continue;
     if("pause".equals(row.optString(0,"")))pauseCount++;
     else if(row.length()>=3&&row.optLong(0,0)>0)speedCount++;
    }
    String sampleDescription=speedCount==0?"GPS diagnostics unavailable for this older journey":"GPS diagnostics: "+speedCount+" speed readings"+(pauseCount>0?" · "+pauseCount+" pause event"+(pauseCount==1?"":"s"):"");
    block(technical,label(sampleDescription,13,muted),-2,9);
     if(samples.length()>2){
      block(body,label("SPEED THROUGHOUT JOURNEY",12,muted),-2,7);
      block(body,new JourneySpeedTimeline(this,samples,started,ended,pause),px(218),10);
      block(body,label("Aqua: GPS · Blue: displayed · Orange: paused · Line breaks: GPS unavailable",11,muted),-2,10);
     }
   }catch(Exception ignored){}
   LinearLayout exports=new LinearLayout(this);
   for(String kind:new String[]{"GPX","CSV","JSON"}){
    Button b=button("Export "+kind,surface);exports.addView(b,new LinearLayout.LayoutParams(0,px(48),1));
    b.setOnClickListener(v->exportTrip(id,kind));
   }
   block(body,exports,px(49),14);
   Button remove=button("Delete this journey",0xff693039);
   remove.setTextColor(0xffffc2c6);
   block(body,remove,px(48),20);
   remove.setOnClickListener(v->confirmDeleteJourney(id));
  }catch(Exception e){block(body,label("Could not load journey: "+e.getMessage(),14,muted),-2,0);}
 }
 String tripNotesFor(long id){
  try(TripStore db=new TripStore(this);Cursor c=db.one(id)){
   if(c.moveToFirst()){String notes=c.getString(c.getColumnIndexOrThrow("notes"));return notes==null?"":notes;}
  }
  return "";
 }
 void confirmDeleteJourney(long id){
  new AlertDialog.Builder(this)
   .setTitle("Delete this journey?")
   .setMessage("This will permanently delete this journey and its GPS route. Other journeys will not be affected.")
   .setNegativeButton("Cancel",null)
   .setPositiveButton("Delete journey",(dialog,which)->{
    try(TripStore db=new TripStore(this)){db.deleteOne(id);}
    Toast.makeText(this,"Journey deleted",Toast.LENGTH_SHORT).show();
    showHistory();
   }).show();
 }
 void openFullMap(long id){
  Intent i=new Intent(this,JourneyMapActivity.class);
  i.putExtra("journey_id",id);
  startActivity(i);
 }
 void editTrip(long id,String title,String notes){
  LinearLayout form=vertical();form.setPadding(px(20),0,px(20),0);
  EditText name=new EditText(this);name.setSingleLine(true);name.setHint("e.g. Home to golf club");name.setText(title.equals("Journey")?"":title);form.addView(name);
  EditText memo=new EditText(this);memo.setHint("Optional notes");memo.setMinLines(2);memo.setText(notes);form.addView(memo);
  new AlertDialog.Builder(this).setTitle("Journey details").setView(form).setNegativeButton("Cancel",null).setPositiveButton("Save",(d,w)->{
   try(TripStore store=new TripStore(this)){store.rename(id,name.getText().toString().trim(),memo.getText().toString().trim());}showDetail(id);
  }).show();
 }
 // Exact duration for saved journey details; compact formatting elsewhere remains unchanged.
 String exactDuration(long ms){
  long seconds=Math.max(0,ms/1000),days=seconds/86400,hours=seconds/3600%24,minutes=seconds/60%60,secs=seconds%60;
  if(days>0)return days+"d "+hours+"h "+minutes+"m "+secs+"s";
  if(seconds>=3600)return (seconds/3600)+"h "+minutes+"m "+secs+"s";
  if(seconds>=60)return (seconds/60)+"m "+secs+"s";
  return secs+"s";
 }
 String insightDuration(long ms){
  long minutes=Math.max(0,ms/60000),days=minutes/1440,hours=minutes/60%24,mins=minutes%60;
  if(days>0)return days+"d "+hours+"h "+mins+"m";
  if(minutes>=60)return (minutes/60)+"h "+mins+"m";
  if(minutes>0)return minutes+"m";
  return Math.max(0,ms/1000)+"s";
 }
 void showInsights(){
  screen=5;init("Insights");headerSmall(body,"Driving insights","Totals calculated from saved journeys");
  int count=0;double metres=0,longest=0,highest=0;long duration=0;
  TreeMap<String,Double> months=new TreeMap<>();
  try(TripStore db=new TripStore(this);Cursor c=db.all()){
   while(c.moveToNext()){
    count++;double d=c.getDouble(c.getColumnIndexOrThrow("distance"));metres+=d;longest=Math.max(longest,d);
    highest=Math.max(highest,c.getDouble(c.getColumnIndexOrThrow("maxspeed")));
    duration+=Math.max(0,c.getLong(c.getColumnIndexOrThrow("ended"))-c.getLong(c.getColumnIndexOrThrow("started"))-c.getLong(c.getColumnIndexOrThrow("pausedms")));
    String month=new SimpleDateFormat("yyyy-MM",Locale.ROOT).format(new Date(c.getLong(c.getColumnIndexOrThrow("started"))));
    months.put(month,months.getOrDefault(month,0d)+d);
   }
  }
  twoStats(body,"JOURNEYS",""+count,"TOTAL DISTANCE",dist(metres));
  twoStats(body,"DRIVE TIME",insightDuration(duration),"TOP SPEED",speed(highest));
  twoStats(body,"AVG JOURNEY",dist(count==0?0:metres/count),"LONGEST",dist(longest));
  headerSmall(body,"Fuel and running costs","Purchases recorded in the Fuel tab");
  long petrolCents=0,petrolMilli=0;int petrolEntries=0;
  try(TripStore db=new TripStore(this);Cursor c=db.fuelAll()){
   while(c.moveToNext()){
    petrolCents+=c.getLong(c.getColumnIndexOrThrow("amount_cents"));
    petrolMilli+=c.getLong(c.getColumnIndexOrThrow("litres_milli"));petrolEntries++;
   }
  }
  if(petrolEntries==0)block(body,label("No petrol purchases yet. Use the Fuel tab to record your first fill-up.",13,muted),-2,12);
  else{
   twoStats(body,"TOTAL FUEL SPEND",euro(petrolCents),"FUEL PURCHASED",litreAmount(petrolMilli));
   double[] economy=latestFuelEconomy();
   if(economy==null)block(body,label("Add two full-tank odometer readings to calculate fuel efficiency and cost per kilometre.",12,muted),-2,12);
   else twoStats(body,"CONSUMPTION",String.format(Locale.getDefault(),"%.1f L/100km",economy[0]),"FUEL COST / KM",String.format(Locale.getDefault(),"€%.3f",economy[1]));
  }
  showFuelDistanceComparison(body);
  headerSmall(body,"Speed insights","Speed samples from your recorded journeys");
  ArrayList<Float> journeyAverages=new ArrayList<>();float[] speedBuckets=new float[6];
  int reviewCount=0,unavailableCount=0;
  int journeysWithSamples=0;double combined=0;long samplesCount=0;
  try(TripStore store=new TripStore(this);Cursor row=store.all()){
   while(row.moveToNext()){
    String raw=row.getString(row.getColumnIndexOrThrow("telemetry"));if(raw==null)continue;
    GpsReport report=gpsReport(row.getLong(row.getColumnIndexOrThrow("started")),row.getLong(row.getColumnIndexOrThrow("ended")),row.getLong(row.getColumnIndexOrThrow("pausedms")),raw);
    if(!report.available)unavailableCount++;
    else if(report.status.contains("Review"))reviewCount++;
    JSONArray samples=new JSONArray(raw);if(samples.length()<2)continue;journeysWithSamples++;
    double tripTotal=0;long tripCount=0;
    for(int i=0;i<samples.length();i++){
     JSONArray v=samples.optJSONArray(i);if(v==null||v.length()<3||"pause".equals(v.optString(0,"")))continue;
     double kmh=Math.max(0,v.optDouble(2,0)*3.6);
     speedBuckets[Math.min(5,(int)(kmh/20))]++;
     combined+=kmh;samplesCount++;
     tripTotal+=kmh;tripCount++;
    }
    if(tripCount>0)journeyAverages.add((float)(tripTotal/tripCount));
   }
  }catch(Exception ignored){}
  Collections.reverse(journeyAverages);
  if(samplesCount==0)block(body,label("No detailed speed samples in saved trips yet",13,muted),-2,12);
  else{
   twoStats(body,"SAMPLED AVG",String.format(Locale.getDefault(),"%.1f km/h",combined/samplesCount),"TRIPS WITH DATA",""+journeysWithSamples);
   TextView trendTitle=label("Average speed by journey",18,0xfff4f8fb);trendTitle.setTypeface(null,1);block(body,trendTitle,-2,6);
   block(body,label(journeyAverages.size()+" journeys with usable speed readings · oldest to newest",12,muted),-2,7);
   float[] vals=new float[journeyAverages.size()];
   for(int i=0;i<vals.length;i++)vals[i]=journeyAverages.get(i);
   block(body,new SpeedChart(this,vals,false),px(216),7);
   block(body,label("Each point is one journey's average GPS sample speed, not elapsed-time speed.",11,muted),-2,16);
   block(body,label("GPS data quality  ·  "+reviewCount+" review  ·  "+unavailableCount+" without diagnostics",12,0xffc9d7e1),-2,14);
   block(body,label("Speed distribution",15,0xfff4f8fb),-2,2);
   block(body,label("Share of GPS readings in each speed range · % of samples",11,muted),-2,7);
   block(body,new SpeedChart(this,speedBuckets,true),px(152),16);
   block(body,label("Sampled averages depend on GPS availability, not vehicle odometer data.",12,muted),-2,14);
  }
  headerSmall(body,"Distance by month","Distance recorded in each calendar month");
  if(months.isEmpty())block(body,label("No journeys recorded yet",14,muted),-2,5);
  double maxMonth=1;for(double v:months.values())maxMonth=Math.max(maxMonth,v);
  for(Map.Entry<String,Double> item:months.entrySet()){
   block(body,label(item.getKey()+"      "+dist(item.getValue()),13,-1),-2,5);
   LinearLayout rail=new LinearLayout(this);rail.setBackground(round(surface,8));
   View fill=new View(this);fill.setBackground(round(accent,8));
   rail.addView(fill,new LinearLayout.LayoutParams(Math.max(px(3),(int)(getResources().getDisplayMetrics().widthPixels*.77*item.getValue()/maxMonth)),px(11)));
   block(body,rail,px(11),14);
  }
 }
 void showReplay(long id){
  screen=6;init("Replay");headerSmall(body,"Journey replay","Explore your recorded drive");
  JSONArray track;JSONArray samples=new JSONArray();long started=0,ended=0;
  try(TripStore db=new TripStore(this);Cursor c=db.one(id)){
   if(!c.moveToFirst())return;
   track=new JSONArray(c.getString(c.getColumnIndexOrThrow("points")));
   String raw=c.getString(c.getColumnIndexOrThrow("telemetry"));
   if(raw!=null)samples=new JSONArray(raw);
   started=c.getLong(c.getColumnIndexOrThrow("started"));ended=c.getLong(c.getColumnIndexOrThrow("ended"));
  }catch(Exception e){Toast.makeText(this,"Unable to load journey",Toast.LENGTH_LONG).show();return;}
  if(track.length()<2){block(body,label("Not enough GPS points for replay",14,muted),-2,10);return;}
  boolean timed=track.optJSONArray(0)!=null&&track.optJSONArray(0).length()>=3;
  long firstTime=timed?track.optJSONArray(0).optLong(2):started;
  long lastTime=timed?track.optJSONArray(track.length()-1).optLong(2):ended;
  if(lastTime<=firstTime){timed=false;firstTime=started;lastTime=Math.max(started+1000,ended);}
  final boolean hasTimestamps=timed;
  final long initialTime=firstTime;
  final long replayDuration=Math.max(1000,lastTime-firstTime);
  final JSONArray gpsSamples=samples;
  block(body,label(hasTimestamps?"Playback using recorded GPS timestamps":"Approximate route replay · timestamps unavailable",12,muted),-2,9);

  android.webkit.WebView replayMap=new android.webkit.WebView(this);
  replayMap.getSettings().setJavaScriptEnabled(true);replayMap.setBackgroundColor(0xff26353d);
  block(body,replayMap,px(355),10);
  String html="<!doctype html><html><head><meta name='viewport' content='width=device-width,initial-scale=1'>"
   +"<link rel='stylesheet' href='https://unpkg.com/leaflet@1.9.4/dist/leaflet.css'>"
   +"<style>html,body,#map{height:100%;margin:0;background:#303942}.leaflet-tile-pane{filter:grayscale(1) invert(1) sepia(.2) hue-rotate(148deg) saturate(.8) brightness(.8)}"
   +".leaflet-control-attribution{font-size:9px;background:#27353ee0!important;color:white!important}</style></head><body><div id='map'></div>"
   +"<script src='https://unpkg.com/leaflet@1.9.4/dist/leaflet.js'></script><script>"
   +"var pts="+track.toString()+";var m=L.map('map');m.attributionControl.setPrefix(false);"
   +"L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png',{attribution:'&copy; OpenStreetMap contributors',maxZoom:18}).addTo(m);"
   +RouteGaps.JS+"var ll=pts.map(p=>[p[0],p[1]]);var full=L.polyline(splitRoute(pts),{color:'#526d72',weight:4}).addTo(m);gapMarkers(pts,m,L.layerGroup().addTo(m));"
   +"var done=L.polyline([],{color:'#09ded0',weight:5}).addTo(m);"
   +"var dot=L.circleMarker(ll[0],{radius:8,color:'#ffffff',weight:2,fillColor:'#09ded0',fillOpacity:1}).addTo(m);"
   +"m.fitBounds(full.getBounds(),{padding:[24,24],maxZoom:16});"
   +"window.replayAt=function(f){var n=Math.max(0,Math.min(ll.length-1,Math.floor(f*(ll.length-1))));"
   +"if(pts[0].length>=3){var start=pts[0][2],end=pts[pts.length-1][2],target=start+f*(end-start);n=0;while(n+1<pts.length&&pts[n+1][2]<=target)n++;}"
   +"done.setLatLngs(splitRoute(pts.slice(0,n+1)));dot.setLatLng(ll[n]);};window.replayAt(0);"
   +"</script></body></html>";
  replayMap.loadDataWithBaseURL("https://appassets.androidplatform.net/",html,"text/html","UTF-8",null);

  LinearLayout telemetryCards=new LinearLayout(this);
  String[] headings={"CLOCK","GPS SPEED","ELAPSED"};
  TextView[] values=new TextView[3];
  for(int i=0;i<3;i++){
   LinearLayout card=vertical();card.setPadding(px(8),px(11),px(8),px(10));
   card.setGravity(Gravity.CENTER);card.setBackground(round(surface,15));
   TextView caption=label(headings[i],10,muted);caption.setGravity(Gravity.CENTER);
   block(card,caption,-2,5);
   values[i]=label("—",i==1?17:18,0xfff3f8fb);values[i].setTypeface(null,1);values[i].setGravity(Gravity.CENTER);
   block(card,values[i],-2,0);
   LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(0,px(78),1);
   if(i<2)cp.rightMargin=px(7);telemetryCards.addView(card,cp);
  }
  block(body,telemetryCards,px(78),11);

  LinearLayout progressRow=new LinearLayout(this);progressRow.setGravity(Gravity.CENTER_VERTICAL);
  TextView progress=label("0% of route",13,accent);progressRow.addView(progress,new LinearLayout.LayoutParams(0,-2,1));
  TextView clockProgress=label("00:00 / "+replayClock(replayDuration),13,0xffd7e8ef);progressRow.addView(clockProgress);
  block(body,progressRow,-2,1);
  SeekBar seek=new SeekBar(this);seek.setMax(1000);block(body,seek,px(43),7);
  final boolean[] playing={false};final int[] speedFactor={1};
  LinearLayout buttons=new LinearLayout(this);
  Button play=button("▶ Play",0xff087f79),speedButton=button("1× speed",surface);
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,px(53),1);lp.rightMargin=px(8);
  buttons.addView(play,lp);buttons.addView(speedButton,new LinearLayout.LayoutParams(0,px(53),1));
  block(body,buttons,px(53),8);

  seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
   public void onStartTrackingTouch(SeekBar b){playing[0]=false;play.setText("▶ Play");}
   public void onStopTrackingTouch(SeekBar b){}
   public void onProgressChanged(SeekBar b,int value,boolean user){
    double fraction=value/1000d;
    long elapsed=Math.round(fraction*replayDuration);
    replayMap.evaluateJavascript("if(window.replayAt)window.replayAt("+fraction+");",null);
    progress.setText(Math.round(value/10f)+"% of route");
    clockProgress.setText(replayClock(elapsed)+" / "+replayClock(replayDuration));
    values[0].setText(hasTimestamps?new SimpleDateFormat("HH:mm:ss",Locale.getDefault()).format(new Date(initialTime+elapsed)):"—");
    values[2].setText(replayClock(elapsed));
    if(!hasTimestamps||gpsSamples.length()==0){values[1].setText("N/A");return;}
    long target=initialTime+elapsed;
    double closestDelta=Double.MAX_VALUE;double closestSpeed=Double.NaN;
    // Telemetry is a separately sampled GPS stream. Never invent a reading for missing coverage.
    for(int i=0;i<gpsSamples.length();i++){
     JSONArray sample=gpsSamples.optJSONArray(i);
     if(sample==null||sample.length()<3)continue;
     long timestamp=sample.optLong(0,0);double speed=sample.optDouble(2,Double.NaN);
     if(timestamp<=0||Double.isNaN(speed)||speed<0)continue;
     double delta=Math.abs((double)timestamp-target);
     if(delta<closestDelta){closestDelta=delta;closestSpeed=speed;}
    }
    values[1].setText(closestDelta<=3000&&!Double.isNaN(closestSpeed)?
      Math.round(closestSpeed*(miles?2.236936:3.6))+(miles?" mph":" km/h"):"N/A");
   }
  });
  seek.setProgress(0);
  play.setOnClickListener(v->{if(seek.getProgress()>=1000)seek.setProgress(0);
   playing[0]=!playing[0];play.setText(playing[0]?"Ⅱ Pause":"▶ Play");});
  speedButton.setOnClickListener(v->{speedFactor[0]=speedFactor[0]==1?2:speedFactor[0]==2?4:1;
   speedButton.setText(speedFactor[0]+"× speed");});
  handler.postDelayed(new Runnable(){public void run(){
   if(screen!=6)return;
   if(playing[0]){
    int next=seek.getProgress()+Math.max(1,(int)Math.ceil(1000d*65*speedFactor[0]/replayDuration));
    if(next>=1000){seek.setProgress(1000);playing[0]=false;play.setText("▶ Replay");}
    else seek.setProgress(next);
   }
   handler.postDelayed(this,65);
  }},65);
 }
 String replayClock(long ms){
  long seconds=Math.max(0,ms/1000);
  return seconds>=3600?String.format(Locale.getDefault(),"%d:%02d:%02d",seconds/3600,(seconds/60)%60,seconds%60)
   :String.format(Locale.getDefault(),"%02d:%02d",seconds/60,seconds%60);
 }
 class JourneySpeedTimeline extends View {
  final Paint pen=new Paint(3);final ArrayList<float[]> samples=new ArrayList<>();
  final ArrayList<long[]> pauses;final long start,end;float speedMax=30;
  JourneySpeedTimeline(Context c,JSONArray raw,long from,long to,long pauseMs){
   super(c);start=from;end=Math.max(from+1000,to);
   pauses=pauseIntervals(raw,pauseMs);
   for(int i=0;i<raw.length();i++){
    JSONArray item=raw.optJSONArray(i);if(item==null||item.length()<3||"pause".equals(item.optString(0,"")))continue;
    long t=item.optLong(0,0);double gps=item.optDouble(1,Double.NaN),shown=item.optDouble(2,Double.NaN);
    if(t<from||t>end||Double.isNaN(gps)||Double.isNaN(shown))continue;
    float g=(float)(gps*3.6),v=(float)(shown*3.6);
    samples.add(new float[]{t-start,g,v});speedMax=Math.max(speedMax,Math.max(g,v));
   }
   setBackground(round(0xff182c39,15));
  }
  @Override protected void onDraw(Canvas canvas){
   super.onDraw(canvas);
   float left=px(44),right=getWidth()-px(15),top=px(19),bottom=getHeight()-px(37);
   if(right<=left||bottom<=top)return;
   long span=end-start;
   for(long[] r:pauses){
    float x1=left+(right-left)*Math.max(0,r[0]-start)/(float)span;
    float x2=left+(right-left)*Math.min(span,r[1]-start)/(float)span;
    pen.setStyle(Paint.Style.FILL);pen.setColor(r[2]==1?0x55ffa852:0x339f947d);
    canvas.drawRect(x1,top,x2,bottom,pen);
   }
   for(int i=0;i<=3;i++){
    float y=bottom-(bottom-top)*i/3f;
    pen.setColor(0xff395262);pen.setStrokeWidth(px(1));pen.setStyle(Paint.Style.STROKE);
    canvas.drawLine(left,y,right,y,pen);pen.setStyle(Paint.Style.FILL);
    pen.setColor(0xffb1c5d1);pen.setTextSize(px(11));pen.setTextAlign(Paint.Align.RIGHT);
    canvas.drawText(""+Math.round(speedMax*i/3),left-px(6),y+px(4),pen);
   }
   for(int series=1;series<=2;series++){
    Path path=new Path();float previous=-1;boolean drawing=false;
    for(float[] sample:samples){
     float t=sample[0],x=left+(right-left)*t/span,y=bottom-(bottom-top)*sample[series]/speedMax;
     boolean gap=previous>=0&&t-previous>3500;
     if(!gap&&previous>=0)for(long[] pause:pauses)if(start+previous<pause[1]&&start+t>pause[0]){gap=true;break;}
     if(gap&&drawing){pen.setColor(series==1?0xff09ded0:0xff66a9ef);pen.setStrokeWidth(px(2));pen.setStyle(Paint.Style.STROKE);canvas.drawPath(path,pen);pen.setStyle(Paint.Style.FILL);drawing=false;}
     if(!drawing){path=new Path();path.moveTo(x,y);drawing=true;}else path.lineTo(x,y);
     previous=t;
    }
    if(drawing){pen.setColor(series==1?0xff09ded0:0xff66a9ef);pen.setStrokeWidth(px(2));pen.setStyle(Paint.Style.STROKE);canvas.drawPath(path,pen);pen.setStyle(Paint.Style.FILL);}
   }
   for(int i=0;i<=4;i++){
    long seconds=Math.round((span/1000d)*i/4d);
    String tick=seconds>=3600?seconds/3600+"h"+String.format(Locale.ROOT,"%02d",(seconds/60)%60):seconds/60+"m";
    pen.setColor(0xffb1c5d1);pen.setTextSize(px(10));pen.setTextAlign(i==0?Paint.Align.LEFT:i==4?Paint.Align.RIGHT:Paint.Align.CENTER);
    canvas.drawText(tick,left+(right-left)*i/4f,bottom+px(18),pen);
   }
   pen.setTextAlign(Paint.Align.LEFT);pen.setTextSize(px(10));pen.setColor(0xff9bb3c4);
   canvas.drawText("km/h",px(5),px(12),pen);
  }
 }
 class SpeedChart extends View{
  final float[] values;final Paint p=new Paint(3);final boolean distribution;
  final int[] colors={0xff27c6b6,0xff48a4e0,0xffb48af4,0xffffbb6b,0xfff78e89,0xffdb699e};
  SpeedChart(Context ctx,float[] data,boolean histogram){super(ctx);values=data;distribution=histogram;setBackground(round(0xff182c39,15));}
  @Override protected void onDraw(Canvas c){
   super.onDraw(c);if(values.length==0)return;
   float w=getWidth(),h=getHeight(),left=px(distribution?14:49),right=w-px(16),top=px(distribution?17:29),bottom=h-px(distribution?44:36);
   float max=1,total=0;for(float v:values){max=Math.max(max,v);total+=v;}
   p.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL));p.setTextSize(px(12));p.setTextAlign(Paint.Align.RIGHT);
   for(int i=0;i<=3;i++){
    float y=bottom-(bottom-top)*i/3f;
    p.setColor(0xff344b5b);p.setStrokeWidth(px(1));p.setStyle(Paint.Style.STROKE);c.drawLine(left,y,right,y,p);
    if(!distribution){
     p.setStyle(Paint.Style.FILL);p.setColor(0xffaec6d4);p.setTextSize(px(12));
     c.drawText(Math.round(max*i/3f)+"",left-px(11),y+px(4),p);
    }
   }
   if(distribution){
    String[] bins={"0–20","20–40","40–60","60–80","80–100","100+"};
    float bw=(right-left)/values.length;
    for(int i=0;i<values.length;i++){
     float x1=left+bw*i+px(2),x2=left+bw*(i+1)-px(2);
     float bh=(bottom-top)*values[i]/max;
     p.setStyle(Paint.Style.FILL);p.setColor(colors[i]);
     c.drawRoundRect(x1,bottom-bh,x2,bottom,px(4),px(4),p);
     p.setTextAlign(Paint.Align.CENTER);p.setTextSize(px(9));p.setColor(0xffe1f0f5);
     c.drawText(total>0?Math.round(values[i]*100/total)+"%":"0%",(x1+x2)/2,bottom-bh-px(5),p);
     p.setTextSize(px(9));p.setColor(0xffb7c8d2);
     c.drawText(bins[i],(x1+x2)/2,bottom+px(16),p);
    }
    p.setTextSize(px(10));p.setColor(0xff9db9ca);p.setTextAlign(Paint.Align.CENTER);
    c.drawText("Speed range (km/h)",w/2,h-px(9),p);
   }else{
    Path path=new Path();
    for(int i=0;i<values.length;i++){
     float x=left+(right-left)*i/Math.max(1,values.length-1);
     float y=bottom-(bottom-top)*values[i]/max;
     if(i==0)path.moveTo(x,y);else path.lineTo(x,y);
    }
    p.setColor(0xff25dfd1);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(px(3));p.setStrokeJoin(Paint.Join.ROUND);
    c.drawPath(path,p);
    p.setStyle(Paint.Style.FILL);p.setTextSize(px(12));p.setColor(0xffb4cad8);
    p.setTextAlign(Paint.Align.LEFT);c.drawText("Oldest",left,bottom+px(23),p);
    p.setTextAlign(Paint.Align.CENTER);c.drawText("Middle",(left+right)/2,bottom+px(23),p);
    p.setTextAlign(Paint.Align.RIGHT);c.drawText("Newest",right,bottom+px(23),p);
    p.setTextAlign(Paint.Align.LEFT);p.setTextSize(px(12));c.drawText("km/h",left,px(18),p);
   }
  }
 }
 class RouteThumbnail extends View {
  final Paint pen=new Paint(3);final JSONArray coords;
  RouteThumbnail(Context ctx,String serialized){super(ctx);JSONArray parsed;try{parsed=new JSONArray(serialized==null?"[]":serialized);}catch(Exception ex){parsed=new JSONArray();}coords=parsed;setBackground(round(0xff0b1b2b,13));setClipToOutline(true);}
  protected void onDraw(Canvas canvas){super.onDraw(canvas);float w=getWidth(),h=getHeight();
   pen.setColor(0xff1e3b4e);pen.setStrokeWidth(px(1));pen.setStyle(Paint.Style.STROKE);
   for(int i=1;i<4;i++){canvas.drawLine(w*i/4f,0,w*i/4f,h,pen);canvas.drawLine(0,h*i/4f,w,h*i/4f,pen);}
   if(coords.length()<2)return;
   try{double minLat=90,maxLat=-90,minLon=180,maxLon=-180;
    for(int i=0;i<coords.length();i++){JSONArray p=coords.getJSONArray(i);double lat=p.getDouble(0),lon=p.getDouble(1);minLat=Math.min(minLat,lat);maxLat=Math.max(maxLat,lat);minLon=Math.min(minLon,lon);maxLon=Math.max(maxLon,lon);}
    double lonStretch=Math.max(.00001,(maxLon-minLon)*Math.cos(Math.toRadians((maxLat+minLat)/2)));
    double latSpan=Math.max(.00001,maxLat-minLat);
    Path path=new Path();float firstX=0,firstY=0,lastX=0,lastY=0;
    for(int i=0;i<coords.length();i++){JSONArray p=coords.getJSONArray(i);
     float x=(float)(px(10)+(w-px(20))*((p.getDouble(1)-minLon)*Math.cos(Math.toRadians((maxLat+minLat)/2))/lonStretch));
     float y=(float)(px(10)+(h-px(20))*(1-(p.getDouble(0)-minLat)/latSpan));
     if(i==0){path.moveTo(x,y);firstX=x;firstY=y;}else if(RouteGaps.gap(coords.optJSONArray(i-1),p))path.moveTo(x,y);else path.lineTo(x,y);lastX=x;lastY=y;}
    pen.setStrokeWidth(px(3));pen.setStrokeCap(Paint.Cap.ROUND);pen.setStrokeJoin(Paint.Join.ROUND);pen.setColor(accent);canvas.drawPath(path,pen);
    pen.setStyle(Paint.Style.FILL);pen.setColor(0xff61e8cc);canvas.drawCircle(firstX,firstY,px(4),pen);
    pen.setColor(0xfff9a1a9);canvas.drawCircle(lastX,lastY,px(4),pen);pen.setStyle(Paint.Style.STROKE);
   }catch(Exception ignored){}
  }
 }
 void switchRow(LinearLayout parent,String title,String subtitle,String key,boolean initial,Runnable changed){
  LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(px(15),px(10),px(12),px(10));row.setBackground(round(surface,18));
  LinearLayout details=vertical();TextView headline=label(title,15,0xfff4f8fb);headline.setTypeface(null,1);
  block(details,headline,-2,3);block(details,label(subtitle,12,muted),-2,0);
  row.addView(details,new LinearLayout.LayoutParams(0,-2,1));
  Switch toggle=new Switch(this);toggle.setChecked(getPreferences(0).getBoolean(key,initial));
  toggle.setThumbTintList(new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{accent,0xff9cabb4}));
  row.addView(toggle);
  toggle.setOnCheckedChangeListener((v,checked)->{getPreferences(0).edit().putBoolean(key,checked).apply();changed.run();});
  row.setOnClickListener(v->toggle.setChecked(!toggle.isChecked()));
  block(parent,row,px(69),9);
 }
 void sectionLabel(LinearLayout parent,String text){
  TextView label=label(text,11,accent);label.setTypeface(null,1);
  label.setLetterSpacing(.1f);block(parent,label,-2,9);
 }

 // Full-to-full efficiency: include all partial refills between complete odometer readings.
 double[] latestFuelEconomy(){
  double firstOdo=Double.NaN,litres=0,cost=0;double[] result=null;
  try(TripStore db=new TripStore(this);Cursor c=db.getReadableDatabase().rawQuery("SELECT odometer_km,full_tank,litres_milli,amount_cents FROM fuel ORDER BY filled_at ASC,id ASC",null)){
   while(c.moveToNext()){
    boolean full=c.getInt(1)==1;double odometer=c.isNull(0)?Double.NaN:c.getDouble(0);
    if(Double.isNaN(firstOdo)){
     if(full&&!Double.isNaN(odometer)){firstOdo=odometer;litres=0;cost=0;}
     continue;
    }
    litres+=c.getLong(2)/1000d;cost+=c.getLong(3)/100d;
    if(full&&!Double.isNaN(odometer)){
     double distance=odometer-firstOdo;
     if(distance>=20&&distance<=3000&&litres>0&&litres<=300)
      result=new double[]{100*litres/distance,cost/distance,distance};
     firstOdo=odometer;litres=0;cost=0;
    }
   }
  }catch(Exception ignored){}
  return result;
 }
 String euro(long cents){return String.format(Locale.getDefault(),"€%,.2f",cents/100d);}
 String litreAmount(long milli){return String.format(Locale.getDefault(),"%.2f L",milli/1000d);}
 EditText fuelInput(String hint,String existing,boolean number){
  EditText v=new EditText(this);v.setSingleLine(true);v.setText(existing);v.setHint(hint);
  v.setTextSize(17);v.setTextColor(-1);v.setHintTextColor(muted);
  if(number)v.setInputType(android.text.InputType.TYPE_CLASS_NUMBER|android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
  v.setBackground(round(surface,12));v.setPadding(px(14),px(11),px(14),px(11));return v;
 }
 void fuelField(LinearLayout parent,String labelText,View input){
  block(parent,label(labelText,12,muted),-2,5);block(parent,input,px(54),12);
 }
 // Fuel gauge artwork stays sharp on all screen densities.
 static class FuelTankIcon extends View {
  final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
  final float level;final boolean selected;
  FuelTankIcon(Context c,float fill,boolean active){super(c);level=fill;selected=active;}
  @Override protected void onDraw(Canvas canvas){
   super.onDraw(canvas);
   float scale=Math.min(getWidth()/48f,getHeight()/54f);
   canvas.save();canvas.translate((getWidth()-48*scale)/2f,(getHeight()-54*scale)/2f);canvas.scale(scale,scale);
   p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2.7f);p.setStrokeCap(Paint.Cap.ROUND);
   p.setColor(selected?0xff18d1c5:0xffaec5d2);
   canvas.drawRoundRect(new RectF(8,3,40,47),7,7,p);canvas.drawLine(18,51,30,51,p);
   if(level>0){p.setStyle(Paint.Style.FILL);p.setColor(selected?0xff13c6b9:0xff779ca9);
    float h=36*level;canvas.drawRoundRect(new RectF(12,43-h,36,43),3,3,p);}
   canvas.restore();
  }
 }
 LinearLayout preFillChoice(String level,float amount,boolean selected){
  LinearLayout tile=vertical();tile.setGravity(Gravity.CENTER);tile.setPadding(px(2),px(9),px(2),px(8));
  GradientDrawable bg=round(selected?0xff19414a:surface,13);
  bg.setStroke(px(selected?2:1),selected?accent:0xff315061);tile.setBackground(bg);
  LinearLayout.LayoutParams drawing=new LinearLayout.LayoutParams(px(39),px(47));drawing.gravity=Gravity.CENTER;
  tile.addView(new FuelTankIcon(this,amount,selected),drawing);
  TextView name=label(level,12,selected?0xffc7fff5:0xffcbdce5);
  name.setGravity(Gravity.CENTER);name.setTypeface(null,selected?1:0);
  LinearLayout.LayoutParams nameParams=new LinearLayout.LayoutParams(-1,px(23));nameParams.topMargin=px(5);
  tile.addView(name,nameParams);return tile;
 }
 // Purchase totals and GPS-recorded kilometres are intentionally separate:
 // the app may not record every drive, and a purchase doesn't equal fuel consumed that month.
 void showFuelDistanceComparison(LinearLayout parent){
  final int months=6;
  Calendar today=Calendar.getInstance();
  today.set(Calendar.DAY_OF_MONTH,1);today.set(Calendar.HOUR_OF_DAY,0);
  today.set(Calendar.MINUTE,0);today.set(Calendar.SECOND,0);today.set(Calendar.MILLISECOND,0);
  Calendar first=(Calendar)today.clone();first.add(Calendar.MONTH,-(months-1));
  long since=first.getTimeInMillis(),until=System.currentTimeMillis();
  long[] costs=new long[months];double[] kms=new double[months];int[] fillCount=new int[months],tripCount=new int[months];
  long totalFuel=0;double totalDistance=0;int recordedFills=0,recordedTrips=0;
  try(TripStore db=new TripStore(this)){
   try(Cursor fuel=db.fuelAll()){
    while(fuel.moveToNext()){
     long at=fuel.getLong(fuel.getColumnIndexOrThrow("filled_at"));
     int index=monthIndex(at,first);
     if(index<0||index>=months||at>until)continue;
     long cents=fuel.getLong(fuel.getColumnIndexOrThrow("amount_cents"));
     costs[index]+=cents;fillCount[index]++;totalFuel+=cents;recordedFills++;
    }
   }
   try(Cursor trips=db.all()){
    while(trips.moveToNext()){
     long at=trips.getLong(trips.getColumnIndexOrThrow("started"));
     int index=monthIndex(at,first);
     if(index<0||index>=months||at>until)continue;
     double distance=Math.max(0,trips.getDouble(trips.getColumnIndexOrThrow("distance"))/1000d);
     kms[index]+=distance;tripCount[index]++;totalDistance+=distance;recordedTrips++;
    }
   }
  }catch(Exception e){
   block(parent,label("Monthly comparison unavailable: "+e.getMessage(),12,muted),-2,10);return;
  }
  sectionLabel(parent,"PETROL SPENDING VS RECORDED DRIVING");
  block(parent,label("Last 6 calendar months · purchases and GPS journeys",12,muted),-2,13);
  twoStats(parent,"PETROL PURCHASED",euro(totalFuel),"GPS-TRACKED",String.format(Locale.getDefault(),"%.1f km",totalDistance));
  if(recordedFills==0&&recordedTrips==0){
   block(parent,label("Monthly comparisons appear after you save fill-ups or record journeys.",12,muted),-2,12);return;
  }
  double maxKm=1;long maxCost=1;
  for(int i=0;i<months;i++){maxCost=Math.max(maxCost,costs[i]);maxKm=Math.max(maxKm,kms[i]);}
  SimpleDateFormat monthLabel=new SimpleDateFormat("MMM yyyy",Locale.getDefault());
  for(int i=months-1;i>=0;i--){
   Calendar date=(Calendar)first.clone();date.add(Calendar.MONTH,i);
   LinearLayout card=vertical();card.setPadding(px(13),px(11),px(13),px(12));card.setBackground(round(surface,13));
   TextView heading=label(monthLabel.format(date.getTime()),14,0xfff0f7fa);heading.setTypeface(null,1);block(card,heading,-2,9);
   fuelComparisonBar(card,"Petrol paid",fillCount[i]>0?euro(costs[i]):"No fill-ups",maxCost==0?0:costs[i]/(double)maxCost,0xff20bdad);
   fuelComparisonBar(card,"GPS journeys",tripCount[i]>0?String.format(Locale.getDefault(),"%.1f km",kms[i]):"No recorded trips",kms[i]/maxKm,0xff75a9e3);
   block(parent,card,-2,8);
  }
  block(parent,label("Bars use separate scales. Spending is recorded on purchase dates; kilometres include only drives tracked in DriveTrack. These figures do not represent actual monthly fuel consumption or an accurate cost per kilometre.",12,muted),-2,15);
 }
 int monthIndex(long epoch,Calendar start){
  Calendar when=Calendar.getInstance();when.setTimeInMillis(epoch);
  return (when.get(Calendar.YEAR)-start.get(Calendar.YEAR))*12+
    when.get(Calendar.MONTH)-start.get(Calendar.MONTH);
 }
 void fuelComparisonBar(LinearLayout holder,String metric,String value,double fraction,int tint){
  LinearLayout line=new LinearLayout(this);line.setGravity(Gravity.CENTER_VERTICAL);
  TextView metricLabel=label(metric,12,muted);line.addView(metricLabel,new LinearLayout.LayoutParams(0,-2,1));
  TextView amount=label(value,13,0xfff3f8fa);amount.setTypeface(null,1);line.addView(amount,new LinearLayout.LayoutParams(-2,-2));
  block(holder,line,-2,7);
  android.widget.FrameLayout bar=new android.widget.FrameLayout(this);bar.setBackground(round(0xff263c4b,5));
  View fill=new View(this);fill.setBackground(round(tint,5));
  android.widget.FrameLayout.LayoutParams params=new android.widget.FrameLayout.LayoutParams(-1,-1);
  bar.addView(fill,params);
  final double fillFraction=Math.max(0,Math.min(1,fraction));
  bar.post(()->{android.widget.FrameLayout.LayoutParams lp=(android.widget.FrameLayout.LayoutParams)fill.getLayoutParams();
   lp.width=(int)Math.round(bar.getWidth()*fillFraction);fill.setLayoutParams(lp);});
  block(holder,bar,px(7),10);
 }
 void showFuel(){
  screen=7;init("Fuel");headerSmall(body,"Fuel Tracker","Petrol purchases and running costs");
  long allCents=0,allMilli=0,monthCents=0;int entries=0;
  Calendar now=Calendar.getInstance();int year=now.get(Calendar.YEAR),month=now.get(Calendar.MONTH);
  try(TripStore db=new TripStore(this);Cursor c=db.fuelAll()){
   while(c.moveToNext()){
    entries++;long cents=c.getLong(c.getColumnIndexOrThrow("amount_cents"));
    allCents+=cents;allMilli+=c.getLong(c.getColumnIndexOrThrow("litres_milli"));
    now.setTimeInMillis(c.getLong(c.getColumnIndexOrThrow("filled_at")));
    if(year==now.get(Calendar.YEAR)&&month==now.get(Calendar.MONTH))monthCents+=cents;
   }
  }catch(Exception e){block(body,label("Fuel records unavailable: "+e.getMessage(),13,0xffffbb79),-2,8);}
  twoStats(body,"TOTAL FUEL SPEND",euro(allCents),"THIS MONTH",euro(monthCents));
  twoStats(body,"FUEL PURCHASED",litreAmount(allMilli),"FILL-UPS",""+entries);
  double[] economy=latestFuelEconomy();
  if(economy!=null){
   twoStats(body,"FULL-TO-FULL",String.format(Locale.getDefault(),"%.1f L/100km",economy[0]),
    "FUEL COST / KM",String.format(Locale.getDefault(),"€%.3f",economy[1]));
   block(body,label("Latest complete odometer fill-up interval: "+String.format(Locale.getDefault(),"%.0f km",economy[2])+". Not a measured cost for individual GPS journeys.",12,muted),-2,12);
  }
  Button add=button("＋  Add petrol fill-up",0xff087f79);block(body,add,px(58),14);
  add.setOnClickListener(v->showFuelEntry());
  block(body,label("Enter cost and litres to start. Odometer is optional; fuel efficiency becomes available with full-to-full readings.",12,muted),-2,17);
  showFuelDistanceComparison(body);
  sectionLabel(body,"FILL-UP HISTORY");
  if(entries==0)block(body,label("No petrol fill-ups recorded yet. Add your first one above.",14,muted),-2,12);
  try(TripStore db=new TripStore(this);Cursor c=db.fuelAll()){
   SimpleDateFormat df=new SimpleDateFormat("d MMM yyyy",Locale.getDefault());
   while(c.moveToNext()){
    long id=c.getLong(c.getColumnIndexOrThrow("id")),cost=c.getLong(c.getColumnIndexOrThrow("amount_cents"));
    long litres=c.getLong(c.getColumnIndexOrThrow("litres_milli"));
    long time=c.getLong(c.getColumnIndexOrThrow("filled_at"));
    String station=c.getString(c.getColumnIndexOrThrow("station"));
    boolean full=c.getInt(c.getColumnIndexOrThrow("full_tank"))==1;
    String level=TripStore.validPreFillLevel(c.getString(c.getColumnIndexOrThrow("pre_fill_level")));
    String ode=c.isNull(c.getColumnIndexOrThrow("odometer_km"))?"":String.format(Locale.getDefault()," · %.0f km",c.getDouble(c.getColumnIndexOrThrow("odometer_km")));
    LinearLayout card=vertical();card.setPadding(px(15),px(14),px(15),px(13));
    GradientDrawable bg=round(surface,17);bg.setStroke(px(1),0xff284758);card.setBackground(bg);
    String title=(station==null||station.trim().isEmpty()?"Petrol fill-up":station);
    LinearLayout head=new LinearLayout(this);head.setGravity(Gravity.CENTER_VERTICAL);
    LinearLayout left=vertical();TextView heading=label(title,17,0xfff4faff);
    heading.setTypeface(null,1);block(left,heading,-2,3);
    block(left,label(df.format(new Date(time)),12,muted),-2,0);
    head.addView(left,new LinearLayout.LayoutParams(0,-2,1));
    TextView amount=label(euro(cost),21,0xfff4faff);amount.setTypeface(null,1);head.addView(amount,new LinearLayout.LayoutParams(-2,-2));
    block(card,head,-2,12);
    View separator=new View(this);separator.setBackgroundColor(0xff294455);block(card,separator,px(1),12);
    LinearLayout metrics=new LinearLayout(this);metrics.setGravity(Gravity.CENTER_VERTICAL);
    LinearLayout quantity=vertical();block(quantity,label("VOLUME",10,muted),-2,5);
    TextView litreValue=label(litreAmount(litres),16,0xffe6f4f7);litreValue.setTypeface(null,1);block(quantity,litreValue,-2,0);
    metrics.addView(quantity,new LinearLayout.LayoutParams(0,-2,1));
    LinearLayout rate=vertical();block(rate,label("PRICE / LITRE",10,muted),-2,5);
    TextView rateValue=label(String.format(Locale.getDefault(),"€%.3f",cost*10d/litres),16,0xffe6f4f7);rateValue.setTypeface(null,1);block(rate,rateValue,-2,0);
    metrics.addView(rate,new LinearLayout.LayoutParams(0,-2,1));block(card,metrics,-2,12);
    LinearLayout foot=new LinearLayout(this);foot.setGravity(Gravity.CENTER_VERTICAL);
    TextView levelTag=label("Before: "+level+" · "+(full?"Filled full":"Partial fill"),12,0xff89e4da);
    foot.addView(levelTag,new LinearLayout.LayoutParams(0,-2,1));
    Button more=button("⋯",surface);more.setTextSize(21);
    more.setContentDescription("Edit or delete "+title+" fill-up");
    foot.addView(more,new LinearLayout.LayoutParams(px(47),px(40)));
    block(card,foot,-2,0);
    if(!ode.isEmpty())block(card,label("Odometer"+ode,11,muted),-2,0);
    block(body,card,-2,11);
    card.setContentDescription("Edit "+title+" fuel fill-up");card.setOnClickListener(v->showFuelEntry(id));
    more.setOnClickListener(v->new AlertDialog.Builder(this).setTitle(title+" · "+df.format(new Date(time)))
     .setItems(new String[]{"Edit fill-up","Delete fill-up"},(dialog,choice)->{
      if(choice==0)showFuelEntry(id);
      else new AlertDialog.Builder(this).setTitle("Delete fuel entry?")
       .setMessage(title+" · "+df.format(new Date(time))+" · "+euro(cost)+"\\n\\nThis cannot be undone.")
       .setNegativeButton("Cancel",null).setPositiveButton("Delete",(confirm,which)->{
        try(TripStore store=new TripStore(this)){store.deleteFuel(id);}showFuel();
       }).show();
     }).show());
   }
  }catch(Exception ignored){}
 }
 void showFuelEntry(){showFuelEntry(-1);}
 void showFuelEntry(long editId){
  screen=8;init("Fuel entry");headerSmall(body,editId>0?"Edit fill-up":"New fill-up",editId>0?"Update your petrol purchase":"Just a few details — you can finish in seconds");
  final Calendar chosen=Calendar.getInstance();
  long previousCost=0,previousLitres=0;
  Double previousOdometer=null;String previousStation="",previousLevel="Unknown";boolean previousFull=true;
  if(editId>0){
   try(TripStore db=new TripStore(this);Cursor c=db.fuelOne(editId)){
    if(!c.moveToFirst()){showFuel();return;}
    chosen.setTimeInMillis(c.getLong(c.getColumnIndexOrThrow("filled_at")));
    previousCost=c.getLong(c.getColumnIndexOrThrow("amount_cents"));
    previousLitres=c.getLong(c.getColumnIndexOrThrow("litres_milli"));
    if(!c.isNull(c.getColumnIndexOrThrow("odometer_km")))previousOdometer=c.getDouble(c.getColumnIndexOrThrow("odometer_km"));
    previousStation=c.getString(c.getColumnIndexOrThrow("station"));
    previousLevel=c.getString(c.getColumnIndexOrThrow("pre_fill_level"));
    previousFull=c.getInt(c.getColumnIndexOrThrow("full_tank"))==1;
   }
  }
  SimpleDateFormat df=new SimpleDateFormat("EEE, d MMM yyyy",Locale.getDefault());
  Button date=button(df.format(chosen.getTime()),surface);
  block(body,label("DATE",12,muted),-2,5);block(body,date,px(50),12);
  date.setOnClickListener(v->new DatePickerDialog(this,(picker,y,m,d)->{
   chosen.set(Calendar.YEAR,y);chosen.set(Calendar.MONTH,m);chosen.set(Calendar.DAY_OF_MONTH,d);
   date.setText(df.format(chosen.getTime()));
  },chosen.get(Calendar.YEAR),chosen.get(Calendar.MONTH),chosen.get(Calendar.DAY_OF_MONTH)).show());
  EditText total=fuelInput("e.g. 50.00",editId>0?String.format(Locale.ROOT,"%.2f",previousCost/100d):"",true),
   volume=fuelInput("e.g. 30.00",editId>0?String.format(Locale.ROOT,"%.3f",previousLitres/1000d):"",true);
  fuelField(body,"TOTAL PAID (€)",total);fuelField(body,"LITRES PURCHASED",volume);
  TextView price=label("Price per litre will calculate automatically",13,0xff7fe7d6);block(body,price,-2,15);
  android.text.TextWatcher watcher=new android.text.TextWatcher(){
   public void beforeTextChanged(CharSequence s,int st,int count,int after){}
   public void onTextChanged(CharSequence s,int st,int before,int count){
    try{double a=Double.parseDouble(total.getText().toString()),l=Double.parseDouble(volume.getText().toString());
     price.setText(a>0&&l>0?String.format(Locale.getDefault(),"Price per litre: €%.3f",a/l):"Enter cost and litres");}
    catch(Exception e){price.setText("Enter cost and litres");}
   }
   public void afterTextChanged(android.text.Editable s){}
  };
  total.addTextChangedListener(watcher);volume.addTextChangedListener(watcher);
  EditText odo=fuelInput("Optional, e.g. 125000",previousOdometer==null?"":String.format(Locale.ROOT,"%.1f",previousOdometer),true);fuelField(body,"ODOMETER (KM) · OPTIONAL",odo);
  AutoCompleteTextView station=new AutoCompleteTextView(this);
  station.setSingleLine(true);station.setTextSize(16);station.setTextColor(-1);station.setHintTextColor(muted);
  station.setHint("Tesco, Circle K, Applegreen...");
  if(previousStation!=null)station.setText(previousStation);
  station.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_dropdown_item_1line,new String[]{"Tesco","Circle K","Applegreen","Maxol","Inver","Emo","Texaco","Other"}));
  station.setThreshold(1);station.setBackground(round(surface,12));station.setPadding(px(14),px(11),px(14),px(11));
  fuelField(body,"PETROL STATION · OPTIONAL",station);
  final String[] fuelLevels={"Empty","1/4","1/2","3/4","Full"};
  final float[] fractions={0f,.25f,.5f,.75f,1f};
  final String[] selectedLevel={TripStore.validPreFillLevel(previousLevel)};
  block(body,label("FUEL LEVEL BEFORE FILLING · OPTIONAL",12,muted),-2,7);
  LinearLayout choices=new LinearLayout(this);choices.setGravity(Gravity.CENTER_VERTICAL);
  LinearLayout[] holders=new LinearLayout[fuelLevels.length];
  Button unknown=button("Unknown",surface);unknown.setTextSize(13);
  Runnable redraw=()->{
   for(int i=0;i<fuelLevels.length;i++){
    LinearLayout tile=preFillChoice(fuelLevels[i],fractions[i],fuelLevels[i].equals(selectedLevel[0]));
    holders[i].removeAllViews();holders[i].addView(tile,new LinearLayout.LayoutParams(-1,-1));
   }
   unknown.setText("Unknown".equals(selectedLevel[0])?"✓ Unknown":"Unknown");
  };
  for(int i=0;i<fuelLevels.length;i++){
   final int index=i;
   LinearLayout holder=vertical();holders[i]=holder;
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,px(112),1);
   lp.setMargins(i==0?0:px(2),0,i==fuelLevels.length-1?0:px(2),0);
   choices.addView(holder,lp);
   holder.setClickable(true);holder.setFocusable(true);
   holder.setContentDescription(fuelLevels[i]+" tank before filling");
   holder.setOnClickListener(v->{selectedLevel[0]=fuelLevels[index];redraw.run();});
  }
  block(body,choices,px(112),8);
  block(body,unknown,px(43),7);
  unknown.setOnClickListener(v->{selectedLevel[0]="Unknown";redraw.run();});
  redraw.run();
  block(body,label("Select the dashboard gauge reading when you arrived. Unknown is fine.",12,muted),-2,11);
  CheckBox full=new CheckBox(this);full.setText("Filled tank completely AFTER filling");full.setChecked(previousFull);full.setTextColor(-1);
  block(body,full,px(56),11);
  Button save=button(editId>0?"Save changes":"Save fill-up",0xff087f79);block(body,save,px(56),10);
  block(body,label("Entries stay on your device. Recorded fuel totals are actual purchases; driving-cost estimates require more data.",12,muted),-2,16);
  save.setOnClickListener(v->{
   try{
    java.math.BigDecimal paid=new java.math.BigDecimal(total.getText().toString().trim());
    java.math.BigDecimal purchased=new java.math.BigDecimal(volume.getText().toString().trim());
    if(paid.signum()<=0||purchased.signum()<=0)throw new IllegalArgumentException("Enter a cost and litres greater than zero");
    if(paid.compareTo(new java.math.BigDecimal("10000"))>0||purchased.compareTo(new java.math.BigDecimal("1000"))>0)
     throw new IllegalArgumentException("Please check the amount entered");
    long cents=paid.movePointRight(2).setScale(0,java.math.RoundingMode.HALF_UP).longValueExact();
    long milli=purchased.movePointRight(3).setScale(0,java.math.RoundingMode.HALF_UP).longValueExact();
    if(cents<1||milli<1)throw new IllegalArgumentException("Cost and litres must be greater than zero");
    String odometerText=odo.getText().toString().trim();
    Double distance=odometerText.isEmpty()?null:Double.parseDouble(odometerText);
    if(distance!=null&&(!Double.isFinite(distance)||distance<0||distance>10000000))
     throw new IllegalArgumentException("Please check the odometer reading");
    if(chosen.getTimeInMillis()>System.currentTimeMillis()+86400000L)
     throw new IllegalArgumentException("Fill-up date cannot be in the future");
    try(TripStore db=new TripStore(this)){
     String level=selectedLevel[0];
     if(editId>0){
      if(!db.updateFuel(editId,chosen.getTimeInMillis(),cents,milli,distance,station.getText().toString(),full.isChecked(),level))
       throw new IllegalStateException("Could not find fill-up to update");
     }else db.addFuel(chosen.getTimeInMillis(),cents,milli,distance,station.getText().toString(),full.isChecked(),level);
    }
    Toast.makeText(this,editId>0?"Fuel entry updated":"Fuel fill-up saved",Toast.LENGTH_SHORT).show();showFuel();
   }catch(Exception e){new AlertDialog.Builder(this).setTitle("Check the fill-up").setMessage(e.getMessage()).setPositiveButton("OK",null).show();}
  });
 }
 @Override void showSettings(){
  screen=3;init("Settings");headerSmall(body,"Preferences","Keep DriveTrack simple and personal");
  sectionLabel(body,"DRIVING");
  Button units=button("Distance units     ·     "+(miles?"Miles / mph":"Kilometres / km/h"),surface);block(body,units,px(52),10);
  units.setOnClickListener(v->{miles=!miles;getPreferences(0).edit().putBoolean("miles",miles).apply();showSettings();});
  switchRow(body,"Keep screen awake","Keep display visible during active recording","keepAwake",true,()->{keepAwake=getPreferences(0).getBoolean("keepAwake",true);updateScreenAwake();});
  switchRow(body,"Live mini map","Show your location beneath the speedometer","showLiveMap",true,()->{});
  sectionLabel(body,"DISPLAY");
  switchRow(body,"Show nearby place name","Display a street or town when available; GPS coordinates otherwise","showPlaceNames",true,()->{
   if(!getPreferences(0).getBoolean("showPlaceNames",true)){nearbyPlace="";lastPlaceLookupAt=0;}
  });
  Button display=button("Minimal speedometer / HUD   ›",surface);block(body,display,px(52),10);
  display.setOnClickListener(v->{getPreferences(0).edit().putBoolean("hud",true).apply();showDashboard();});
  sectionLabel(body,"DATA & BACKUP");
  Button export=button("Export journeys + fuel to JSON",surface);block(body,export,px(52),10);export.setOnClickListener(v->exportJourneys());
  Button restore=button("Restore journeys + fuel from .db backup",surface);block(body,restore,px(52),12);restore.setOnClickListener(v->importJourneys());
  block(body,label("Build "+BuildConfig.VERSION_NAME+" · Fuel and journeys are stored together. Export your data before changing phones. Backups may contain precise locations and fuel spending.",13,muted),-2,18);
  sectionLabel(body,"DATA MANAGEMENT");
  Button cleanup=button("Remove accidental zero-distance entries",surface);block(body,cleanup,px(50),10);
  cleanup.setOnClickListener(v->{
   try(TripStore db=new TripStore(this)){
    int n=db.countEmpty();
    if(n==0){Toast.makeText(this,"No empty journeys found",Toast.LENGTH_SHORT).show();return;}
    new AlertDialog.Builder(this).setTitle("Remove "+n+" empty journeys?")
     .setMessage("Only journeys under 20 metres will be removed. Export a backup first if needed.")
     .setNegativeButton("Cancel",null).setPositiveButton("Remove",(d,w)->{
      try(TripStore store=new TripStore(this)){store.deleteEmpty();}
      showSettings();
     }).show();
   }
  });
  sectionLabel(body,"DANGER ZONE");
  Button delete=button("Delete all journeys",0xff713139);block(body,delete,px(48),12);
  delete.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("Delete all journeys?")
   .setMessage("This permanently deletes stored journeys. Export a backup first.")
   .setNegativeButton("Cancel",null).setPositiveButton("Delete",(d,w)->{try(TripStore db=new TripStore(this)){db.deleteAll();}showHistory();}).show());
 }
 void exportTrip(long id,String kind){
  selectedId=id;exportType=kind.equals("GPX")?1:kind.equals("CSV")?2:3;
  Intent save=new Intent(Intent.ACTION_CREATE_DOCUMENT);save.addCategory(Intent.CATEGORY_OPENABLE);
  save.setType(kind.equals("GPX")?"application/gpx+xml":kind.equals("CSV")?"text/csv":"application/json");
  save.putExtra(Intent.EXTRA_TITLE,"DriveTrack-journey-"+id+"."+kind.toLowerCase(Locale.ROOT));
  startActivityForResult(save,DETAIL_EXPORT);
 }
 String xml(String s){return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;");}
 @Override protected void onActivityResult(int req,int result,Intent data){
  if(req!=DETAIL_EXPORT){super.onActivityResult(req,result,data);return;}
  if(result!=RESULT_OK||data==null||data.getData()==null)return;
  try(TripStore db=new TripStore(this);Cursor c=db.one(selectedId);
      java.io.OutputStream out=getContentResolver().openOutputStream(data.getData())){
   if(out==null||!c.moveToFirst())throw new Exception("Journey not found");
   JSONArray pts=new JSONArray(c.getString(c.getColumnIndexOrThrow("points")));
   StringBuilder s=new StringBuilder();
   if(exportType==1){
    s.append("<?xml version='1.0' encoding='UTF-8'?><gpx version='1.1' creator='DriveTrack' xmlns='http://www.topografix.com/GPX/1/1'><trk><name>DriveTrack journey</name><trkseg>");
    java.text.SimpleDateFormat iso=new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",java.util.Locale.US);iso.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
    for(int i=0;i<pts.length();i++){JSONArray p=pts.getJSONArray(i);
     if(i>0&&RouteGaps.gap(pts.optJSONArray(i-1),p))s.append("</trkseg><trkseg>");
     s.append("<trkpt lat='").append(p.getDouble(0)).append("' lon='").append(p.getDouble(1)).append("'>");
     if(p.optLong(2,0)>0)s.append("<time>").append(iso.format(new java.util.Date(p.optLong(2)))).append("</time>");
     s.append("</trkpt>");}
    s.append("</trkseg></trk></gpx>");
   }else if(exportType==2){
    s.append("point,latitude,longitude,timestamp_ms,segment,gap_type,raw_mps,display_mps,horizontal_accuracy_m,speed_accuracy_mps\n");
    String csvRaw=c.getString(c.getColumnIndexOrThrow("telemetry"));
    JSONArray csvSamples=new JSONArray(csvRaw==null?"[]":csvRaw);
    int segment=1,j=0;
    for(int i=0;i<pts.length();i++){JSONArray p=pts.getJSONArray(i);long t=p.optLong(2,0);
     boolean gap=i>0&&RouteGaps.gap(pts.optJSONArray(i-1),p);if(gap)segment++;
     s.append(i).append(',').append(p.getDouble(0)).append(',').append(p.getDouble(1)).append(',').append(t>0?String.valueOf(t):"").append(',').append(segment).append(',').append(gap?(p.optInt(3)==2?"pause":p.optInt(3)==1?"gps":"unknown"):"");
     while(j<csvSamples.length()){JSONArray row=csvSamples.optJSONArray(j);if(row==null||row.optLong(0,0)<=0||row.optLong(0,0)<t-100){j++;continue;}break;}
     JSONArray row=csvSamples.optJSONArray(j);boolean match=t>0&&row!=null&&Math.abs(row.optLong(0,0)-t)<=100;
     for(int k=1;k<=4;k++)s.append(',').append(match&&!row.isNull(k)?row.optString(k,""):"");
     s.append('\n');
    }
   }else{
    JSONObject trip=new JSONObject();
     trip.put("app_version",BuildConfig.VERSION_NAME);
     trip.put("exported_at",System.currentTimeMillis());
     trip.put("speed_sample_format","timestamp_ms,raw_mps,display_mps,horizontal_accuracy_m,speed_accuracy_mps,filter_mode,position_speed_mps,mismatch_windows");
      trip.put("pause_event_format","pause,start_timestamp_ms,end_timestamp_ms");
      trip.put("paused_ms",c.getLong(c.getColumnIndexOrThrow("pausedms")));
      trip.put("moving_ms",c.getLong(c.getColumnIndexOrThrow("movingms")));
    trip.put("started",c.getLong(c.getColumnIndexOrThrow("started")));trip.put("ended",c.getLong(c.getColumnIndexOrThrow("ended")));
    trip.put("distance_metres",c.getDouble(c.getColumnIndexOrThrow("distance")));
    trip.put("max_speed_metres_per_second",c.getDouble(c.getColumnIndexOrThrow("maxspeed")));
    trip.put("points",pts);
    String samples=c.getString(c.getColumnIndexOrThrow("telemetry"));
    trip.put("telemetry",new JSONArray(samples==null?"[]":samples));
    s.append(trip.toString(2));
   }
   out.write(s.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
   Toast.makeText(this,"Journey exported",Toast.LENGTH_LONG).show();
  }catch(Exception e){new AlertDialog.Builder(this).setMessage("Export failed: "+e.getMessage()).setPositiveButton("OK",null).show();}
 }
}
