package io.hammerhead.karooext.aidl;
import android.os.*; import java.util.*;
public class IKarooSystem implements IBinder{public static IKarooSystem I=new IKarooSystem(); public static String hr,speed; public static boolean reachable=true,paired; static Set<String> speeds=new HashSet<>(); static Map<String,IHandler> m=new HashMap<>(); public static String asked=""; static Handler h=new Handler(null);
 public static class Stub{public static IKarooSystem asInterface(IBinder b){return I;}}
 public static int consumers(){return m.size();}
 public void addEventConsumer(String id,Bundle b,IHandler k)throws RemoteException{m.put(id,k);if(b.getString("value").contains("SPEED"))speeds.add(id);asked+=b.getString("value")+" "; if(id.endsWith("SavedDevices")){if(!paired)return;Bundle r=new Bundle();r.putString("value","{\"devices\":[{\"id\":\"a1\",\"connectionType\":\"ANT_PLUS\",\"name\":\"Heart Rate 436137\",\"enabled\":true,\"supportedDataTypes\":[\"TYPE_HEART_RATE_ID\"]},{\"id\":\"p\",\"connectionType\":\"ANT_PLUS\",\"name\":\"Power\",\"enabled\":true}]}");k.onNext(r);} else beat(id,k);}
 void beat(String id,IHandler k){if(m.get(id)!=k)return; Bundle r=new Bundle();r.putString("value",id.endsWith("stream")&&speeds.contains(id)?speed:hr);try{k.onNext(r);}catch(RemoteException e){} h.postDelayed(()->beat(id,k),1000);}
 public void removeEventConsumer(String id)throws RemoteException{m.remove(id);}}
