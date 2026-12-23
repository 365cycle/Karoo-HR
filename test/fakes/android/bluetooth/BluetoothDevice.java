package android.bluetooth; import android.os.*;
public class BluetoothDevice{public static final int TRANSPORT_LE=2; public static int open,maxOpen,pending,maxPending; public String a; public boolean inRange=true,hang,silent,contact=true; public int bpm,opens; public BluetoothGatt g;
 public BluetoothDevice(String a,int b){this.a=a;bpm=b;} public String getAddress(){return a;} public String getName(){return "Strap "+a;}
 public BluetoothGatt connectGatt(android.content.Context c,boolean auto,BluetoothGattCallback cb,int t){opens++;open++;maxOpen=Math.max(open,maxOpen);pending++;maxPending=Math.max(pending,maxPending);g=new BluetoothGatt(this,cb);return g;}
 public void leave(){inRange=false; if(g!=null&&g.live){BluetoothGatt x=g;x.live=false;x.cb.onConnectionStateChange(x,8,0);}}}
