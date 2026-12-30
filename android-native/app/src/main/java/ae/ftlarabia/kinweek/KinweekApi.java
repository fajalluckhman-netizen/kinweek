package ae.ftlarabia.kinweek;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;

/** Authenticated Supabase HTTP API. No database credentials or service role key. */
final class KinweekApi {
    static final String URL="https://dezvojxetozlijprhmia.supabase.co";
    static final String KEY="sb_publishable_p9GdIEMYcTiOYfR77PNokA_DxTCX3SE";
    private final SharedPreferences prefs;
    private String token="", refresh="", userId="";
    private long expiresAt;
    static class ApiException extends Exception {
        final int status;
        ApiException(int status,String message){super(message);this.status=status;}
    }
    KinweekApi(Context ctx) {prefs=ctx.getSharedPreferences("encrypted_session_v2",Context.MODE_PRIVATE);}
    synchronized String userId(){return userId;}
    synchronized boolean hasSession(){return !refresh.isEmpty()&&!userId.isEmpty();}
    private static String enc(String s){try{return URLEncoder.encode(s,"UTF-8");}catch(Exception e){throw new IllegalArgumentException(e);}}
    static String q(String key,String value){return enc(key)+"="+enc(value);}
    static JSONObject obj(Object... pairs){JSONObject o=new JSONObject();try{for(int i=0;i<pairs.length;i+=2)o.put(String.valueOf(pairs[i]),pairs[i+1]);}catch(Exception e){throw new IllegalArgumentException(e);}return o;}
    private String request(String method,String path,JSONObject body,String access,String prefer) throws Exception {
        HttpURLConnection c=(HttpURLConnection)new java.net.URL(URL+path).openConnection();
        c.setRequestMethod(method);c.setConnectTimeout(15000);c.setReadTimeout(20000);c.setInstanceFollowRedirects(false);
        c.setRequestProperty("apikey",KEY);c.setRequestProperty("Accept","application/json");
        if(access!=null&&!access.isEmpty())c.setRequestProperty("Authorization","Bearer "+access);
        if(prefer!=null)c.setRequestProperty("Prefer",prefer);
        try{
            if(body!=null){c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");try(OutputStream stream=c.getOutputStream()){stream.write(body.toString().getBytes(StandardCharsets.UTF_8));}}
            int code=c.getResponseCode();InputStream input=(code>=200&&code<300)?c.getInputStream():c.getErrorStream();
            String raw="";if(input!=null){try(InputStream in=input;ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){out.write(b,0,n);if(out.size()>12_000_000)throw new IOException("Response too large");}raw=out.toString("UTF-8");}}
            if(code<200||code>=300){String msg="Request failed ("+code+")";try{JSONObject error=new JSONObject(raw);msg=error.optString("msg",error.optString("message",error.optString("error_description",msg)));}catch(Exception ignored){}throw new ApiException(code,msg);}
            return raw;
        } finally {c.disconnect();}
    }
    synchronized boolean login(String email,String password,boolean signup) throws Exception {
        String path=signup?"/auth/v1/signup":"/auth/v1/token?grant_type=password";
        JSONObject response=new JSONObject(request("POST",path,obj("email",email,"password",password),null,null));
        if(!response.has("access_token"))return false;
        adopt(response);return true;
    }
    private void adopt(JSONObject response)throws Exception {
        token=response.getString("access_token");refresh=response.getString("refresh_token");JSONObject user=response.optJSONObject("user");
        if(user!=null)userId=user.getString("id");
        expiresAt=response.optLong("expires_at",System.currentTimeMillis()/1000+response.optLong("expires_in",3600));
        if(userId.isEmpty())throw new IOException("Missing account identity");
        saveSession();
    }
    synchronized void restore() throws Exception {
        try{
            String saved=prefs.getString("session",null);if(saved==null)return;
            byte[] all=Base64.decode(saved,Base64.NO_WRAP);
            if(all.length<13)throw new IOException("Invalid saved session");
            byte[] iv=java.util.Arrays.copyOfRange(all,0,12),cipher=java.util.Arrays.copyOfRange(all,12,all.length);
            Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,iv));
            JSONObject data=new JSONObject(new String(c.doFinal(cipher),StandardCharsets.UTF_8));
            refresh=data.getString("refresh_token");userId=data.getString("user_id");expiresAt=0;token="";
        }catch(Exception e){clear();}
        if(hasSession())try{ensure();}catch(ApiException e){if(e.status==400||e.status==401||e.status==403)clear();else throw e;}
    }
    private javax.crypto.SecretKey key()throws Exception{
        KeyStore store=KeyStore.getInstance("AndroidKeyStore");store.load(null);
        if(store.containsAlias("kinweek.session.v2"))return (javax.crypto.SecretKey)store.getKey("kinweek.session.v2",null);
        KeyGenerator gen=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
        gen.init(new KeyGenParameterSpec.Builder("kinweek.session.v2",KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build());return gen.generateKey();
    }
    private void saveSession()throws Exception{
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,key());
        byte[] iv=c.getIV();if(iv.length!=12)throw new IOException("Unexpected encryption IV");
        byte[] encrypted=c.doFinal(obj("refresh_token",refresh,"user_id",userId).toString().getBytes(StandardCharsets.UTF_8));
        ByteArrayOutputStream out=new ByteArrayOutputStream();out.write(iv);out.write(encrypted);
        if(!prefs.edit().putString("session",Base64.encodeToString(out.toByteArray(),Base64.NO_WRAP)).commit())throw new IOException("Unable to save encrypted session");
    }
    private void ensure()throws Exception {
        if(!hasSession())throw new ApiException(401,"Please sign in.");
        if(token.isEmpty()||expiresAt<System.currentTimeMillis()/1000+60){try{adopt(new JSONObject(request("POST","/auth/v1/token?grant_type=refresh_token",obj("refresh_token",refresh),null,null)));}
        catch(ApiException e){if(e.status==400||e.status==401||e.status==403)clear();throw e;}}
    }
    private synchronized String rest(String method,String path,JSONObject body,String prefer)throws Exception {
        ensure();
        try{return request(method,"/rest/v1/"+path,body,token,prefer);}
        catch(ApiException e){if(e.status!=401)throw e;expiresAt=0;ensure();return request(method,"/rest/v1/"+path,body,token,prefer);}
    }
    JSONArray rows(String table,String query)throws Exception{return new JSONArray(rest("GET",table+(query.isEmpty()?"":"?"+query),null,null));}
    void insert(String table,JSONObject data)throws Exception{rest("POST",table,data,"return=minimal");}
    void update(String table,String query,JSONObject data)throws Exception{rest("PATCH",table+"?"+query,data,"return=minimal");}
    void delete(String table,String query)throws Exception{rest("DELETE",table+"?"+query,null,"return=minimal");}
    String rpc(String fn,JSONObject args)throws Exception{return rest("POST","rpc/"+fn,args,null);}
    JSONArray threads()throws Exception{return new JSONArray(rpc("kinweek_threads",obj()));}
    JSONArray chat(String peer,int limit)throws Exception{
        String me=userId();return rows("messages",q("select","id,sender_id,recipient_id,body,created_at,read_at")+"&"+q("or","(and(sender_id.eq."+me+",recipient_id.eq."+peer+"),and(sender_id.eq."+peer+",recipient_id.eq."+me+"))")+"&"+q("order","created_at.desc,id.desc")+"&limit="+limit);
    }
    void markRead(JSONArray messages)throws Exception{
        JSONArray ids=new JSONArray();String me=userId();
        for(int i=0;i<messages.length();i++){JSONObject m=messages.getJSONObject(i);if(me.equals(m.optString("recipient_id"))&&m.isNull("read_at")){ids.put(m.getString("id"));if(ids.length()==200){rpc("kinweek_mark_read",obj("message_ids",ids));ids=new JSONArray();}}}
        if(ids.length()>0)rpc("kinweek_mark_read",obj("message_ids",ids));
    }
    synchronized void logout(){try{if(hasSession()){ensure();request("POST","/auth/v1/logout",null,token,null);}}catch(Exception ignored){}finally{clear();}}
    private void clear(){token="";refresh="";userId="";expiresAt=0;prefs.edit().remove("session").commit();}
}
