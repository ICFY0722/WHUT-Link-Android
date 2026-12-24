package net.whutlink;
import java.util.*;
import static net.whutlink.Portal.*;
import static net.whutlink.Portal.Result.*;

public class ProtocolTest implements Wire, Login {
    static final String IP="10.1.2.3", ROUTE=ROOT+"/api/r/52?userip="+IP;
    static final String FINAL=ROOT+"/tpl/isp/login.html?nasId=52&ip="+IP;
    String first=ROUTE,second=FINAL,token="csrf",check="{\"code\":0,\"isChangePwd\":0}", login="{\"code\":0}";
    int posts,reads,sends; boolean isOnline; static int tests;
    static void require(boolean ok){if(!ok)throw new AssertionError("case "+(tests+1));}
    static Reply ok(String body){return new Reply(200,body,null);}
    public String[] read(){reads++;return new String[]{"abc&xyz","P+ &%" };}
    public void sending(){sends++;}
    public Reply call(String url,String form,String csrf,String ref){
        if(url.equals(PROBE)){
            require(form==null&&csrf==null&&ref==null);
            return isOnline?ok("Microsoft Connect Test"):new Reply(302,"",first);
        }
        if(url.equals(ROUTE))return new Reply(302,"",second);
        if(url.equals(ROOT+"/api/csrf-token"))return ok("{\"csrf_token\":\""+token+"\"}");
        if(form==null)return ok("<html>srun</html>");
        posts++;require(canPost(url)&&sends==1&&form.contains("username=abc%26xyz"));
        if(url.startsWith(OLD)){require(form.contains("password=%7BB%7D"));return ok("login_ok");}
        require(csrf.equals("csrf")&&form.contains("password=P%2B+%26%25")&&form.contains("userIpv4="+IP));
        return ok(url.endsWith("/check")?check:login);
    }
    void test(String s,Result want,int n)throws Exception{
        Result r=new Portal(s,IP,this).run(this);
        require(r==want&&posts==n&&reads==(n>0?1:0)&&sends==reads);tests++;
    }
    public static void main(String[] args)throws Exception{
        ProtocolTest t=new ProtocolTest();t.test(ISP,ACCEPTED,2);
        t=new ProtocolTest();t.second=FINAL.replace("/isp/","/whut/");t.test(WLAN,ACCEPTED,1);
        t=new ProtocolTest();t.first=FINAL.replace("/isp/","/whut/");t.test(WLAN,ACCEPTED,1);
        t=new ProtocolTest();t.isOnline=true;t.test(WLAN,ONLINE,0);
        t=new ProtocolTest();t.test("WHUT-WLAN-Guest",UNKNOWN,0);
        t=new ProtocolTest();t.test("WHUT-DORM",UNKNOWN,0);
        t=new ProtocolTest();t.test(WLAN,UNKNOWN,0);
        t=new ProtocolTest();t.token="";t.test(ISP,UNKNOWN,0);
        t=new ProtocolTest();t.check="{\"code\":2}";t.test(ISP,REJECTED,1);
        t=new ProtocolTest();t.check="{\"code\":0,\"isChangePwd\":1}";t.test(ISP,REJECTED,1);
        t=new ProtocolTest();t.login="{\"code\":1}";t.test(ISP,REJECTED,2);
        for(String bad:new String[]{"http://example.invalid/",ROUTE.replace(IP,"10.1.2.8"),ROUTE.replace(ROOT,ROOT+".example.invalid"),
          ROUTE.replace(ROOT,ROOT+":99"),ROUTE.replace(ROOT,ROOT+"@example.invalid"),"/api/r/52?userip="+IP,
          FINAL.replace("ip=","skip="),FINAL.replace("/isp/","/other/"),ROOT+"/api/r/52",OLD+"/srun_portal_pc.php?ac_id=5"}){
            t=new ProtocolTest();t.first=bad;t.test(ISP,UNKNOWN,0);
        }
        for(String bad:new String[]{FINAL.replace("52","33"),FINAL.replace(IP,"10.0.0.3"),FINAL.replace(ROOT,OLD)}){
            t=new ProtocolTest();t.second=bad;t.test(ISP,UNKNOWN,0);
        }
        String old=OLD+"/srun_portal_pc.php?ac_id=5&user_ip="+IP+"&user_mac=00-11-22-33-44-55";
        t=new ProtocolTest();t.first=old;t.test(ISP,ACCEPTED,1);
        t=new ProtocolTest();t.first=old;t.test(WLAN,UNKNOWN,0);
        System.out.println(tests+" simulated protocol cases passed.");
    }
}
