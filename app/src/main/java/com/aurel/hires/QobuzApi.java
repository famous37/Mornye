package com.aurel.hires;

import org.json.JSONObject;
import java.net.URL;
import java.net.URLEncoder;
import java.net.HttpURLConnection;
import java.nio.charset.StandardCharsets;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.ByteArrayOutputStream;
import java.security.MessageDigest;
import java.util.Iterator;

/** Qobuz 0.2 API interoperability. Undocumented endpoints may change or be denied. */
final class QobuzApi {
    private static final String BASE="https://www.qobuz.com/api.json/0.2/";
    private final SecureStore store;
    QobuzApi(SecureStore store) {this.store=store;}

    private String encode(String s) throws Exception {return URLEncoder.encode(s,"UTF-8");}
    private String query(JSONObject data) throws Exception {
        StringBuilder b=new StringBuilder();
        Iterator<String> keys=data.keys();
        while(keys.hasNext()) {
            String k=keys.next(); if(b.length()>0)b.append('&');
            b.append(encode(k)).append('=').append(encode(data.optString(k)));
        }
        return b.toString();
    }
    private JSONObject request(String endpoint, JSONObject data, boolean post, String appId, String token) throws Exception {
        if(!endpoint.matches("[a-zA-Z]+/[a-zA-Z]+")) throw new IllegalArgumentException("Invalid API endpoint");
        if(appId.isEmpty()) throw new IllegalArgumentException("App ID is required");
        String payload=query(data);
        URL url=new URL(BASE+endpoint+(post?"":(payload.isEmpty()?"":"?"+payload)));
        HttpURLConnection c=(HttpURLConnection)url.openConnection();
        c.setConnectTimeout(12000); c.setReadTimeout(18000); c.setInstanceFollowRedirects(false);
        c.setRequestProperty("Accept","application/json");
        c.setRequestProperty("X-App-Id",appId);
        c.setRequestProperty("User-Agent","AurelHiRes/0.1 Android");
        if(!token.isEmpty())c.setRequestProperty("X-User-Auth-Token",token);
        if(post) {
            c.setRequestMethod("POST"); c.setDoOutput(true);
            c.setRequestProperty("Content-Type","application/x-www-form-urlencoded; charset=UTF-8");
            try(OutputStream out=c.getOutputStream()) {out.write(payload.getBytes(StandardCharsets.UTF_8));}
        }
        try {
            int code=c.getResponseCode();
            InputStream in=code<400?c.getInputStream():c.getErrorStream();
            ByteArrayOutputStream out=new ByteArrayOutputStream();
            if(in!=null) try(InputStream input=in) {
                byte[] buf=new byte[8192];int n;
                while((n=input.read(buf))>=0) { if(out.size()+n>5_000_000)throw new Exception("Response too large"); out.write(buf,0,n); }
            }
            String text=out.toString("UTF-8");
            JSONObject body=text.isEmpty()?new JSONObject():new JSONObject(text);
            if(code>=400)throw new Exception("Qobuz HTTP "+code+": "+body.optString("message","Request rejected"));
            return body;
        } finally {c.disconnect();}
    }
    JSONObject get(String endpoint, JSONObject params) throws Exception {return request(endpoint,params,false,store.get("appId"),store.get("token"));}
    JSONObject post(String endpoint, JSONObject params) throws Exception {return request(endpoint,params,true,store.get("appId"),store.get("token"));}
    JSONObject verifyToken(String appId,String token) throws Exception {
        if(!appId.matches("\\d{3,15}")||token.trim().isEmpty())throw new Exception("Enter a valid App ID and token");
        try {return request("user/login",new JSONObject().put("extra","partner"),true,appId,token);}
        catch(Exception e) {
            // Some Qobuz integrations do not support the POST profile method.
            JSONObject data=request("favorite/getUserFavorites",new JSONObject().put("type","albums").put("limit",1),false,appId,token);
            return new JSONObject().put("validated",true).put("profile_unavailable",true).put("favorites",data);
        }
    }
    JSONObject passwordLogin(String appId,String email,String password) throws Exception {
        if(!appId.matches("\\d{3,15}")||!email.contains("@")||password.isEmpty())throw new Exception("Enter email, password and a valid App ID");
        JSONObject params=new JSONObject().put("email",email).put("password",password);
        // Qobuz may reject direct credential sign-in and require its browser captcha/OAuth flow.
        return request("user/login",params,true,appId,"");
    }
    private String md5(String v) throws Exception {
        byte[] raw=MessageDigest.getInstance("MD5").digest(v.getBytes(StandardCharsets.UTF_8));
        StringBuilder b=new StringBuilder();for(byte item:raw)b.append(String.format(java.util.Locale.US,"%02x",item&0xff));
        return b.toString();
    }
    JSONObject streamInfo(String trackId,int format) throws Exception {
        String secret=store.get("appSecret");
        if(secret.isEmpty())throw new Exception("App Secret required for signed streaming requests");
        if(!trackId.matches("[0-9]+"))throw new Exception("Invalid track ID");
        long ts=System.currentTimeMillis()/1000L;
        JSONObject args=new JSONObject().put("format_id",format).put("intent","stream")
            .put("track_id",trackId).put("request_ts",ts);
        // Legacy direct-file API signature; streaming quality depends on subscription rights.
        String old="trackgetFileUrlformat_id"+format+"intentstreamtrack_id"+trackId+ts+secret;
        args.put("request_sig",md5(old));
        try {
            JSONObject info=get("track/getFileUrl",args);
            if(info.optString("url").startsWith("https://"))return info;
        } catch(Exception ignored) { /* Try current API, which may return protected segments */ }
        String current="fileUrlformat_id"+format+"intentstreamtrack_id"+trackId+ts+secret;
        args.put("request_sig",md5(current));
        JSONObject info=get("file/url",args);
        if(info.optString("url").startsWith("https://"))return info;
        if(info.has("url_template")||info.has("key_id"))
            throw new Exception("This track uses Qobuz segmented/protected streaming; a licensed decoder integration is needed. No direct playable URL was supplied.");
        throw new Exception("Qobuz did not return a playable audio URL");
    }
}
