package com.ruoyi.feiying.operations;

import static com.ruoyi.feiying.operations.OperationsValues.*;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Map;
import java.util.Properties;
import com.ruoyi.common.exception.ServiceException;

/** Payments without a merchant stamp predate the switch and belong to the original merchant. */
final class WechatPayMerchants {
    private final WechatPayChannel original;
    private WechatPayChannel additional;
    private WechatPayChannel active;

    WechatPayMerchants(WechatPayChannel original) {
        this.original=original;
        this.active=original;
    }

    void configure() {
        String file=original.setting("FEIYING_PAY_ADDITIONAL_PROFILE");
        if(!file.isEmpty()) {
            Properties settings=new Properties();
            try(Reader in=Files.newBufferedReader(Paths.get(file),StandardCharsets.UTF_8)) {
                settings.load(in);
            } catch(IOException e) {
                throw new ServiceException("附加微信支付商户配置无法读取");
            }
            String merchant=settings.getProperty("FEIYING_PAY_MCH_ID","").trim();
            check(merchant.matches("[0-9]{6,20}")&&!merchant.equals(original.merchant()),"附加微信支付商户号无效或重复");
            for(String key:new String[]{"FEIYING_PAY_ENABLED","FEIYING_PAY_APP_ID","FEIYING_WECHAT_APP_ID"})
                settings.setProperty(key,original.setting(key));
            settings.setProperty("FEIYING_PAY_NOTIFY_URL",original.setting("FEIYING_PAY_NOTIFY_URL").replaceFirst("/$","")+"/"+merchant);
            additional=new WechatPayChannel(settings::getProperty);
            additional.validateEnabledConfiguration();
        }
        active=named(original.setting("FEIYING_PAY_ACTIVE_MCH_ID"));
        if(hasAdditional())org.slf4j.LoggerFactory.getLogger(WechatPayMerchants.class)
            .info("WeChat Pay active merchant {}, original merchant {}",active.merchant(),original.merchant());
    }

    WechatPayChannel active(){return active;}
    boolean hasAdditional(){return additional!=null;}
    WechatPayChannel forRecord(Map<String,Object> record){return named(text(record,"wechat_mchid"));}

    WechatPayChannel named(String id) {
        if(id==null||id.isEmpty()||id.equals(original.merchant()))return original;
        check(additional!=null&&id.equals(additional.merchant()),"未配置这笔业务所属的微信支付商户");
        return additional;
    }
}
