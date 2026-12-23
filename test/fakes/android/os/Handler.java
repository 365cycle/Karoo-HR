package android.os; import java.util.*;
public class Handler{ static class T{long at,seq;Runnable r;} static long seq; static PriorityQueue<T> q=new PriorityQueue<>((a,b)->a.at!=b.at?Long.compare(a.at,b.at):Long.compare(a.seq,b.seq));
 public Handler(Looper l){} public boolean post(Runnable r){return postDelayed(r,0);} public boolean postDelayed(Runnable r,long d){T t=new T();t.at=SystemClock.now+d;t.seq=seq++;t.r=r;q.add(t);return true;}
 public void removeCallbacks(Runnable r){q.removeIf(t->t.r==r);} public static void advance(long ms){long end=SystemClock.now+ms; while(!q.isEmpty()&&q.peek().at<=end){T t=q.poll();SystemClock.now=Math.max(SystemClock.now,t.at);t.r.run();} SystemClock.now=end;}}
