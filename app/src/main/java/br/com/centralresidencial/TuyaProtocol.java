package br.com.centralresidencial;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Locale;
import javax.crypto.Mac;
import javax.crypto.SecretKey;

/** Pure Java request signing and command scope, independent of Android and customer data. */
final class TuyaProtocol {
    private TuyaProtocol(){}
    static String base(boolean west){return west?"https://openapi.tuyaus.com":"https://openapi-ueaz.tuyaus.com";}
    static String sha256(byte[] bytes) throws Exception {return hex(MessageDigest.getInstance("SHA-256").digest(bytes));}
    static String hex(byte[] bytes){
        StringBuilder b=new StringBuilder(bytes.length*2);
        for(byte v:bytes)b.append(String.format(Locale.ROOT,"%02x",v&255));
        return b.toString();
    }
    static String signingInput(String client,String token,String time,String nonce,String method,String path,byte[] body) throws Exception{
        return client+token+time+nonce+method+"\n"+sha256(body)+"\n\n"+path;
    }
    static String signature(SecretKey key,String input) throws Exception{
        Mac mac=Mac.getInstance("HmacSHA256");mac.init(key);
        return hex(mac.doFinal(input.getBytes(StandardCharsets.UTF_8))).toUpperCase(Locale.ROOT);
    }
    static String[] commandCodes(boolean siren){
        if(siren)return new String[]{"switch_6"};
        return new String[]{"switch_1","switch_2","switch_3","switch_4","switch_5"};
    }
    static int switchIndex(String code){
        for(int i=0;i<6;i++)if(code.equals("switch_"+(i+1)))return i;
        return -1;
    }
}
