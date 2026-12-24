package net.whutlink;

import android.content.*;
import android.net.*;
import android.net.wifi.*;
import android.location.LocationManager;
import android.os.*;
import java.net.*;
import java.util.*;
import java.io.*;

final class Wifi {
    final Network net;
    final String ssid,ip,ap;
    Wifi(Network n,String s,String i,String a){net=n;ssid=s;ip=i;ap=a;}
    static boolean permission(Context c){return c.checkSelfPermission("android.permission.ACCESS_FINE_LOCATION")==0;}
    static boolean location(Context c){return c.getSystemService(LocationManager.class).isLocationEnabled();}
    static Wifi now(Context c){
        try{
            if(!permission(c)||!location(c))return null;
            ConnectivityManager cm=c.getSystemService(ConnectivityManager.class);
            WifiInfo w=c.getApplicationContext().getSystemService(WifiManager.class).getConnectionInfo();
            if(w==null||w.getSSID()==null||w.getBSSID()==null)return null;
            String s=w.getSSID(),ap=w.getBSSID().toLowerCase(Locale.ROOT);
            if(s.startsWith("\"")&&s.endsWith("\"")&&s.length()>1)s=s.substring(1,s.length()-1);
            if(!ap.matches("[a-f0-9]{2}(:[a-f0-9]{2}){5}")||ap.equals("02:00:00:00:00:00")||ap.equals("00:00:00:00:00:00"))return null;
            for(Network n:cm.getAllNetworks()){
                NetworkCapabilities caps=cm.getNetworkCapabilities(n);
                if(caps==null||!caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                        ||!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN))continue;
                LinkProperties link=cm.getLinkProperties(n);
                if(link==null)continue;
                for(LinkAddress a:link.getLinkAddresses()){
                    if(!(a.getAddress() instanceof Inet4Address))continue;
                    byte[] b=a.getAddress().getAddress();
                    int ip=(b[0]&255)|((b[1]&255)<<8)|((b[2]&255)<<16)|(b[3]<<24);
                    if(ip==w.getIpAddress()&&ip!=0)return new Wifi(n,s,a.getAddress().getHostAddress(),ap);
                }
            }
        }catch(Exception ignored){}
        return null;
    }
    boolean same(Context c){
        Wifi w=now(c);
        return w!=null&&net.equals(w.net)&&ssid.equals(w.ssid)&&ap.equals(w.ap)&&ip.equals(w.ip);
    }
    boolean trusted(Context c){
        SharedPreferences p=Vault.prefs(c);
        return Portal.campus(ssid)&&(p.getBoolean("roam"+ssid,false)
              ||p.getStringSet("aps"+ssid,Collections.emptySet()).contains(ap));
    }
    static class Transport implements Portal.Wire {
        final Wifi wifi;
        final Context ctx;
        final java.net.CookieManager jar=new java.net.CookieManager(null,CookiePolicy.ACCEPT_ORIGINAL_SERVER);
        final java.util.function.BooleanSupplier active;
        Transport(Context c,Wifi w,java.util.function.BooleanSupplier a){ctx=c;wifi=w;active=a;}
        void guard()throws IOException{
            if(!active.getAsBoolean()||!wifi.same(ctx)||!wifi.trusted(ctx))throw new IOException();
        }
        public Portal.Reply call(String addr,String body,String token,String ref)throws Exception{
            guard();
            boolean probe=addr.equals(Portal.PROBE);
            if((probe&&(body!=null||token!=null||ref!=null))||(!probe&&Portal.allowed(addr,false)==null)
                ||(body!=null&&!Portal.canPost(addr)))throw new IOException();
            URI uri=new URI(addr);
            HttpURLConnection h=(HttpURLConnection)wifi.net.openConnection(uri.toURL(),java.net.Proxy.NO_PROXY);
            h.setConnectTimeout(4500); h.setReadTimeout(4500); h.setUseCaches(false);
            h.setInstanceFollowRedirects(false);
            h.setRequestProperty("Connection","close");
            h.setRequestProperty("Accept-Encoding","identity");
            try{
                if(!probe){
                    for(Map.Entry<String,List<String>> e:jar.get(uri,Collections.emptyMap()).entrySet())
                        for(String v:e.getValue())h.addRequestProperty(e.getKey(),v);
                    if(ref!=null)h.setRequestProperty("Referer",ref);
                    if(token!=null)h.setRequestProperty("X-CSRF-Token",token);
                }
                if(body!=null){
                    h.setRequestMethod("POST"); h.setDoOutput(true);
                    h.setRequestProperty("Origin","http://"+uri.getHost());
                    h.setRequestProperty("Content-Type","application/x-www-form-urlencoded; charset=UTF-8");
                    h.setRequestProperty("X-Requested-With","XMLHttpRequest");
                    byte[] b=body.getBytes("UTF-8"); h.setFixedLengthStreamingMode(b.length);
                    guard();
                    try(OutputStream out=h.getOutputStream()){guard();out.write(b);}
                }
                int code=h.getResponseCode();
                if(!probe)jar.put(uri,h.getHeaderFields());
                ByteArrayOutputStream buf=new ByteArrayOutputStream();
                if(code==200){
                    long until=SystemClock.elapsedRealtime()+7500;
                    try(InputStream in=h.getInputStream()){
                        byte[] b=new byte[4096]; int n;
                        while((n=in.read(b))!=-1){
                            if(buf.size()+n>524288||SystemClock.elapsedRealtime()>until)throw new IOException();
                            buf.write(b,0,n);
                        }
                    }
                }
                return new Portal.Reply(code,buf.toString("UTF-8"),h.getHeaderField("Location"));
            }finally{h.disconnect();}
        }
    }
}
