package net.whutlink;

import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.io.*;
import org.json.JSONObject;

/** Transport is injected so that protocol tests never need Wi-Fi or real credentials. */
final class Portal {
    static final String ISP="WHUT-ISP", WLAN="WHUT-WLAN";
    static final String ROOT="http://172.30.21.100", OLD="http://172.30.16.34";
    static final String PROBE="http://www.msftconnecttest.com/connecttest.txt";
    static boolean campus(String s){return ISP.equals(s)||WLAN.equals(s);}
    static final class Reply {
        final int code; final String body,location;
        Reply(int c,String b,String l){code=c;body=b;location=l;}
        boolean redirect(){return code==301||code==302||code==303||code==307||code==308;}
        boolean online(){return code==200 && "Microsoft Connect Test".equals(body.trim());}
    }
    interface Wire {
        Reply call(String address,String form,String token,String ref) throws Exception;
    }
    interface Login {
        String[] read() throws Exception;
        void sending() throws Exception;
    }
    enum Result {
        ONLINE("网络正常","当前可上网，无需登录"),
        DONE("已恢复连接","已通过认证并确认可以上网"),
        ACCEPTED("认证已提交","尚未确认外网连通，请检查运营商状态"),
        REJECTED("需要手动确认","请检查账号、密码、验证码或欠费情况"),
        UNKNOWN("未确认登录页","未发送账号，请在系统登录页核对网络"),
        WAIT("等待网络响应","未能确认联网状态，稍后再检查"),
        BLOCKED("登录已暂停","请核对账号或手动完成认证，再点「重新检测」");
        final String title,detail;
        Result(String t,String d){title=t;detail=d;}
    }
    final String ssid,ip;
    final Wire http;
    Portal(String s,String i,Wire w){ssid=s;ip=i;http=w;}
    static String enc(String s)throws Exception{return URLEncoder.encode(s,"UTF-8");}
    static Map<String,String> query(URI u)throws Exception {
        Map<String,String> m=new HashMap<>();
        if(u.getRawQuery()==null)return m;
        for(String item:u.getRawQuery().split("&")){
            String[] p=item.split("=",2);
            String k=URLDecoder.decode(p[0],"UTF-8").toLowerCase(Locale.ROOT);
            if(m.containsKey(k))throw new IOException();
            m.put(k,p.length==1?"":URLDecoder.decode(p[1],"UTF-8"));
        }
        return m;
    }
    static URI allowed(String url,boolean relative) throws Exception {
        if(url==null||url.length()>4096||url.contains("\\")||url.contains("#"))return null;
        if(relative&&url.startsWith("/")&&!url.startsWith("//"))url=ROOT+url;
        if(!url.startsWith(ROOT+"/")&&!url.startsWith(OLD+"/"))return null;
        URI u=new URI(url);
        if(!u.getRawPath().matches("/[a-zA-Z0-9_./-]+")||u.getRawPath().contains(".."))return null;
        return u;
    }
    boolean match(Map<String,String> m){
        for(String k:new String[]{"ip","userip","user_ip","wlanuserip"})
            if(m.containsKey(k)&&!ip.equals(m.get(k)))return false;
        return true;
    }
    static boolean canPost(String url){
        return (ROOT+"/api/account/login").equals(url)||(ROOT+"/api/account/check").equals(url)
            ||(OLD+"/include/auth_action.php").equals(url);
    }
    Reply probe() throws Exception {return http.call(PROBE,null,null,null);}
    Result run(Login vault)throws Exception {
        if(!campus(ssid)||ip==null||ip.isEmpty())return Result.UNKNOWN;
        Reply first=probe();
        if(first.online())return Result.ONLINE;
        if(!first.redirect())return Result.WAIT;
        URI page=allowed(first.location,false);
        if(page==null)return Result.UNKNOWN;
        Map<String,String> m=query(page);
        if(!match(m))return Result.UNKNOWN;
        String route=null;
        if(page.toString().startsWith(ROOT+"/api/r/")){
            route=page.getPath().substring(7);
            if(!route.matches("[0-9]{1,12}")||!ip.equals(m.get("userip")))return Result.UNKNOWN;
            Reply r=http.call(page.toString(),null,null,null);
            if(!r.redirect())return Result.UNKNOWN;
            page=allowed(r.location,true);
            if(page==null||!page.toString().startsWith(ROOT+"/"))return Result.UNKNOWN;
            m=query(page);
            if(!match(m))return Result.UNKNOWN;
        }
        if(page.toString().startsWith(OLD+"/"))return legacy(page,m,vault);
        String nas=m.get("nasid");
        if(nas==null||!nas.matches("[0-9]{1,12}")||(route!=null&&!nas.equals(route))
            ||!(ip.equals(m.get("ip"))||ip.equals(m.get("userip"))||route!=null))return Result.UNKNOWN;
        String path=page.getPath();
        if(!path.equals("/tpl/whut/login.html")&&!(ISP.equals(ssid)&&path.equals("/tpl/isp/login.html")))return Result.UNKNOWN;
        String ref=page.toString();
        Reply p=http.call(ref,null,null,null);
        if(p.code!=200)return Result.WAIT;
        Reply token=http.call(ROOT+"/api/csrf-token",null,null,ref);
        if(token.code!=200)return Result.WAIT;
        String csrf=new JSONObject(token.body).optString("csrf_token","");
        if(!csrf.matches("[A-Za-z0-9._+/=~-]{1,512}"))return Result.UNKNOWN;
        String[] c=vault.read();
        String form="username="+enc(c[0])+"&password="+enc(c[1])+"&userIpv4="+enc(ip)+"&nasId="+enc(nas);
        vault.sending();
        if(ISP.equals(ssid)){
            Reply chk=http.call(ROOT+"/api/account/check",form,csrf,ref);
            if(chk.code!=200)return Result.REJECTED;
            JSONObject check=new JSONObject(chk.body);
            if(check.optInt("code",-1)!=0||!"0".equals(check.optString("isChangePwd","0")))return Result.REJECTED;
        }else form+="&switchip=&userMac=&captcha=&captchaId=";
        Reply reply=http.call(ROOT+"/api/account/login",form,csrf,ref);
        if(reply.code!=200||new JSONObject(reply.body).optInt("code",-1)!=0)return Result.REJECTED;
        return Result.ACCEPTED;
    }
    Result legacy(URI page,Map<String,String> m,Login vault)throws Exception {
        if(!ISP.equals(ssid)||!page.getPath().matches("/srun_portal_(pc|phone|mobile)\\.php")
          ||!(ip.equals(m.get("user_ip"))||ip.equals(m.get("ip"))||ip.equals(m.get("wlanuserip"))||ip.equals(m.get("userip"))))
            return Result.UNKNOWN;
        String ac=m.get("ac_id"),mac=m.get("user_mac");
        if(ac==null||!ac.matches("\\d{1,6}")||mac==null||!mac.matches("(?i)[0-9a-f]{2}([:-][0-9a-f]{2}){5}"))return Result.UNKNOWN;
        Reply p=http.call(page.toString(),null,null,null);
        if(p.code!=200||!p.body.toLowerCase(Locale.ROOT).contains("srun"))return Result.UNKNOWN;
        String[] c=vault.read();
        String b="{B}"+Base64.getEncoder().encodeToString(c[1].getBytes(StandardCharsets.UTF_8));
        String form="action=login&ajax=1&ac_id="+ac+"&username="+enc(c[0])+"&password="+enc(b)+
            "&save_me=0&nas_ip=&user_ip="+enc(ip)+"&user_mac="+enc(mac);
        vault.sending();
        Reply r=http.call(OLD+"/include/auth_action.php",form,null,page.toString());
        return r.code==200&&(r.body.contains("login_ok")||r.body.trim().startsWith("successful"))?Result.ACCEPTED:Result.REJECTED;
    }
}
