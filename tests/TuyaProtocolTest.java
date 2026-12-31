package br.com.centralresidencial;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import javax.crypto.spec.SecretKeySpec;

public final class TuyaProtocolTest {
    private static void check(boolean condition,String label){
        if(!condition)throw new AssertionError(label);
    }
    public static void main(String[] args) throws Exception {
        byte[] empty=new byte[0];
        String emptyHash="e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855";
        check(TuyaProtocol.sha256(empty).equals(emptyHash),"empty body SHA-256");
        String path="/v1.0/token?grant_type=1";
        check(TuyaProtocol.signingInput("client","","123","nonce","GET",path,empty)
            .equals("client123nonceGET\n"+emptyHash+"\n\n"+path),"token signing input");
        byte[] body="{}".getBytes(StandardCharsets.UTF_8);
        check(TuyaProtocol.signingInput("client","token","123","nonce","POST","/example",body)
            .equals("clienttoken123noncePOST\n44136fa355b3678a1146ad16f7e8649e94fb4fc21fe77e8310c060f61caaff8a\n\n/example"),"signed body");
        check(TuyaProtocol.signature(new SecretKeySpec("Jefe".getBytes(StandardCharsets.UTF_8),"HmacSHA256"),"what do ya want for nothing?")
            .equals("5BDCC146BF60754E6A042426089575C75A003F089D2739839DEC58B964EC3843"),"HMAC SHA-256 known test vector");
        check(Arrays.equals(TuyaProtocol.commandCodes(false),new String[]{"switch_1","switch_2","switch_3","switch_4","switch_5"}),"alarm scope");
        check(Arrays.equals(TuyaProtocol.commandCodes(true),new String[]{"switch_6"}),"siren scope");
        for(int i=0;i<6;i++)check(TuyaProtocol.switchIndex("switch_"+(i+1))==i,"switch index");
        check(TuyaProtocol.switchIndex("notify_2")==-1&&TuyaProtocol.switchIndex("countdown_1")==-1,"other codes excluded");
        check(TuyaProtocol.base(true).equals("https://openapi.tuyaus.com"),"west endpoint");
        System.out.println("Tuya protocol: all checks passed (no network, no credentials).");
    }
}
