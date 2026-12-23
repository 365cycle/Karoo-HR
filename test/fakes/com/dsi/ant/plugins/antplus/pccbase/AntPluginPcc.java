package com.dsi.ant.plugins.antplus.pccbase;
import com.dsi.ant.plugins.antplus.pcc.defines.*; public class AntPluginPcc{public interface IPluginAccessResultReceiver<T extends AntPluginPcc>{void onResultReceived(T t,RequestAccessResult r,DeviceState s);} public interface IDeviceStateChangeReceiver{void onDeviceStateChange(DeviceState s);}}
