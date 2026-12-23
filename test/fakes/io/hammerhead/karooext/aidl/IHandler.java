package io.hammerhead.karooext.aidl;
import android.os.*; public interface IHandler{void onNext(Bundle b)throws RemoteException; void onError(String s)throws RemoteException; void onComplete()throws RemoteException; abstract class Stub implements IHandler{}}
