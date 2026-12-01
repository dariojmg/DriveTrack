package com.drivetrack.app;
import android.content.*;import android.database.*;import android.database.sqlite.*;
public class TripStore extends SQLiteOpenHelper {
 public TripStore(Context c){super(c,"trips.db",null,6);}
 public void onCreate(SQLiteDatabase db){db.execSQL("CREATE TABLE trips(id INTEGER PRIMARY KEY AUTOINCREMENT,started INTEGER,ended INTEGER,distance REAL,maxspeed REAL,movingms INTEGER,pausedms INTEGER DEFAULT 0,points TEXT,telemetry TEXT,title TEXT,notes TEXT)");db.execSQL("CREATE TABLE fuel(id INTEGER PRIMARY KEY AUTOINCREMENT,filled_at INTEGER NOT NULL,amount_cents INTEGER NOT NULL,litres_milli INTEGER NOT NULL,odometer_km REAL,station TEXT,full_tank INTEGER NOT NULL DEFAULT 0,pre_fill_level TEXT NOT NULL DEFAULT 'Unknown')");}
 public void onUpgrade(SQLiteDatabase db,int a,int b){if(a<2)db.execSQL("ALTER TABLE trips ADD COLUMN pausedms INTEGER DEFAULT 0");if(a<3)db.execSQL("ALTER TABLE trips ADD COLUMN telemetry TEXT");if(a<4){db.execSQL("ALTER TABLE trips ADD COLUMN title TEXT");db.execSQL("ALTER TABLE trips ADD COLUMN notes TEXT");}if(a<5)db.execSQL("CREATE TABLE IF NOT EXISTS fuel(id INTEGER PRIMARY KEY AUTOINCREMENT,filled_at INTEGER NOT NULL,amount_cents INTEGER NOT NULL,litres_milli INTEGER NOT NULL,odometer_km REAL,station TEXT,full_tank INTEGER NOT NULL DEFAULT 0)");
  if(a<6)db.execSQL("ALTER TABLE fuel ADD COLUMN pre_fill_level TEXT NOT NULL DEFAULT 'Unknown'");}
 public void save(long start,long end,double distance,double max,long moving,long paused,String points,String telemetry){ContentValues v=new ContentValues();v.put("started",start);v.put("ended",end);v.put("distance",distance);v.put("maxspeed",max);v.put("movingms",moving);v.put("pausedms",paused);v.put("points",points);v.put("telemetry",telemetry);getWritableDatabase().insert("trips",null,v);}
 public Cursor all(){return getReadableDatabase().rawQuery("SELECT * FROM trips ORDER BY started DESC",null);}
 public Cursor one(long id){return getReadableDatabase().rawQuery("SELECT * FROM trips WHERE id=?",new String[]{String.valueOf(id)});}
 public static String validPreFillLevel(String value){
  if(value==null)return "Unknown";
  for(String allowed:new String[]{"Empty","1/4","1/2","3/4","Full","Unknown"})
   if(allowed.equals(value))return value;
  return "Unknown";
 }
 private ContentValues fuelValues(long filledAt,long cents,long milliLitres,Double odometer,String station,boolean full,String preFill){
  if(filledAt<=0||cents<=0||milliLitres<=0)throw new IllegalArgumentException("Date, cost and litres must be positive");
  ContentValues v=new ContentValues();
  v.put("filled_at",filledAt);v.put("amount_cents",cents);v.put("litres_milli",milliLitres);
  if(odometer!=null)v.put("odometer_km",odometer);else v.putNull("odometer_km");
  v.put("station",station==null?"":station.trim());v.put("full_tank",full?1:0);
  v.put("pre_fill_level",validPreFillLevel(preFill));return v;
 }
 public long addFuel(long filledAt,long cents,long milliLitres,Double odometer,String station,boolean full,String preFill){
  return getWritableDatabase().insertOrThrow("fuel",null,fuelValues(filledAt,cents,milliLitres,odometer,station,full,preFill));
 }
 public boolean updateFuel(long id,long filledAt,long cents,long milliLitres,Double odometer,String station,boolean full,String preFill){
  return getWritableDatabase().update("fuel",fuelValues(filledAt,cents,milliLitres,odometer,station,full,preFill),"id=?",new String[]{String.valueOf(id)})==1;
 }
 public Cursor fuelOne(long id){return getReadableDatabase().rawQuery("SELECT * FROM fuel WHERE id=?",new String[]{String.valueOf(id)});}
 public Cursor fuelAll(){return getReadableDatabase().rawQuery("SELECT * FROM fuel ORDER BY filled_at DESC,id DESC",null);}
 public void deleteFuel(long id){getWritableDatabase().delete("fuel","id=?",new String[]{String.valueOf(id)});}

