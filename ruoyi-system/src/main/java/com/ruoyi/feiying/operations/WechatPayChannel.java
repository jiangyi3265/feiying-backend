package com.ruoyi.feiying.operations;

import static com.ruoyi.feiying.operations.OperationsValues.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.security.spec.*;
import java.time.Instant;
import java.util.*;
import javax.crypto.Cipher;
import javax.crypto.spec.*;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import com.ruoyi.common.exception.ServiceException;

/** Direct-merchant V3 API. Only pinned WeChat public-key/certificate signatures are trusted. */
@Component
public class WechatPayChannel {
    private final java.util.function.BiFunction<String,String,String> property;
    @org.springframework.beans.factory.annotation.Autowired
    public WechatPayChannel(Environment env){this(env::getProperty);}
    WechatPayChannel(java.util.function.BiFunction<String,String,String> property){this.property=property;}
    public String setting(String name) {
        String value = property.apply(name, "").trim();
        if ("FEIYING_PAY_API_V3_KEY".equals(name)) {
            String file = property.apply("FEIYING_PAY_API_V3_KEY_FILE", "").trim();
            check(value.isEmpty() || file.isEmpty(), "APIv3密钥与密钥文件只能配置一项");
            if (!file.isEmpty()) {
                try {
                    Path path = Paths.get(file);
                    check(Files.isRegularFile(path) && Files.size(path) <= 256, "APIv3密钥文件无效");
                    value = new String(Files.readAllBytes(path), StandardCharsets.UTF_8).trim();
                } catch (ServiceException e) { throw e; }
                catch (Exception e) { throw new ServiceException("APIv3密钥文件无法读取，请联系平台"); }
            }
        }
        return value;
    }
    public String appId(){return setting("FEIYING_PAY_APP_ID");}
    public String merchant(){return setting("FEIYING_PAY_MCH_ID");}
    public boolean enabled(){return "true".equalsIgnoreCase(setting("FEIYING_PAY_ENABLED"));}
    @javax.annotation.PostConstruct
    public void validateEnabledConfiguration() {
        if (enabled()) { ready(); merchantPrivateKey(); verificationPublicKey(); }
    }
    public void ready() {
        check(enabled(), "微信支付尚未配置，报名已保存，请稍后在报名详情付款");
        for (String key : Arrays.asList("FEIYING_PAY_APP_ID", "FEIYING_PAY_MCH_ID", "FEIYING_PAY_SERIAL", "FEIYING_PAY_PRIVATE_KEY", "FEIYING_PAY_VERIFY_KEY", "FEIYING_PAY_VERIFY_SERIAL", "FEIYING_PAY_API_V3_KEY", "FEIYING_PAY_NOTIFY_URL"))
            check(!setting(key).isEmpty(), "支付配置不完整，请联系平台");
        check(appId().matches("wx[0-9a-fA-F]{16}"), "支付小程序AppID格式不正确");
        String loginAppId = setting("FEIYING_WECHAT_APP_ID");
        check(loginAppId.isEmpty() || loginAppId.equals(appId()), "支付与登录的小程序AppID不一致");
        check(merchant().matches("[0-9]{6,20}"), "微信支付商户号格式不正确");
        check(setting("FEIYING_PAY_SERIAL").matches("[0-9a-fA-F]{16,128}"), "商户证书序列号格式不正确");
        check(setting("FEIYING_PAY_VERIFY_SERIAL").matches("[A-Za-z0-9_]{16,128}"), "微信支付验签公钥ID或证书序列号格式不正确");
        check(setting("FEIYING_PAY_API_V3_KEY").getBytes(StandardCharsets.UTF_8).length == 32, "APIv3密钥必须为32字节");
        try {
            URI notify = URI.create(setting("FEIYING_PAY_NOTIFY_URL"));
            check("https".equalsIgnoreCase(notify.getScheme()) && notify.getHost() != null && notify.getRawUserInfo() == null
                && notify.getRawFragment() == null && notify.getRawQuery() == null, "支付回调须为有效HTTPS地址，不能含账号或查询参数");
        } catch (IllegalArgumentException e) { throw new ServiceException("支付回调地址格式不正确"); }
    }
    private PrivateKey merchantPrivateKey() {
        try { return KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(pem(setting("FEIYING_PAY_PRIVATE_KEY")))); }
        catch (ServiceException e) { throw e; }
        catch (Exception e) { throw new ServiceException("商户私钥格式不正确，需使用PKCS#8 RSA私钥"); }
    }
    private PublicKey verificationPublicKey() {
        try {
            byte[] bytes = pem(setting("FEIYING_PAY_VERIFY_KEY"));
            PublicKey key;
            String content = new String(Files.readAllBytes(Paths.get(setting("FEIYING_PAY_VERIFY_KEY"))), StandardCharsets.US_ASCII);
            if (content.contains("-----BEGIN CERTIFICATE-----")) {
                java.security.cert.X509Certificate cert = (java.security.cert.X509Certificate) java.security.cert.CertificateFactory.getInstance("X.509").generateCertificate(new ByteArrayInputStream(bytes));
                cert.checkValidity();
                check(cert.getSerialNumber().toString(16).equalsIgnoreCase(setting("FEIYING_PAY_VERIFY_SERIAL")), "微信平台证书序列号不匹配");
                key = cert.getPublicKey();
            } else key = KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(bytes));
            check(key instanceof java.security.interfaces.RSAPublicKey && ((java.security.interfaces.RSAPublicKey) key).getModulus().bitLength() >= 2048, "微信支付验签公钥须为RSA 2048位及以上");
            PrivateKey merchantKey = merchantPrivateKey();
            if (merchantKey instanceof java.security.interfaces.RSAPrivateKey)
                check(!((java.security.interfaces.RSAPublicKey) key).getModulus().equals(((java.security.interfaces.RSAPrivateKey) merchantKey).getModulus()), "请配置微信支付公钥，不能使用商户自己的公钥");
            return key;
        } catch (ServiceException e) { throw e; }
        catch (Exception e) { throw new ServiceException("微信支付验签公钥或平台证书无效，请检查配置"); }
    }
    private byte[] pem(String path){try{return Base64.getMimeDecoder().decode(new String(Files.readAllBytes(Paths.get(path)),StandardCharsets.US_ASCII).replaceAll("-----[A-Z ]+-----","").replaceAll("\\s", ""));}catch(Exception e){throw new ServiceException("支付证书无法读取，请联系平台");}}
    public String encryptName(String name){ready();try{Cipher cipher=Cipher.getInstance("RSA/ECB/OAEPWithSHA-1AndMGF1Padding");cipher.init(Cipher.ENCRYPT_MODE,verificationPublicKey());return Base64.getEncoder().encodeToString(cipher.doFinal(name.getBytes(StandardCharsets.UTF_8)));}catch(Exception e){throw new ServiceException("收款姓名加密失败，请核对微信支付公钥");}}
    public String sign(String message){ready();try{PrivateKey key=merchantPrivateKey();Signature signer=Signature.getInstance("SHA256withRSA");signer.initSign(key);signer.update(message.getBytes(StandardCharsets.UTF_8));return Base64.getEncoder().encodeToString(signer.sign());}catch(ServiceException e){throw e;}catch(Exception e){throw new ServiceException("支付签名失败，请检查证书配置");}}
    public void verify(String serial,String timestamp,String nonce,String signature,String body){ready();check(setting("FEIYING_PAY_VERIFY_SERIAL").equals(serial),"支付应答证书不匹配");try{
        check(timestamp != null && timestamp.matches("[0-9]{1,12}") && Math.abs(Instant.now().getEpochSecond()-Long.parseLong(timestamp))<=300,"支付应答已过期");
        Signature verifier=Signature.getInstance("SHA256withRSA");verifier.initVerify(verificationPublicKey());
        verifier.update((timestamp+"\n"+nonce+"\n"+body+"\n").getBytes(StandardCharsets.UTF_8));check(verifier.verify(Base64.getDecoder().decode(signature)),"支付应答验签失败");
    }catch(ServiceException e){throw e;}catch(Exception e){throw new ServiceException("支付应答验签失败");}}
    public Map<String,Object> call(String method,String path,Map<String,Object> data){
        ready();check(path.startsWith("/v3/")&&!path.contains("\n"),"渠道路径错误");String body=data==null?"":json(data),nonce=no(""),ts=String.valueOf(Instant.now().getEpochSecond());
        String authorization="WECHATPAY2-SHA256-RSA2048 mchid=\""+merchant()+"\",nonce_str=\""+nonce+"\",timestamp=\""+ts+"\",serial_no=\""+setting("FEIYING_PAY_SERIAL")+"\",signature=\""+sign(method+"\n"+path+"\n"+ts+"\n"+nonce+"\n"+body+"\n")+"\"";
        HttpURLConnection connection=null;
        try {
            connection=(HttpURLConnection)new URL("https://api.mch.weixin.qq.com"+path).openConnection();connection.setInstanceFollowRedirects(false);connection.setConnectTimeout(8000);connection.setReadTimeout(12000);connection.setRequestMethod(method);
            connection.setRequestProperty("Authorization",authorization);connection.setRequestProperty("Accept","application/json");connection.setRequestProperty("Accept-Language","zh-CN");connection.setRequestProperty("Content-Type","application/json; charset=utf-8");connection.setRequestProperty("Wechatpay-Serial",setting("FEIYING_PAY_VERIFY_SERIAL"));
            if(data!=null){connection.setDoOutput(true);try(OutputStream out=connection.getOutputStream()){out.write(body.getBytes(StandardCharsets.UTF_8));}}
            int code=connection.getResponseCode();String response=read(code>=400?connection.getErrorStream():connection.getInputStream());
            verify(connection.getHeaderField("Wechatpay-Serial"),connection.getHeaderField("Wechatpay-Timestamp"),connection.getHeaderField("Wechatpay-Nonce"),connection.getHeaderField("Wechatpay-Signature"),response);
            Map<String,Object> result=response.isEmpty()?new LinkedHashMap<>():object(response);
            if(code>=400){String error=text(result,"code");if(code==404&&Arrays.asList("ORDER_NOT_EXIST","RESOURCE_NOT_EXISTS","NOT_FOUND").contains(error))return map("not_found",true);throw new ServiceException("微信渠道暂未完成操作（"+error.replaceAll("[^A-Z_]","")+"），请稍后刷新");}
            return result;
        }catch(ServiceException e){throw e;}catch(Exception e){throw new ServiceException("微信渠道响应未确认，请稍后刷新；系统会按原单号核对，请勿重复付款");}finally{if(connection!=null)connection.disconnect();}
    }
    private String read(InputStream in)throws IOException{if(in==null)return "";try(InputStream stream=in;ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] buffer=new byte[8192];int n;while((n=stream.read(buffer))!=-1){if(out.size()+n>1024*1024)throw new IOException();out.write(buffer,0,n);}return new String(out.toByteArray(),StandardCharsets.UTF_8);}}
    public Map<String,Object> decryptNotification(String raw){ready();Map<String,Object> resource=object(json(object(raw).get("resource")));check("AEAD_AES_256_GCM".equals(text(resource,"algorithm")),"回调加密格式错误");try{Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.DECRYPT_MODE,new SecretKeySpec(setting("FEIYING_PAY_API_V3_KEY").getBytes(StandardCharsets.UTF_8),"AES"),new GCMParameterSpec(128,text(resource,"nonce").getBytes(StandardCharsets.UTF_8)));cipher.updateAAD(text(resource,"associated_data").getBytes(StandardCharsets.UTF_8));return object(new String(cipher.doFinal(Base64.getDecoder().decode(text(resource,"ciphertext"))),StandardCharsets.UTF_8));}catch(Exception e){throw new ServiceException("支付回调解密失败");}}
    public Map<String,Object> client(String prepay){String ts=String.valueOf(Instant.now().getEpochSecond()),nonce=no(""),pack="prepay_id="+prepay;return map("timeStamp",ts,"nonceStr",nonce,"package",pack,"signType","RSA","paySign",sign(appId()+"\n"+ts+"\n"+nonce+"\n"+pack+"\n"));}
}
