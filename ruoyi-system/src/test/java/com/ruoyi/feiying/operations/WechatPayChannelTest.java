package com.ruoyi.feiying.operations;

import static com.ruoyi.feiying.operations.OperationsValues.*;
import static org.junit.jupiter.api.Assertions.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.time.Instant;
import java.util.*;
import javax.crypto.Cipher;
import javax.crypto.spec.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.env.*;
import com.ruoyi.common.exception.ServiceException;

class WechatPayChannelTest {
    private static KeyPair merchantKey, platformKey;
    private static final String API_KEY = "0123456789abcdef0123456789abcdef";
    private static final String VERIFY_ID = "PUB_KEY_ID_TEST_00000000000001";
    @TempDir Path files;
    private Map<String,Object> settings;
    private WechatPayChannel channel;
    @BeforeAll static void keys() throws Exception {
        KeyPairGenerator generator=KeyPairGenerator.getInstance("RSA");generator.initialize(2048);
        merchantKey=generator.generateKeyPair();platformKey=generator.generateKeyPair();
    }
    @BeforeEach void configure() throws Exception {
        Path merchant=files.resolve("merchant.pem"),platform=files.resolve("platform.pem");
        pem(merchant,"PRIVATE KEY",merchantKey.getPrivate().getEncoded());pem(platform,"PUBLIC KEY",platformKey.getPublic().getEncoded());
        settings=new HashMap<>();settings.put("FEIYING_PAY_ENABLED","true");settings.put("FEIYING_PAY_APP_ID","wx0000000000000001");settings.put("FEIYING_PAY_MCH_ID","1900000001");
        settings.put("FEIYING_PAY_SERIAL","0123456789ABCDEF0123456789ABCDEF01234567");settings.put("FEIYING_PAY_PRIVATE_KEY",merchant.toString());
        settings.put("FEIYING_PAY_VERIFY_KEY",platform.toString());settings.put("FEIYING_PAY_VERIFY_SERIAL",VERIFY_ID);
        settings.put("FEIYING_PAY_API_V3_KEY",API_KEY);settings.put("FEIYING_PAY_NOTIFY_URL","https://pay.example.com/app/operations/payment-notify");
        StandardEnvironment env=new StandardEnvironment();env.getPropertySources().addFirst(new MapPropertySource("payment-test",settings));channel=new WechatPayChannel(env);
    }
    @Test void optionalMerchantUsesIndependentKeysAndItsOwnCallbackAndTransferSettings() throws Exception {
        Properties extra=new Properties();
        for(String key:Arrays.asList("FEIYING_PAY_SERIAL","FEIYING_PAY_PRIVATE_KEY","FEIYING_PAY_VERIFY_KEY","FEIYING_PAY_VERIFY_SERIAL"))
            extra.setProperty(key,settings.get(key).toString());
        extra.setProperty("FEIYING_PAY_MCH_ID","1900000002");
        Path secret=files.resolve("additional.key"),profile=files.resolve("merchant.properties");
        Files.writeString(secret,"fedcba9876543210fedcba9876543210");
        extra.setProperty("FEIYING_PAY_API_V3_KEY_FILE",secret.toString());
        try(java.io.Writer out=Files.newBufferedWriter(profile)){extra.store(out,null);}
        settings.put("FEIYING_PAY_ADDITIONAL_PROFILE",profile.toString());
        settings.put("FEIYING_PAY_ACTIVE_MCH_ID","1900000002");
        settings.put("FEIYING_TRANSFER_ENABLED","true");
        WechatPayMerchants merchants=new WechatPayMerchants(channel);merchants.configure();
        assertEquals("1900000002",merchants.active().merchant());
        assertEquals("fedcba9876543210fedcba9876543210",merchants.active().setting("FEIYING_PAY_API_V3_KEY"));
        assertEquals(channel.setting("FEIYING_PAY_NOTIFY_URL")+"/1900000002",merchants.active().setting("FEIYING_PAY_NOTIFY_URL"));
        assertEquals("",merchants.active().setting("FEIYING_TRANSFER_ENABLED"));
        assertSame(channel,merchants.forRecord(map()));
        assertThrows(ServiceException.class,()->merchants.named("wrong"));
    }
    private static void pem(Path path,String label,byte[] bytes) throws Exception {
        Files.writeString(path,"-----BEGIN "+label+"-----\n"+Base64.getMimeEncoder(64,new byte[]{'\n'}).encodeToString(bytes)+"\n-----END "+label+"-----\n");
    }
    private static String sign(PrivateKey key,String value) throws Exception {
        Signature signer=Signature.getInstance("SHA256withRSA");signer.initSign(key);signer.update(value.getBytes(StandardCharsets.UTF_8));return Base64.getEncoder().encodeToString(signer.sign());
    }
    @Test void incompleteEnabledConfigurationFailsBeforeServingPayments() {
        assertDoesNotThrow(channel::validateEnabledConfiguration);
        settings.put("FEIYING_PAY_VERIFY_SERIAL","");assertThrows(ServiceException.class,channel::validateEnabledConfiguration);
        settings.put("FEIYING_PAY_ENABLED","false");assertDoesNotThrow(channel::validateEnabledConfiguration);assertThrows(ServiceException.class,channel::ready);
    }
    @Test void readsApiKeyFromProtectedFileAndRejectsAmbiguousOrMissingConfiguration() throws Exception {
        Path secret=files.resolve("api-v3.secret");Files.writeString(secret,API_KEY+"\n");settings.put("FEIYING_PAY_API_V3_KEY_FILE",secret.toString());
        assertThrows(ServiceException.class,channel::ready);
        settings.put("FEIYING_PAY_API_V3_KEY","");assertDoesNotThrow(channel::ready);
        assertEquals(API_KEY,channel.setting("FEIYING_PAY_API_V3_KEY"));
        Files.delete(secret);ServiceException error=assertThrows(ServiceException.class,channel::ready);assertFalse(error.getMessage().contains(API_KEY));
    }
    @Test void apiV3KeyUsesByteLengthAndFileSizeIsBounded() throws Exception {
        settings.put("FEIYING_PAY_API_V3_KEY","密".repeat(32));assertThrows(ServiceException.class,channel::ready);
        Path secret=files.resolve("oversized.secret");Files.writeString(secret,"x".repeat(257));settings.put("FEIYING_PAY_API_V3_KEY","");settings.put("FEIYING_PAY_API_V3_KEY_FILE",secret.toString());assertThrows(ServiceException.class,channel::ready);
    }
    @Test void mismatchedLoginAppAndUnsafeCallbackUrlsAreRejected() {
        settings.put("FEIYING_WECHAT_APP_ID","wx0000000000000002");assertThrows(ServiceException.class,channel::ready);settings.remove("FEIYING_WECHAT_APP_ID");
        for(String url:Arrays.asList("http://pay.example.com/notify","https://user:password@pay.example.com/notify","https://pay.example.com/notify?x=y","https://pay.example.com/notify#fragment","https://")){
            settings.put("FEIYING_PAY_NOTIFY_URL",url);assertThrows(ServiceException.class,channel::ready);
        }
    }
    @Test void merchantPublicKeyCannotBeUsedAsWechatVerificationKey() throws Exception {
        pem(Paths.get((String)settings.get("FEIYING_PAY_VERIFY_KEY")),"PUBLIC KEY",merchantKey.getPublic().getEncoded());
        assertThrows(ServiceException.class,channel::validateEnabledConfiguration);
    }
    @Test void clientPaymentSignatureIncludesAppIdTimestampNonceAndPackage() throws Exception {
        Map<String,Object> client=channel.client("test_prepay");String content=channel.appId()+"\n"+client.get("timeStamp")+"\n"+client.get("nonceStr")+"\n"+client.get("package")+"\n";
        Signature verifier=Signature.getInstance("SHA256withRSA");verifier.initVerify(merchantKey.getPublic());verifier.update(content.getBytes(StandardCharsets.UTF_8));
        assertTrue(verifier.verify(Base64.getDecoder().decode((String)client.get("paySign"))));assertEquals("RSA",client.get("signType"));assertEquals("prepay_id=test_prepay",client.get("package"));
    }
    @Test void responseRequiresPinnedSerialAuthenticBodyAndFreshTimestamp() throws Exception {
        String ts=String.valueOf(Instant.now().getEpochSecond()),body="{\"id\":\"notification_1\"}",nonce="fixture-nonce";
        String signature=sign(platformKey.getPrivate(),ts+"\n"+nonce+"\n"+body+"\n");
        assertDoesNotThrow(()->channel.verify(VERIFY_ID,ts,nonce,signature,body));
        assertThrows(ServiceException.class,()->channel.verify("PUB_KEY_ID_OTHER_00001",ts,nonce,signature,body));
        assertThrows(ServiceException.class,()->channel.verify(VERIFY_ID,ts,nonce,signature,body+" "));
        assertThrows(ServiceException.class,()->channel.verify(VERIFY_ID,String.valueOf(Instant.now().getEpochSecond()-301),nonce,signature,body));
        assertThrows(ServiceException.class,()->channel.verify(VERIFY_ID,String.valueOf(Long.MIN_VALUE),nonce,signature,body));
        assertThrows(ServiceException.class,()->channel.verify(VERIFY_ID,ts,nonce,"WECHATPAY/SIGNTEST/fixture",body));
    }
    @Test void encryptedNotificationRejectsTamperingAndWrongApiV3Key() throws Exception {
        String nonce="0123456789ab",aad="transaction";
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,new SecretKeySpec(API_KEY.getBytes(StandardCharsets.UTF_8),"AES"),new GCMParameterSpec(128,nonce.getBytes(StandardCharsets.UTF_8)));cipher.updateAAD(aad.getBytes(StandardCharsets.UTF_8));
        byte[] encrypted=cipher.doFinal("{\"out_trade_no\":\"ORDER_TEST\"}".getBytes(StandardCharsets.UTF_8));
        Map<String,Object> resource=map("algorithm","AEAD_AES_256_GCM","nonce",nonce,"associated_data",aad,"ciphertext",Base64.getEncoder().encodeToString(encrypted));
        String raw=json(map("resource",resource));assertEquals("ORDER_TEST",channel.decryptNotification(raw).get("out_trade_no"));
        settings.put("FEIYING_PAY_API_V3_KEY","11111111111111111111111111111111");assertThrows(ServiceException.class,()->channel.decryptNotification(raw));settings.put("FEIYING_PAY_API_V3_KEY",API_KEY);
        encrypted[0]^=1;resource.put("ciphertext",Base64.getEncoder().encodeToString(encrypted));assertThrows(ServiceException.class,()->channel.decryptNotification(json(map("resource",resource))));
    }
}
