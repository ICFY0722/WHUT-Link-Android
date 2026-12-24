package net.whutlink;

import android.content.*;
import android.security.keystore.*;
import android.util.Base64;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import java.security.KeyStore;
import org.json.JSONArray;

final class Vault {
    static final String ALIAS="net.whutlink.credentials.1";
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("settings",0);}
    static KeyStore store()throws Exception {
        KeyStore k=KeyStore.getInstance("AndroidKeyStore"); k.load(null); return k;
    }
    static synchronized SecretKey key(boolean make)throws Exception{
        KeyStore ks=store();
        if(ks.containsAlias(ALIAS))return (SecretKey)ks.getKey(ALIAS,null);
        if(!make)throw new IllegalStateException();
        KeyGenerator g=KeyGenerator.getInstance("AES","AndroidKeyStore");
        g.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
            .setKeySize(256).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
        return g.generateKey();
    }
    static String b64(byte[] a){return Base64.encodeToString(a,Base64.NO_WRAP);}
    static synchronized void save(Context c,String user,String pass)throws Exception {
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE,key(true));
        byte[] data=new JSONArray().put(user).put(pass).toString().getBytes("UTF-8");
        String sealed=b64(cipher.getIV())+"."+b64(cipher.doFinal(data));
        if(!prefs(c).edit().putString("sealed",sealed).remove("block"+Portal.ISP).remove("block"+Portal.WLAN).commit())
            throw new java.io.IOException();
    }
    static synchronized String[] read(Context c)throws Exception{
        String[] a=prefs(c).getString("sealed","").split("\\.");
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE,key(false),new GCMParameterSpec(128,Base64.decode(a[0],0)));
        JSONArray j=new JSONArray(new String(cipher.doFinal(Base64.decode(a[1],0)),"UTF-8"));
        return new String[]{j.getString(0),j.getString(1)};
    }
    static synchronized void forget(Context c)throws Exception{
        prefs(c).edit().clear().commit();
        store().deleteEntry(ALIAS);
    }
}
