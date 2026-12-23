package android.bluetooth.le; import java.util.*; import android.os.*; import android.bluetooth.*;
public class BluetoothLeScanner{public static List<BluetoothDevice> world=new ArrayList<>(); public static List<Long> starts=new ArrayList<>(); public static ScanCallback cb; static Handler h=new Handler(null);
 public void startScan(List<ScanFilter> f,ScanSettings s,ScanCallback c){if(cb!=null)throw new RuntimeException("double scan"); starts.add(SystemClock.now);cb=c;adv(c,starts.size());}
 void adv(ScanCallback c,int n){h.postDelayed(()->{if(cb!=c||starts.size()!=n)return; for(BluetoothDevice d:world)if(d.inRange&&(d.g==null||d.g.closed))c.onScanResult(1,new ScanResult(d)); adv(c,n);},500);}
 public void stopScan(ScanCallback c){cb=null;}}
