package br.com.centralresidencial;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.UUID;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import javax.net.ssl.HttpsURLConnection;

/** Personal, authorized Tuya Cloud connection; no residence or credentials embedded. */
final class SecurityBridge {
    private static final String KEY="central_residential_tuya_v1";
    private final SharedPreferences prefs;
    SecurityBridge(Context c){prefs=c.getSharedPreferences("tuya_local",Context.MODE_PRIVATE);}
    static final class Config {
        final boolean west; final String client,secret,device;
        String accessToken=""; long tokenUntil=0;
        Config(boolean west,String client,String secret,String device){
            this.west=west;this.client=client.trim();this.secret=secret.trim();this.device=device.trim();
            if(!this.client.matches("[A-Za-z0-9_-]{8,128}")||!this.secret.matches("[!-~]{8,256}")||
                !this.device.matches("[A-Za-z0-9_-]{8,128}"))throw new IllegalArgumentException("Confira os três campos.");
        }
    }
    static final class Snapshot {
        final boolean[] on; final String[] names; final String deviceName;
        Snapshot(boolean[] on,String name){this.on=on;deviceName=name;
            names=new String[]{"switch_1","switch_2","switch_3","switch_4","switch_5","switch_6"};}
        int alarm(){int n=0;for(int i=0;i<5;i++)if(on[i])n++;return n==0?0:n==5?1:2;}
        boolean matches(boolean siren,boolean desired){if(siren)return on[5]==desired;for(int i=0;i<5;i++)if(on[i]!=desired)return false;return true;}
    }
    static final class Failure extends Exception {
        final String safe;
        Failure(String safe){super(safe);this.safe=safe;}
    }
    static String safeError(Exception e){
        return e instanceof Failure?((Failure)e).safe:"Falha de conexão ou resposta inválida";
    }
    private SecretKey key() throws Exception {
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
        if(!ks.containsAlias(KEY)){
            KeyGenerator generator=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
            generator.init(new KeyGenParameterSpec.Builder(KEY,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
            generator.generateKey();
        }
        return (SecretKey)ks.getKey(KEY,null);
    }
    void save(Config c) throws Exception {
        JSONObject json=new JSONObject();json.put("west",c.west);json.put("client",c.client);json.put("secret",c.secret);json.put("device",c.device);
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,key());
        byte[] encrypted=cipher.doFinal(json.toString().getBytes(StandardCharsets.UTF_8));
        if(!prefs.edit().putString("iv",Base64.encodeToString(cipher.getIV(),Base64.NO_WRAP))
            .putString("data",Base64.encodeToString(encrypted,Base64.NO_WRAP)).commit())throw new IllegalStateException();
    }
    Config load() throws Exception {
        String data=prefs.getString("data",null);if(data==null)return null;
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,Base64.decode(prefs.getString("iv",""),Base64.NO_WRAP)));
        JSONObject json=new JSONObject(new String(cipher.doFinal(Base64.decode(data,Base64.NO_WRAP)),StandardCharsets.UTF_8));
        return new Config(json.getBoolean("west"),json.getString("client"),json.getString("secret"),json.getString("device"));
    }
    void clear(){
        prefs.edit().clear().commit();
        try{KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);ks.deleteEntry(KEY);}catch(Exception ignored){}
    }
    private static JSONObject request(Config c,String method,String path,JSONObject payload,boolean tokenRequest) throws Exception {
        byte[] body=payload==null?new byte[0]:payload.toString().getBytes(StandardCharsets.UTF_8);
        String t=Long.toString(System.currentTimeMillis()),nonce=UUID.randomUUID().toString();
        String token=tokenRequest?"":c.accessToken;
        String input=TuyaProtocol.signingInput(c.client,token,t,nonce,method,path,body);
        String sign=TuyaProtocol.signature(new SecretKeySpec(c.secret.getBytes(StandardCharsets.UTF_8),"HmacSHA256"),input);
        HttpsURLConnection connection=(HttpsURLConnection)new URL(TuyaProtocol.base(c.west)+path).openConnection();
        connection.setInstanceFollowRedirects(false);connection.setUseCaches(false);connection.setConnectTimeout(7000);connection.setReadTimeout(7000);
        connection.setRequestMethod(method);
        connection.setRequestProperty("client_id",c.client);connection.setRequestProperty("t",t);
        connection.setRequestProperty("nonce",nonce);connection.setRequestProperty("sign_method","HMAC-SHA256");
        connection.setRequestProperty("sign",sign);connection.setRequestProperty("Accept","application/json");
        if(!tokenRequest)connection.setRequestProperty("access_token",token);
        try{
            if(payload!=null){connection.setDoOutput(true);connection.setRequestProperty("Content-Type","application/json");
                connection.setFixedLengthStreamingMode(body.length);
                try(java.io.OutputStream out=connection.getOutputStream()){out.write(body);}}
            int status=connection.getResponseCode();
            if(status!=200)throw new Failure("Tuya HTTP "+status);
            try(InputStream in=connection.getInputStream();java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream()){
                byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1){
                    if(out.size()+n>1024*1024)throw new Failure("Resposta extensa");out.write(b,0,n);
                }
                JSONObject j=new JSONObject(out.toString("UTF-8"));
                if(!Boolean.TRUE.equals(j.opt("success"))){
                    if(!tokenRequest){c.accessToken="";c.tokenUntil=0;}
                    throw new Failure("API Tuya recusou (código "+j.optInt("code",0)+")");
                }
                return j;
            }
        }finally{connection.disconnect();}
    }
    private static void authorize(Config c) throws Exception {
        if(!c.accessToken.isEmpty()&&SystemClock.elapsedRealtime()<c.tokenUntil)return;
        JSONObject result=request(c,"GET","/v1.0/token?grant_type=1",null,true).getJSONObject("result");
        String token=result.getString("access_token");
        long seconds=result.getLong("expire_time");
        if(!token.matches("[!-~]{8,512}")||seconds<=30||seconds>86400)throw new Failure("Token inválido");
        c.accessToken=token;c.tokenUntil=SystemClock.elapsedRealtime()+(seconds-30)*1000L;
    }
    private static String devicePath(Config c){return "/v1.0/iot-03/devices/"+c.device;}
    static Snapshot read(Config c) throws Exception {
        authorize(c);
        JSONObject info=request(c,"GET","/v1.1/iot-03/devices/"+c.device,null,false).getJSONObject("result");
        // Both direct and nested result objects occur in the documented response.
        if(info.optJSONObject("result")!=null)info=info.getJSONObject("result");
        if(!c.device.equals(info.optString("id"))||!Boolean.TRUE.equals(info.opt("online")))
            throw new Failure("Dispositivo não confirmado on-line");
        String name=info.optString("name","Dispositivo Tuya");
        JSONArray data=request(c,"GET",devicePath(c)+"/status",null,false).getJSONArray("result");
        boolean[] values=new boolean[6],seen=new boolean[6];
        for(int i=0;i<data.length();i++){
            JSONObject item=data.getJSONObject(i);
            int index=TuyaProtocol.switchIndex(item.optString("code"));
            if(index<0)continue;
            Object value=item.opt("value");
            if(seen[index]||!(value instanceof Boolean))throw new Failure("Estado dos canais inválido");
            values[index]=(Boolean)value;seen[index]=true;
        }
        for(boolean found:seen)if(!found)throw new Failure("Os seis canais não foram identificados");
        return new Snapshot(values,name);
    }
    static Snapshot command(Config c,boolean siren,boolean desired) throws Exception {
        // A fresh, online, complete read is mandatory before any write.
        Snapshot before=read(c);
        if(before.matches(siren,desired))return before;
        JSONArray items=new JSONArray();
        for(String code:TuyaProtocol.commandCodes(siren)){
            JSONObject item=new JSONObject();item.put("code",code);item.put("value",desired);items.put(item);
        }
        JSONObject body=new JSONObject();body.put("commands",items);
        authorize(c);
        JSONObject response=request(c,"POST",devicePath(c)+"/commands",body,false);
        if(!Boolean.TRUE.equals(response.opt("result")))throw new Failure("Comando não confirmado pela Tuya");
        // Only readbacks; POST is never retried automatically, including after timeouts.
        Thread.sleep(1200);
        Snapshot after=read(c);
        if(!after.matches(siren,desired)){Thread.sleep(2000);after=read(c);}
        // Confirm independent outputs were not changed (including by external automation).
        if(siren){for(int i=0;i<5;i++)if(before.on[i]!=after.on[i])throw new Failure("Setor mudou durante SOS");}
        else if(before.on[5]!=after.on[5])throw new Failure("Sirene mudou durante comando geral");
        return after;
    }
}
