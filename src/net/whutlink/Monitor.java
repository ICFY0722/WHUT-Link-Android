package net.whutlink;

import android.app.*;
import android.os.*;
import android.content.*;
import android.net.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.io.IOException;

public final class Monitor extends Service {
    static volatile Monitor instance;
    static volatile String title="自动登录已关闭",detail="保存账号并信任校园 Wi-Fi 后开启";
    static final String CHANNEL="wifi";
    final Handler main=new Handler(Looper.getMainLooper());
    final ExecutorService work=Executors.newSingleThreadExecutor();
    final AtomicBoolean busy=new AtomicBoolean();
    volatile boolean stopped=false;
    ConnectivityManager manager;
    SharedPreferences prefs;
    int failures;
    final Runnable tick=()->check();
    final ConnectivityManager.NetworkCallback callback=new ConnectivityManager.NetworkCallback(){
        public void onAvailable(Network n){plan(2300);}
        public void onLost(Network n){plan(2500);}
    };
    public IBinder onBind(Intent i){return null;}
    Notification note(){
        PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE);
        PendingIntent stop=PendingIntent.getService(this,1,new Intent(this,Monitor.class).setAction("stop"),PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this,CHANNEL).setSmallIcon(R.drawable.signal)
            .setContentTitle("校园网助手 · "+title).setContentText(detail).setContentIntent(open)
            .setOngoing(true).setShowWhen(false).setOnlyAlertOnce(true)
            .addAction(new Notification.Action.Builder(null,"停止",stop).build()).build();
    }
    public void onCreate(){
        super.onCreate();
        prefs=Vault.prefs(this);
        manager=getSystemService(ConnectivityManager.class);
        getSystemService(NotificationManager.class).createNotificationChannel(
            new NotificationChannel(CHANNEL,"校园网连接状态",NotificationManager.IMPORTANCE_LOW));
        try{
            title="正在检查连接";detail="仅检查 WHUT-ISP 和 WHUT-WLAN";
            startForeground(13,note());
            instance=this;
            manager.registerNetworkCallback(new NetworkRequest.Builder()
                .addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build(),callback);
        }catch(Exception ex){title="启动失败";detail="请允许精确位置并打开系统定位";stopped=true;stopSelf();}
    }
    public int onStartCommand(Intent i,int flags,int id){
        if(i!=null&&"stop".equals(i.getAction())){end();return START_NOT_STICKY;}
        if(!stopped)plan(100);
        return START_NOT_STICKY;
    }
    void end(){stopped=true;stopSelf();}
    public void onDestroy(){
        stopped=true;
        if(instance==this){instance=null;title="自动登录已关闭";detail="开启后将自动检查已信任的校园网";}
        try{manager.unregisterNetworkCallback(callback);}catch(Exception ignored){}
        main.removeCallbacksAndMessages(null);work.shutdownNow();stopForeground(true);
        super.onDestroy();
    }
    void plan(long ms){
        main.post(()->{if(!stopped){main.removeCallbacks(tick);main.postDelayed(tick,ms);}});
    }
    void show(String t,String d){
        if(stopped)return;
        title=t;detail=d;
        try{getSystemService(NotificationManager.class).notify(13,note());}catch(Exception ignored){}
    }
    void retry(){
        if(busy.get())return;
        Wifi w=Wifi.now(this);
        if(w!=null&&w.trusted(this))prefs.edit().remove("block"+w.ssid).apply();
        failures=0;plan(10);
    }
    void check(){
        if(stopped)return;
        if(!busy.compareAndSet(false,true)){plan(4000);return;}
        work.execute(()->{
            long next=90000;
            try{next=cycle();}catch(Exception ex){show("检测暂时失败","稍后会自动检查");}
            finally{busy.set(false);plan(next);}
        });
    }
    long cycle()throws Exception {
        Wifi w=Wifi.now(this);
        if(!Wifi.permission(this)||!Wifi.location(this)){
            show("无法读取网络","请打开定位并允许精确位置");return 30000;
        }
        if(w==null||!Portal.campus(w.ssid)){
            show("等待校园网","连接宿舍或教学区 Wi-Fi 后自动检测");return 90000;
        }
        if(!w.trusted(this)){show("等待确认",w.ssid+" · 请先信任当前接入点");return 30000;}
        String key="block"+w.ssid;
        if(prefs.getBoolean(key,false)){
            show(Portal.Result.BLOCKED.title,Portal.Result.BLOCKED.detail);return 90000;
        }
        Wifi.Transport wire=new Wifi.Transport(this,w,()->!stopped);
        Portal portal=new Portal(w.ssid,w.ip,wire);
        Portal.Result result;
        try{
            result=portal.run(new Portal.Login(){
                public String[] read()throws Exception{wire.guard();return Vault.read(Monitor.this);}
                public void sending()throws Exception{
                    wire.guard();
                    if(!prefs.edit().putBoolean(key,true).commit())throw new IOException();
                    show("正在登录",w.ssid+" · 正在等待认证结果");
                }
            });
            if(result==Portal.Result.ACCEPTED){
                Thread.sleep(3500);
                if(portal.probe().online())result=Portal.Result.DONE;
            }
        }catch(Exception e){
            result=prefs.getBoolean(key,false)?Portal.Result.BLOCKED:Portal.Result.WAIT;
        }
        if(stopped)return 30000;
        if(result==Portal.Result.ONLINE||result==Portal.Result.DONE){
            prefs.edit().remove(key).apply();failures=0;
        }
        if(!w.same(this))return 3000;
        show(result.title,w.ssid+" · "+result.detail);
        if(result==Portal.Result.WAIT||result==Portal.Result.UNKNOWN)return Math.min(300000L,15000L<<Math.min(failures++,4));
        return result==Portal.Result.DONE?150000:120000;
    }
}