 public org.json.JSONObject exportAll() throws org.json.JSONException {
  org.json.JSONObject root=new org.json.JSONObject();
  root.put("format","DriveTrack JSON");root.put("version",2);
  root.put("app_version",com.drivetrack.app.BuildConfig.VERSION_NAME);
  root.put("exported_at",System.currentTimeMillis());
  root.put("units","metres,metres_per_second,unix_milliseconds");
  org.json.JSONArray journeys=new org.json.JSONArray();
  try(android.database.Cursor c=all()){
   while(c.moveToNext()){
    org.json.JSONObject item=new org.json.JSONObject();
    for(String key:new String[]{"id","started","ended","distance","maxspeed","movingms","pausedms","title","notes"}){
     int col=c.getColumnIndex(key);
     if(col>=0)item.put(key,c.getString(col));
    }
    item.put("points",new org.json.JSONArray(c.getString(c.getColumnIndexOrThrow("points"))));
    int col=c.getColumnIndex("telemetry");
    item.put("telemetry",new org.json.JSONArray(col<0||c.isNull(col)?"[]":c.getString(col)));
    journeys.put(item);
   }
  }
  root.put("journeys",journeys);
  org.json.JSONArray fuelEntries=new org.json.JSONArray();
  try(Cursor c=fuelAll()){while(c.moveToNext()){
   org.json.JSONObject e=new org.json.JSONObject();
   for(String key:new String[]{"id","filled_at","amount_cents","litres_milli","odometer_km","station","full_tank","pre_fill_level"}){
    int col=c.getColumnIndexOrThrow(key);
    if(c.isNull(col))e.put(key,org.json.JSONObject.NULL);
    else if(key.equals("odometer_km"))e.put(key,c.getDouble(col));
    else if(key.equals("station")||key.equals("pre_fill_level"))e.put(key,c.getString(col));
    else e.put(key,c.getLong(col));
   }fuelEntries.put(e);
  }}
  root.put("fuel_entries",fuelEntries);return root;
 }
 public int importDatabase(Context context,android.net.Uri uri) throws Exception {
  java.io.File tmp=java.io.File.createTempFile("drivetrack-import-", ".db",context.getCacheDir());
  try {
   try(java.io.InputStream in=context.getContentResolver().openInputStream(uri);
       java.io.FileOutputStream out=new java.io.FileOutputStream(tmp)){
    if(in==null)throw new java.io.IOException("Backup not accessible");
    byte[] buffer=new byte[16384];int count;long total=0;
    while((count=in.read(buffer))!=-1){total+=count;if(total>100*1024*1024)throw new java.io.IOException("Backup exceeds 100 MB");out.write(buffer,0,count);}
   }
   int imported=0;
   try(SQLiteDatabase source=SQLiteDatabase.openDatabase(tmp.getAbsolutePath(),null,SQLiteDatabase.OPEN_READONLY);
       Cursor verify=source.rawQuery("PRAGMA integrity_check",null)){
    if(!verify.moveToFirst()||!"ok".equalsIgnoreCase(verify.getString(0)))throw new java.io.IOException("SQLite backup failed integrity check");
    int telemetryColumn=-1,titleColumn=-1,notesColumn=-1;
    try(Cursor columns=source.rawQuery("PRAGMA table_info(trips)",null)){
     while(columns.moveToNext()){
      String col=columns.getString(1);
      if("telemetry".equals(col))telemetryColumn=1;
      if("title".equals(col))titleColumn=1;
      if("notes".equals(col))notesColumn=1;
     }
    }
    String select="SELECT started,ended,distance,maxspeed,movingms,pausedms,points"+
      (telemetryColumn>=0?",telemetry":" ,NULL AS telemetry")+
      (titleColumn>=0?",title":" ,NULL AS title")+
      (notesColumn>=0?",notes":" ,NULL AS notes")+" FROM trips ORDER BY started";
    try(Cursor rows=source.rawQuery(select,null)){
     SQLiteDatabase destination=getWritableDatabase();
     destination.beginTransaction();
     try {
      while(rows.moveToNext()){
       long start=rows.getLong(0),end=rows.getLong(1);
       if(start<=0||end<start)throw new java.io.IOException("Invalid timestamps in backup");
       String pts=rows.getString(6);
       new org.json.JSONArray(pts==null?"[]":pts);
       try(Cursor existing=destination.rawQuery("SELECT 1 FROM trips WHERE started=? AND ended=? LIMIT 1",new String[]{String.valueOf(start),String.valueOf(end)})){
        if(existing.moveToFirst())continue;
       }
       ContentValues v=new ContentValues();
       v.put("started",start);v.put("ended",end);
       v.put("distance",rows.getDouble(2));v.put("maxspeed",rows.getDouble(3));
       v.put("movingms",rows.getLong(4));v.put("pausedms",rows.getLong(5));
       v.put("points",pts);
       String telemetry=rows.getString(7);
       new org.json.JSONArray(telemetry==null?"[]":telemetry);
       v.put("telemetry",telemetry==null?"[]":telemetry);
       v.put("title",rows.getString(8));v.put("notes",rows.getString(9));
       if(destination.insertOrThrow("trips",null,v)>0)imported++;
      }
      // Restore fuel records when the source backup has the v5 fuel table.
      boolean hasFuelTable=false;
      try(Cursor tables=source.rawQuery("SELECT name FROM sqlite_master WHERE type='table' AND name='fuel'",null)){
       hasFuelTable=tables.moveToFirst();
      }
      if(hasFuelTable){
       boolean sourceHasLevel=false;
       try(Cursor cols=source.rawQuery("PRAGMA table_info(fuel)",null)){
        while(cols.moveToNext())if("pre_fill_level".equals(cols.getString(1)))sourceHasLevel=true;
       }
       String query="SELECT filled_at,amount_cents,litres_milli,odometer_km,station,full_tank"+(sourceHasLevel?",pre_fill_level":"")+
         " FROM fuel ORDER BY filled_at";
       try(Cursor fuel=source.rawQuery(query,null)){
        while(fuel.moveToNext()){
         long when=fuel.getLong(0),cents=fuel.getLong(1),millilitres=fuel.getLong(2);
         if(when<=0||cents<=0||millilitres<=0)continue;
         String station=fuel.getString(4),preFill=sourceHasLevel?fuel.getString(6):"Unknown";
         String[] args={String.valueOf(when),String.valueOf(cents),String.valueOf(millilitres),station==null?"":station};
         try(Cursor duplicate=destination.rawQuery("SELECT 1 FROM fuel WHERE filled_at=? AND amount_cents=? AND litres_milli=? AND COALESCE(station,'')=? LIMIT 1",args)){
          if(duplicate.moveToFirst())continue;
         }
         ContentValues fv=new ContentValues();fv.put("filled_at",when);fv.put("amount_cents",cents);fv.put("litres_milli",millilitres);
         if(fuel.isNull(3))fv.putNull("odometer_km");else fv.put("odometer_km",fuel.getDouble(3));
         fv.put("station",station);fv.put("full_tank",fuel.getInt(5));
         fv.put("pre_fill_level",validPreFillLevel(preFill));
         destination.insertOrThrow("fuel",null,fv);
        }
       }
      }
      destination.setTransactionSuccessful();
     }finally{destination.endTransaction();}
    }
   }
   return imported;
  }finally{tmp.delete();}
 }
 public void rename(long id,String title,String notes){
  ContentValues c=new ContentValues();c.put("title",title);c.put("notes",notes);
  getWritableDatabase().update("trips",c,"id=?",new String[]{String.valueOf(id)});
 }
 public int countEmpty(){try(Cursor c=getReadableDatabase().rawQuery("SELECT COUNT(*) FROM trips WHERE distance<20",null)){return c.moveToFirst()?c.getInt(0):0;}}
 public int deleteEmpty(){return getWritableDatabase().delete("trips","distance<20",null);}
 public void deleteOne(long id){getWritableDatabase().delete("trips","id=?",new String[]{String.valueOf(id)});}
 public void deleteAll(){getWritableDatabase().delete("trips",null,null);}
}
