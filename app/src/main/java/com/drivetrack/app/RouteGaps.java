package com.drivetrack.app;
import org.json.JSONArray;
final class RouteGaps {
 static final long LIMIT_MS=5000;
 static boolean gap(JSONArray a,JSONArray b){return a!=null&&b!=null&&(b.optInt(3,0)>0||(a.optLong(2,0)>0&&b.optLong(2,0)-a.optLong(2,0)>LIMIT_MS));}
 // Fourth point field: 1 = GPS interruption, 2 = manual pause. Old gaps are explicitly uncertain.
 static final String JS="function splitRoute(p){var out=[],seg=[];p.forEach(function(q,i){if(i&&routeGap(p[i-1],q)){out.push(seg);seg=[];}seg.push([q[0],q[1]]);});if(seg.length)out.push(seg);return out;}function routeGap(a,b){return b[3]>0||(a[2]>0&&b[2]-a[2]>5000);}function gapMarkers(p,m,layer){layer.clearLayers();for(var i=1;i<p.length;i++){var a=p[i-1],b=p[i];if(!routeGap(a,b))continue;var paused=b[3]===2,known=b[3]===1;var dur=Math.max(0,Math.round((b[2]-a[2])/1000));var title=paused?'Recording paused':known?'GPS interrupted':'Recording gap (GPS or pause)';[[a,paused?'Ⅱ':'×','#e69a36','Last recorded point'],[b,'✓','#40d58a','Recording resumed']].forEach(function(v){var icon=L.divIcon({className:'',html:'<div style=\\\"background:'+v[2]+';color:#142329;border:2px solid white;border-radius:50%;width:18px;height:18px;text-align:center;line-height:18px;font-weight:bold\\\">'+v[1]+'</div>',iconSize:[22,22],iconAnchor:[11,11]});L.marker([v[0][0],v[0][1]],{icon:icon}).bindPopup(title+'<br>'+v[3]+'<br>'+new Date(v[0][2]).toLocaleTimeString()+'<br>Between fixes: '+dur+'s').addTo(layer);});}}";
}
