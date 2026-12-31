package br.com.centralresidencial;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.InputStream;
import java.net.URL;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.HashSet;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.net.ssl.HttpsURLConnection;

/** Authorized Home Assistant/Tuya connection. Never embeds a residence ID or credential. */
final class SecurityBridge {
    private static final String KEY="central_residential_ha_v1";
    private final SharedPreferences prefs;
    SecurityBridge(Context c){prefs=c.getSharedPreferences("security_local",Context.MODE_PRIVATE);}
    static final class Config {
        final String base, token; final String[] entities;
        Config(String base,String token,String[] entities) throws Exception {
            URI uri=new URI(base.trim());
            if(!"https".equalsIgnoreCase(uri.getScheme())||uri.getHost()==null||uri.getUserInfo()!=null||uri.getQuery()!=null||uri.getFragment()!=null||
                !(uri.getPath().isEmpty()||"/".equals(uri.getPath()))) throw new IllegalArgumentException("Informe somente a origem HTTPS do Home Assistant.");
            this.base=uri.toASCIIString().replaceFirst("/$","");
            this.token=token.trim();
            if(this.token.isEmpty()||this.token.matches(".*\\s.*"))throw new IllegalArgumentException("Token inválido.");
            if(entities.length!=6)throw new IllegalArgumentException("São necessários cinco setores e uma sirene.");
            this.entities=entities.clone(); HashSet<String> unique=new HashSet<>();
            for(int i=0;i<6;i++){
                this.entities[i]=this.entities[i].trim();
                if(!this.entities[i].matches("switch\\.[a-z0-9_]+")||!unique.add(this.entities[i]))throw new IllegalArgumentException("Use seis entidades switch distintas.");
            }
        }
    }
    static final class Snapshot {
        final boolean[] on; final String[] names;
        Snapshot(boolean[] on,String[] names){this.on=on;this.names=names;}
        int alarm(){int n=0;for(int i=0;i<5;i++)if(on[i])n++;return n==0?0:n==5?1:2;}
        boolean matches(boolean siren,boolean desired){if(siren)return on[5]==desired;for(int i=0;i<5;i++)if(on[i]!=desired)return false;return true;}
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
        JSONObject json=new JSONObject();json.put("base",c.base);json.put("token",c.token);
        JSONArray ids=new JSONArray();for(String id:c.entities)ids.put(id);json.put("entities",ids);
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
        JSONArray ids=json.getJSONArray("entities");String[] entities=new String[ids.length()];for(int i=0;i<ids.length();i++)entities[i]=ids.getString(i);
        return new Config(json.getString("base"),json.getString("token"),entities);
    }
    void clear(){prefs.edit().clear().apply();}
    private static String request(Config c,String path,JSONObject payload) throws Exception {
        HttpsURLConnection connection=(HttpsURLConnection)new URL(c.base+path).openConnection();
        connection.setInstanceFollowRedirects(false);connection.setConnectTimeout(5000);connection.setReadTimeout(5000);
        connection.setRequestProperty("Authorization","Bearer "+c.token);connection.setRequestProperty("Accept","application/json");
        try{
            if(payload!=null){connection.setRequestMethod("POST");connection.setDoOutput(true);connection.setRequestProperty("Content-Type","application/json");
                try(java.io.OutputStream out=connection.getOutputStream()){out.write(payload.toString().getBytes(StandardCharsets.UTF_8));}}
            if(connection.getResponseCode()!=200)throw new java.io.IOException("Resposta indisponível");
            try(InputStream input=connection.getInputStream();java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream()){
                byte[] b=new byte[4096];int n;while((n=input.read(b))!=-1){if(out.size()+n>1024*1024)throw new java.io.IOException("Resposta extensa");out.write(b,0,n);}return out.toString("UTF-8");
            }
        }finally{connection.disconnect();}
    }
    static Snapshot read(Config c) throws Exception {
        boolean[] states=new boolean[6];String[] names=new String[6];
        for(int i=0;i<6;i++){
            JSONObject j=new JSONObject(request(c,"/api/states/"+c.entities[i],null));
            if(!c.entities[i].equals(j.optString("entity_id")))throw new IllegalStateException();
            String state=j.getString("state");if(!state.equals("on")&&!state.equals("off"))throw new IllegalStateException();
            states[i]=state.equals("on");names[i]=j.getJSONObject("attributes").optString("friendly_name",c.entities[i]);
        }
        return new Snapshot(states,names);
    }
    static Snapshot command(Config c,boolean siren,boolean desired) throws Exception {
        Snapshot before=read(c); // fail closed if even one mapped channel is unavailable
        if(before.matches(siren,desired))return before;
        JSONArray ids=new JSONArray();if(siren)ids.put(c.entities[5]);else for(int i=0;i<5;i++)ids.put(c.entities[i]);
        JSONObject body=new JSONObject();body.put("entity_id",ids);
        request(c,"/api/services/switch/"+(desired?"turn_on":"turn_off"),body);
        // Readback only (no automatic command retry).
        Snapshot after=read(c);
        if(!after.matches(siren,desired)){Thread.sleep(1500);after=read(c);}
        return after;
    }
}
