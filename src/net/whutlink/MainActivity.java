package net.whutlink;

import android.app.*;
import android.content.*;
import android.content.res.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.provider.Settings;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;

public final class MainActivity extends Activity {
    static final int INK=0xff102f2b, MUTED=0xff526962, FOREST=0xff074e42, ACCENT=0xff096e57,
        BG=0xfff2f6f4, PAPER=0xffffffff, LIME=0xffc1f69a;
    LinearLayout root;
    TextView title,detail,network,account,isp,wlan,info;
    Button act,retry;
    SharedPreferences pref;
    final Handler handler=new Handler(Looper.getMainLooper());
    int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    GradientDrawable bg(int color,int r){
        GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(r));return g;
    }
    <T extends View>T add(LinearLayout l,T v,int top){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(top);l.addView(v,p);return v;
    }
    LinearLayout col(int pad){
        LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);l.setPadding(dp(pad),dp(pad),dp(pad),dp(pad));return l;
    }
    TextView text(LinearLayout l,String s,int size,int color,boolean bold,int top){
        TextView v=new TextView(this);v.setText(s);v.setTextColor(color);v.setTextSize(size);
        v.setLineSpacing(dp(2),1);v.setIncludeFontPadding(false);
        if(bold)v.setTypeface(Typeface.DEFAULT_BOLD);
        return add(l,v,top);
    }
    Button button(LinearLayout l,String label,int fill,int fg,int top,View.OnClickListener listener){
        Button b=new Button(this);b.setText(label);b.setTextSize(16);b.setTextColor(fg);b.setAllCaps(false);
        b.setTypeface(Typeface.DEFAULT_BOLD);b.setMinHeight(dp(52));b.setMinimumHeight(dp(52));b.setStateListAnimator(null);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x24000000),bg(fill,16),null));
        b.setPadding(dp(12),dp(10),dp(12),dp(10));b.setOnClickListener(listener);return add(l,b,top);
    }
    TextView row(LinearLayout box,String label,int icon,Runnable action){
        LinearLayout line=add(box,col(0),0);line.setOrientation(LinearLayout.HORIZONTAL);
        line.setGravity(Gravity.CENTER_VERTICAL);line.setPadding(dp(16),dp(15),dp(14),dp(15));
        line.setBackground(new RippleDrawable(ColorStateList.valueOf(0x12074e42),bg(PAPER,16),null));
        line.setOnClickListener(v->action.run());
        ImageView mark=new ImageView(this); mark.setImageResource(icon); mark.setColorFilter(ACCENT);
        mark.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        line.addView(mark,dp(24),dp(24));
        LinearLayout words=col(0);words.setPadding(dp(13),0,dp(8),0);
        line.addView(words,new LinearLayout.LayoutParams(0,-2,1));
        text(words,label,16,INK,true,0);
        TextView sub=text(words,"",13,MUTED,false,4);
        TextView go=new TextView(this);go.setText("›");go.setTextSize(25);go.setTextColor(MUTED);line.addView(go);
        return sub;
    }
    void line(LinearLayout l){View v=new View(this);v.setBackgroundColor(0xffe6eeea);l.addView(v,-1,dp(1));}
    public void onCreate(Bundle b){
        super.onCreate(b);pref=Vault.prefs(this);
        ScrollView outer=new ScrollView(this);outer.setBackgroundColor(BG);outer.setFillViewport(true);
        outer.setOnApplyWindowInsetsListener((v,i)->{
            v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i;
        });
        root=col(20);outer.addView(root,-1,-2);setContentView(outer);
        text(root,"校园网助手",27,INK,true,3);
        LinearLayout hero=add(root,col(21),20);hero.setBackground(bg(FOREST,24));
        network=text(hero,"WHUT",14,LIME,true,0);
        title=text(hero,"",24,PAPER,true,18);
        detail=text(hero,"",14,0xffd1e7df,false,7);
        act=button(hero,"",LIME,INK,21,v->primary());
        retry=button(hero,"重新检测",0xff1a6456,PAPER,9,v->again());
        text(root,"账号与网络",17,INK,true,24);
        LinearLayout box=add(root,col(0),11);box.setBackground(bg(PAPER,18));
        account=row(box,"校园网账号",R.drawable.person,this::edit);
        line(box);isp=row(box,Portal.ISP,R.drawable.signal,()->trust(Portal.ISP));
        line(box);wlan=row(box,Portal.WLAN,R.drawable.signal,()->trust(Portal.WLAN));
        info=text(root,"",13,MUTED,false,15);
        button(root,"使用说明与隐私",BG,ACCENT,3,v->help());
        render();
    }
    final Runnable update=new Runnable(){public void run(){render();handler.postDelayed(this,2000);}};
    protected void onResume(){super.onResume();update.run();}
    protected void onPause(){handler.removeCallbacks(update);super.onPause();}
    void render(){
        Wifi w=Wifi.now(this);boolean has=pref.contains("sealed"),on=Monitor.instance!=null;
        String t="准备连接",d="两个校园网共用一套登录信息",a="设置校园网账号";
        network.setText(w!=null&&Portal.campus(w.ssid)?"●  "+w.ssid:"WHUT   /   武汉理工大学");
        account.setText(has?"已加密保存 · 点此修改或删除":"未设置 · 两个网络共用");
        isp.setText("宿舍运营商网络 · "+status(Portal.ISP));wlan.setText("教学办公区 · "+status(Portal.WLAN));
        if(on){t=Monitor.title;d=Monitor.detail;a="关闭自动登录";}
        else if(has){
            t="自动登录已关闭";d="开启后将检查已信任的校园网";a="开启自动登录";
            if(!Wifi.permission(this)){t="识别校园 Wi-Fi";d="需要精确位置权限来读取 Wi-Fi 名称";a="允许识别网络";}
            else if(!Wifi.location(this)){t="请打开系统定位";d="Android 需要开启定位才能识别 Wi-Fi";a="打开定位设置";}
            else if(w!=null&&Portal.campus(w.ssid)&&!w.trusted(this)){t="请确认当前网络";d="仅在确认身处校园时信任此接入点";a="确认 "+w.ssid;}
            else if(!hasTrust()){t="等待校园网";d="可先开启检测，连上校园 Wi-Fi 后需确认接入点";a="开启自动登录";}
        }
        title.setText(t);detail.setText(d);act.setText(a);retry.setVisibility(on?View.VISIBLE:View.GONE);
        info.setText(on?"仅在已信任的接入点登录。遇到验证码或认证失败会暂停，请在系统登录页处理。":
            "首次使用时，请分别连接两个 Wi-Fi 并确认接入点。校园认证页使用 HTTP，传输有被窃听的风险。");
    }
    String status(String s){
        int n=pref.getStringSet("aps"+s,Collections.emptySet()).size();
        return pref.getBoolean("roam"+s,false)?"允许漫游":n==0?"待确认":"已信任 "+n+" 个接入点";
    }
    boolean hasTrust(){
        for(String s:new String[]{Portal.ISP,Portal.WLAN})
            if(pref.getBoolean("roam"+s,false)||!pref.getStringSet("aps"+s,Collections.emptySet()).isEmpty())return true;
        return false;
    }
    void say(String msg){Toast.makeText(this,msg,Toast.LENGTH_LONG).show();}
    void stop(){Monitor m=Monitor.instance;if(m!=null)m.end();}
    void permission(){
        new AlertDialog.Builder(this).setTitle("识别校园 Wi-Fi")
          .setMessage("请允许「使用应用时」的精确位置权限。Android 以此控制 Wi-Fi 名称和接入点的读取。助手不读取 GPS 坐标。开启自动登录时将显示常驻通知。")
          .setPositiveButton("继续",(d,i)->{
            if(Build.VERSION.SDK_INT>=33)requestPermissions(new String[]{"android.permission.ACCESS_COARSE_LOCATION","android.permission.ACCESS_FINE_LOCATION","android.permission.POST_NOTIFICATIONS"},1);
            else requestPermissions(new String[]{"android.permission.ACCESS_COARSE_LOCATION","android.permission.ACCESS_FINE_LOCATION"},1);
          }).setNegativeButton("取消",null).show();
    }
    public void onRequestPermissionsResult(int a,String[] b,int[] c){
        super.onRequestPermissionsResult(a,b,c);
        if(!Wifi.permission(this))new AlertDialog.Builder(this).setTitle("未获得精确位置权限")
          .setMessage("可在应用权限中打开精确位置。").setPositiveButton("应用设置",(d,i)->startActivity(
              new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.parse("package:"+getPackageName()))))
          .setNegativeButton("取消",null).show();
        render();
    }
    void primary(){
        if(Monitor.instance!=null){stop();handler.postDelayed(this::render,250);return;}
        if(!pref.contains("sealed")){edit();return;}
        if(!Wifi.permission(this)){permission();return;}
        if(!Wifi.location(this)){startActivity(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS));return;}
        Wifi w=Wifi.now(this);
        if(w!=null&&Portal.campus(w.ssid)&&!w.trusted(this)){trust(w.ssid);return;}
        try{startForegroundService(new Intent(this,Monitor.class));handler.postDelayed(this::render,300);}
        catch(Exception ex){say("启动失败，请检查精确位置权限和系统定位");}
    }
    void again(){
        Monitor m=Monitor.instance;if(m==null)return;
        if(m.busy.get()){say("正在检测，请稍候");return;}
        if(!Wifi.permission(this)){permission();return;}
        if(!Wifi.location(this)){startActivity(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS));return;}
        Wifi w=Wifi.now(this);
        if(w!=null&&Portal.campus(w.ssid)&&!w.trusted(this)){trust(w.ssid);return;}
        if(w!=null&&pref.getBoolean("block"+w.ssid,false)){
            new AlertDialog.Builder(this).setTitle("恢复自动登录？").setMessage("请先确认密码正确并完成必要的网页操作。若仍未联网，将再次提交一次登录。")
                .setNegativeButton("取消",null).setPositiveButton("确认重试",(d,i)->m.retry()).show();
        }else{m.retry();say("已开始检查");}
    }
    void trust(String s){
        Wifi w=Wifi.now(this);
        boolean here=w!=null&&s.equals(w.ssid);
        AlertDialog.Builder dlg=new AlertDialog.Builder(this).setTitle(s);
        LinearLayout box=col(22);
        text(box,here?"当前接入点  "+w.ap:"请连接 "+s+" 后再确认接入点。",15,INK,true,0);
        text(box,"门户使用 HTTP，密码传输可能被窃听。Wi-Fi 名称、接入点地址和内网 IP 都可能被冒充。仅在可信校园环境使用。",14,MUTED,false,12);
        CheckBox roam=add(box,new CheckBox(this),14);roam.setText("信任此网络下的全部接入点");roam.setChecked(pref.getBoolean("roam"+s,false));
        roam.setVisibility(here?View.VISIBLE:View.GONE);
        if(here)text(box,"勾选后可跨楼栋漫游，也会增加同名热点风险。默认仅信任当前接入点。",13,MUTED,false,6);
        ScrollView sv=new ScrollView(this);sv.addView(box);
        dlg.setView(sv).setNegativeButton("取消",null);
        if(here)dlg.setPositiveButton("接受风险并信任",(d,i)->{
            if(!w.same(this)){say("网络已变化，请重新确认");return;}
            Set<String> aps=new HashSet<>(pref.getStringSet("aps"+s,Collections.emptySet()));aps.add(w.ap);
            pref.edit().putStringSet("aps"+s,aps).putBoolean("roam"+s,roam.isChecked()).apply();
            if(Monitor.instance!=null)Monitor.instance.plan(100);render();
        });
        else dlg.setPositiveButton("连接网络",(d,i)->{
            if(!Wifi.permission(this))permission();else startActivity(new Intent(Settings.ACTION_WIFI_SETTINGS));
        });
        if(pref.contains("aps"+s))dlg.setNeutralButton("撤销信任",(d,i)->{
            pref.edit().remove("aps"+s).remove("roam"+s).apply();render();
        });
        dlg.show();
    }
    void edit(){
        LinearLayout box=col(22);
        text(box,"校园卡卡号",14,INK,true,0);
        EditText u=add(box,new EditText(this),5);u.setSingleLine(true);u.setHint("填写本人账号");
        text(box,"统一身份认证密码",14,INK,true,14);
        EditText p=add(box,new EditText(this),5);p.setHint("填写密码");p.setSingleLine(true);
        p.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
        for(EditText field:new EditText[]{u,p}){
            field.setSaveEnabled(false);field.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
            field.setMinHeight(dp(48));
        }
        if(pref.contains("sealed"))try{u.setText(Vault.read(this)[0]);}catch(Exception ignored){}
        text(box,"仅在本机加密保存。修改后请重新开启自动登录。",13,MUTED,false,13);
        ScrollView sv=new ScrollView(this);sv.addView(box);
        AlertDialog.Builder b=new AlertDialog.Builder(this).setTitle("校园网账号").setView(sv)
            .setPositiveButton("保存",null).setNegativeButton("取消",null);
        if(pref.contains("sealed"))b.setNeutralButton("删除",(d,i)->new AlertDialog.Builder(this).setTitle("清除账号和所有信任记录？")
           .setNegativeButton("取消",null).setPositiveButton("清除",(d2,j)->{
             stop();try{Vault.forget(this);}catch(Exception e){say("请在系统设置中清除应用数据");}render();
           }).show());
        AlertDialog dialog=b.create();dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);dialog.show();
        dialog.getButton(-1).setOnClickListener(v->{
            String user=u.getText().toString().trim(),pw=p.getText().toString();
            if(user.isEmpty()||user.length()>128){u.setError("请填写有效账号");return;}
            if(pw.isEmpty()||pw.length()>512){p.setError("请填写有效密码");return;}
            stop();
            try{Vault.save(this,user,pw);p.setText("");dialog.dismiss();render();}
            catch(Exception e){say("加密保存失败，请检查手机密钥库或清除应用数据后重试");}
        });
    }
    void help(){
        new AlertDialog.Builder(this).setTitle("校园网助手 · 测试版")
           .setMessage("武汉理工大学非官方工具，仅供本人账号使用。\n\n1. 保存账号，允许精确位置并打开系统定位。\n2. 连上校园 Wi-Fi，确认接入点并开启自动登录。换到另一种网络时，请点对应网络确认。\n3. 允许常驻通知和后台运行。重启手机或被系统终止后需要重新开启。\n\n助手在已信任的 Wi-Fi 上向 Microsoft Connect Test 查询网络状态，不附带账号。仅向已识别的校内 HTTP 门户提交凭据。传输没有加密，无法防止假热点或窃听。\n\n若提示未确认登录页，请使用学校网页。不会绕过验证码、替你办理宽带或反复重拨。可在校园网账号里删除全部配置。")
           .setPositiveButton("知道了",null).setNegativeButton("Wi-Fi 设置",(d,i)->startActivity(new Intent(Settings.ACTION_WIFI_SETTINGS))).show();
    }
}
