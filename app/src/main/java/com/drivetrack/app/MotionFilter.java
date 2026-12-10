package com.drivetrack.app;
/** GPS-only motion state. Raw samples are retained by TrackingService. */
final class MotionFilter {
 boolean moving=false,held=false;
 double confirmedPeak=0,previous=0;
 private int strong=0,slow=0,quiet=0;
 private double pending=Double.NaN,heading=Double.NaN;
 void reset(){moving=false;held=false;confirmedPeak=0;previous=0;strong=slow=quiet=0;pending=heading=Double.NaN;}
 double update(double raw,boolean usable,double uncertainty,double accuracy,double step,double bearing,double dt){
  held=false;
  if(!usable){held=true;strong=slow=quiet=0;pending=Double.NaN;return previous;}
  double err=Double.isFinite(uncertainty)?uncertainty:1.5;
  boolean credible=accuracy<=20&&err<=1.5&&raw-err>=.45;
  boolean aligned=Double.isFinite(heading)&&Double.isFinite(bearing)&&Math.abs(Math.IEEEremainder(bearing-heading,360))<=60;
  if(!moving){
   strong=credible&&raw>=1.5?strong+1:0;
   slow=credible&&raw>=.65&&step>=.7&&aligned?slow+1:0;
   heading=step>=.7?bearing:Double.NaN;
   if(strong<2&&slow<2){previous=0;return 0;}
   moving=true;quiet=0;pending=Double.NaN;previous=raw;return raw;
  }
  if(raw<=.35&&err<=.7){moving=false;strong=slow=quiet=0;previous=0;pending=heading=Double.NaN;return 0;}
  quiet=raw<=.65&&raw<=err+.3?quiet+1:0;
  if(quiet>=2){moving=false;strong=slow=quiet=0;previous=0;pending=heading=Double.NaN;return 0;}
  // Hold isolated upward spikes; a second consistent sample can confirm a change.
  double rise=raw-previous;
  if(rise>Math.max(2.5,2.8*dt)&&raw>=8){
   if(!Double.isFinite(pending)||Math.abs(raw-pending)>Math.max(2,2.8*dt)){
    pending=raw;held=true;return previous;
   }
  }
  pending=Double.NaN;
  if(err<=1.8&&accuracy<=25)confirmedPeak=Math.max(confirmedPeak,Math.min(previous,raw));
  previous=raw;return raw;
 }
}
