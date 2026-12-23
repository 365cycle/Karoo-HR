package android.bluetooth; import android.os.*;
public class BluetoothGatt{public static final int GATT_SUCCESS=0; public BluetoothDevice d;public BluetoothGattCallback cb;public boolean live,closed,p=true; static Handler h=new Handler(null); BluetoothGattService s=new BluetoothGattService();
 BluetoothGatt(BluetoothDevice d,BluetoothGattCallback cb){this.d=d;this.cb=cb; h.postDelayed(()->{if(closed||d.hang||!d.inRange)return; live=true; done(); cb.onConnectionStateChange(this,0,2);},700);}
 void done(){if(p){p=false;BluetoothDevice.pending--;}}
 public BluetoothDevice getDevice(){return d;} public boolean discoverServices(){h.postDelayed(()->{if(live)cb.onServicesDiscovered(this,0);},300);return true;} public BluetoothGattService getService(java.util.UUID u){return s;}
 public boolean setCharacteristicNotification(BluetoothGattCharacteristic c,boolean b){return true;}
 public boolean writeDescriptor(BluetoothGattDescriptor x){h.postDelayed(()->{if(live){cb.onDescriptorWrite(this,x,0);beat();}},100);return true;}
 void beat(){if(!live)return; if(!d.silent){s.c.v=new byte[]{(byte)(d.contact?6:4),(byte)d.bpm};cb.onCharacteristicChanged(this,s.c);} h.postDelayed(this::beat,1000);}
 public void disconnect(){live=false;} public void close(){if(!closed){closed=true;live=false;done();BluetoothDevice.open--;}}}
