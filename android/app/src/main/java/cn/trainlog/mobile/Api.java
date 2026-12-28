package cn.trainlog.mobile;

import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.time.LocalDate;
import java.util.*;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import javax.net.ssl.HttpsURLConnection;
import static cn.trainlog.mobile.Logbook.*;

// 一个对象对应一个服务和一个会话，切换账号后旧请求不能污染新会话。
class Api {
    static final class Error extends IOException {
        final boolean expired,missing;
        Error(String message,boolean expired){ this(message,expired,false); }
        Error(String message,boolean expired,boolean missing){
            super(message); this.expired=expired; this.missing=missing;
        }
    }
    final String server,header,token;
    Api(String address,JSONObject auth){
        server=normalize(address);
        token=str(auth,"token");
        header=str(auth,"tokenName").isEmpty()?"admin-token":str(auth,"tokenName");
        if(!header.matches("[a-zA-Z0-9_-]{1,64}") || token.contains("\n") || token.contains("\r"))
            throw new IllegalArgumentException();
    }
    static String normalize(String url){
        URI uri=URI.create(url.trim().replaceFirst("/+$","").replaceFirst("/api$",""));
        if(!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost()==null || uri.getRawUserInfo()!=null
            || uri.getRawQuery()!=null || uri.getRawFragment()!=null || !uri.getRawPath().isEmpty()
            || uri.getPort()>65535 || uri.getPort()==0) throw new IllegalArgumentException();
        return uri.toASCIIString();
    }

    Object get(String path) throws Exception { return call("GET",path,null); }
    Object call(String method,String path,JSONObject body) throws Exception {
        HttpsURLConnection c=(HttpsURLConnection)new URL(server+"/api"+path).openConnection();
        try {
            c.setConnectTimeout(7000);
            c.setReadTimeout(18000);
            c.setUseCaches(false);
            c.setInstanceFollowRedirects(false);
            c.setRequestMethod(method);
            c.setRequestProperty("Accept","application/json");
            if(!token.isEmpty()) c.setRequestProperty(header,token);
            if(!"GET".equals(method)) c.setRequestProperty("X-Request-Id",UUID.randomUUID().toString().replace("-",""));
            if(body!=null){
                byte[] payload=body.toString().getBytes(StandardCharsets.UTF_8);
                c.setRequestProperty("Content-Type","application/json; charset=utf-8");
                c.setDoOutput(true);
                c.setFixedLengthStreamingMode(payload.length);
                try(OutputStream out=c.getOutputStream()){ out.write(payload); }
            }
            int status=c.getResponseCode();
            JSONObject response;
            try(InputStream in=status>=400?c.getErrorStream():c.getInputStream()){
                response=in==null?obj():parse(read(in));
            }
            if(status<200 || status>=300 || response.optInt("code",-1)!=0){
                String msg=str(response,"message");
                boolean expired=!token.isEmpty() && (status==401 || response.optInt("code")==401
                    || (status==403 && "/auth/me".equals(path)));
                throw new Error(msg.isEmpty()?"服务返回异常（"+status+"）":msg,expired,response.optInt("code")==404);
            }
            return response.opt("data");
        } finally { c.disconnect(); }
    }

    static final class Snapshot {
        JSONObject user;
        List<JSONObject> training=new ArrayList<>(),food,plans,weekly,awards;
        void install(Logbook b){
            b.user=user; b.training=training; b.food=food; b.plans=plans; b.weekly=weekly; b.awards=awards;
        }
    }
    Snapshot load(LocalDate date) throws Exception {
        Snapshot s=new Snapshot();
        LocalDate monday=date.with(java.time.DayOfWeek.MONDAY);
        s.user=(JSONObject)get("/auth/me");
        int page=1;
        while(true){
            JSONObject result=(JSONObject)get(RECORDS+"?size=100&page="+page+"&from="+monday+"&to="+monday.plusDays(6));
            s.training.addAll(list(result.getJSONArray("items")));
            if(page++>=result.getInt("totalPages")) break;
        }
        s.food=list((JSONArray)get(FOOD+"?date="+date));
        s.plans=list((JSONArray)get(PLANS));
        s.weekly=list((JSONArray)get("/training/weeks/"+monday+"/tasks"));
        s.awards=list((JSONArray)get("/achievements"));
        return s;
    }

    // 仅持久化加密会话。恢复时必须由服务器重新确认用户身份。
    private static final String ALIAS="trainlog_session";
    private static SecretKey key() throws Exception {
        KeyStore store=KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        if(store.containsAlias(ALIAS)) return (SecretKey)store.getKey(ALIAS,null);
        KeyGenerator gen=KeyGenerator.getInstance("AES","AndroidKeyStore");
        gen.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
        return gen.generateKey();
    }
    private static String encode(byte[] bytes){ return Base64.encodeToString(bytes,Base64.NO_WRAP); }
    void remember(SharedPreferences prefs) throws Exception {
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE,key());
        JSONObject data=obj("server",server,"tokenName",header,"token",token);
        String value=encode(cipher.getIV())+"."+encode(cipher.doFinal(data.toString().getBytes(StandardCharsets.UTF_8)));
        prefs.edit().putString(ALIAS,value).apply();
    }
    static void forget(SharedPreferences prefs){ prefs.edit().remove(ALIAS).apply(); }
    static Api restore(Logbook book){
        String stored=book.local.getString(ALIAS,null);
        if(stored==null) return null;
        try{
            String[] parts=stored.split("\\.");
            Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,Base64.decode(parts[0],Base64.NO_WRAP)));
            JSONObject data=new JSONObject(new String(cipher.doFinal(Base64.decode(parts[1],Base64.NO_WRAP)),StandardCharsets.UTF_8));
            Api api=new Api(data.getString("server"),data);
            if(api.token.isEmpty()) throw new IllegalArgumentException();
            return api;
        } catch(Exception e){ forget(book.local); return null; }
    }
}
