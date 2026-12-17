package com.ruoyi.feiying.service;

import java.math.BigDecimal;
import org.springframework.beans.BeanWrapper;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.feiying.mapper.BusinessIntegrityMapper;
import com.ruoyi.feiying.util.MediaPath;

/** Shared validation at the service boundary, including direct API writes. */
@Component
public class BusinessValidator
{
    @Autowired private BusinessIntegrityMapper integrity;

    public void validate(Object entity, boolean creating)
    {
        BeanWrapper bean = new BeanWrapperImpl(entity);
        String type = entity.getClass().getSimpleName();
        Object status = value(bean, "status");
        if (status != null && !"0".equals(status) && !"1".equals(status)) fail("状态不合法");
        if (type.equals("FyMember") && (creating || value(bean, "phone") != null))
        {
            Object phone = value(bean, "phone");
            if (phone == null || !phone.toString().matches("^1[3-9][0-9]{9}$")) fail("请输入有效的手机号");
        }
        // 图片地址只认上传路径、随包素材和 HTTPS，避免后台填入任意字符串后用户端拿到空白图。
        // null 表示本次不改动该字段，空串表示清空。
        for (String name : new String[] { "image", "avatar" })
        {
            Object media = value(bean, name);
            if (media instanceof String && bean.isWritableProperty(name))
                bean.setPropertyValue(name, MediaPath.normalize((String) media, "avatar".equals(name) ? "头像" : "图片"));
        }
        if (type.equals("FyVehicle") && org.apache.commons.lang3.StringUtils.isBlank((String) value(bean, "image")))
            fail("请上传车辆照片");
        if (entity instanceof com.ruoyi.feiying.domain.FyActivity) {
            com.ruoyi.feiying.domain.FyActivity activity = (com.ruoyi.feiying.domain.FyActivity) entity;
            if (activity.getScheduleText() != null) {
                String schedule = activity.getScheduleText().replace("\r\n", "\n").replace('\r', '\n').trim();
                if (schedule.length() > 2000) fail("团期预告最多2000字");
                activity.setScheduleText(schedule);
            }
            if (activity.getRouteText() != null && activity.getRouteText().length() > 10000)
                fail("行程速览最多10000字");
            if (activity.getEndPlace() != null) {
                String endPlace = activity.getEndPlace().trim();
                if (endPlace.length() > 100) fail("结束地点最多100字");
                activity.setEndPlace(endPlace);
            }
            if (activity.getVehicleRequirementsBlocks() != null)
                activity.setVehicleRequirementsBlocks(com.ruoyi.feiying.util.ContentBlocks.normalize(activity.getVehicleRequirementsBlocks()));
            if (activity.getLogisticsServicesBlocks() != null)
                activity.setLogisticsServicesBlocks(com.ruoyi.feiying.util.ContentBlocks.normalize(activity.getLogisticsServicesBlocks()));
            if (activity.getFeeIncludesBlocks() != null)
                activity.setFeeIncludesBlocks(com.ruoyi.feiying.util.ContentBlocks.normalize(activity.getFeeIncludesBlocks()));
            if (activity.getFeeExcludesBlocks() != null)
                activity.setFeeExcludesBlocks(com.ruoyi.feiying.util.ContentBlocks.normalize(activity.getFeeExcludesBlocks()));
            if (activity.getIntroBlocks() != null) {
                activity.setIntroBlocks(com.ruoyi.feiying.util.ContentBlocks.normalize(activity.getIntroBlocks()));
                activity.setIntro(com.ruoyi.feiying.util.ContentBlocks.summary(activity.getIntroBlocks(), 1000));
            }
        }
        if (entity instanceof com.ruoyi.feiying.domain.FyActivityItinerary) {
            com.ruoyi.feiying.domain.FyActivityItinerary day = (com.ruoyi.feiying.domain.FyActivityItinerary) entity;
            if (day.getDescriptionBlocks() != null) {
                day.setDescriptionBlocks(com.ruoyi.feiying.util.ContentBlocks.normalize(day.getDescriptionBlocks()));
                day.setDescription(com.ruoyi.feiying.util.ContentBlocks.summary(day.getDescriptionBlocks(), 500));
            }
        }
        if (entity instanceof com.ruoyi.feiying.domain.FyProduct) {
            com.ruoyi.feiying.domain.FyProduct product=(com.ruoyi.feiying.domain.FyProduct)entity;
            if(product.getGalleryImages()!=null) {
                if(product.getGalleryImages().size()>8) fail("商品补充图片最多8张");
                java.util.List<String> images=new java.util.ArrayList<>();
                for(String image:product.getGalleryImages()) {
                    String normalized=MediaPath.normalize(image,"商品轮播图片");
                    if(normalized==null||normalized.isEmpty()) fail("商品轮播图片不能为空");
                    if(!images.contains(normalized))images.add(normalized);
                }
                product.setGalleryImages(images);
            }
            if(product.getIntroBlocks()!=null) product.setIntroBlocks(com.ruoyi.feiying.util.ContentBlocks.normalize(product.getIntroBlocks()));
            if(product.getParameters()!=null&&product.getParameters().length()>5000)fail("规格参数最多5000字");
            if(product.getPurchaseNotice()!=null&&product.getPurchaseNotice().length()>5000)fail("购买须知最多5000字");
        }
        Object video = value(bean, "video");
        if (entity instanceof com.ruoyi.feiying.domain.FyActivity)
        {
            com.ruoyi.feiying.domain.FyActivity activity = (com.ruoyi.feiying.domain.FyActivity) entity;
            activity.setOfficialArticleUrl(com.ruoyi.feiying.util.OfficialArticleUrl.normalize(activity.getOfficialArticleUrl()));
            if (activity.getGuideQrImage() != null)
            {
                String qr = MediaPath.normalize(activity.getGuideQrImage(), "路书二维码");
                if (!qr.isEmpty() && !qr.matches("(?i)^/profile/upload/.+\\.(png|jpe?g)$"))
                    fail("路书二维码请上传 PNG 或 JPG 图片");
                activity.setGuideQrImage(qr);
            }
            if (activity.getGalleryImages() != null)
            {
                if (activity.getGalleryImages().size() > 8) fail("除主封面外，最多添加8张轮播图片");
                java.util.List<String> images = new java.util.ArrayList<>();
                for (String image : activity.getGalleryImages())
                {
                    String normalized = MediaPath.normalize(image, "轮播图片");
                    if (normalized.isEmpty()) fail("轮播图片不能为空");
                    if (!images.contains(normalized)) images.add(normalized);
                }
                activity.setGalleryImages(images);
            }
        }
        if (video instanceof String && bean.isWritableProperty("video"))
        {
            String path = MediaPath.normalize((String) video, "视频");
            if (!path.isEmpty() && (!path.startsWith("/profile/upload/") || !path.toLowerCase(java.util.Locale.ROOT).endsWith(".mp4")))
                fail("视频请使用视频上传入口上传 MP4 文件");
            bean.setPropertyValue("video", path);
        }
        for (String name : new String[] { "price", "commission", "earnings", "withdrawable" })
        {
            Object amount = value(bean, name);
            if (amount instanceof BigDecimal && (((BigDecimal) amount).signum() < 0 || ((BigDecimal) amount).scale() > 2))
                fail("金额必须非负且最多保留两位小数");
        }
        String required = type.equals("FyVehicle") ? "name" : type.equals("FyProductCategory") ? "label"
                : type.equals("FyMember") ? "nickName" : type.equals("FyPromotionCustomer") ? "customerName"
                : bean.isReadableProperty("title") ? "title" : null;
        if (required != null && (creating || value(bean, required) != null))
        {
            Object text = value(bean, required);
            if (text == null || text.toString().trim().isEmpty()) fail("名称不能为空");
        }
        Long memberId = (Long) value(bean, "memberId");
        if (!type.equals("FyMember") && bean.isReadableProperty("memberId") && (creating || memberId != null)
                && (memberId == null || integrity.memberExists(memberId) == 0)) fail("关联会员不存在");
        Long activityId = (Long) value(bean, "activityId");
        if (!type.equals("FyActivity") && bean.isReadableProperty("activityId")
                && (activityId != null || (creating && !type.equals("FyPromotionCustomer")))
                && (activityId == null || integrity.activityExists(activityId) == 0)) fail("关联活动不存在");
        Long productId = (Long) value(bean, "productId");
        if (!type.equals("FyProduct") && productId != null && integrity.productExists(productId) == 0)
            fail("关联商品不存在");
        if (type.equals("FyProduct") && (creating || value(bean, "category") != null))
        {
            String category = (String) value(bean, "category");
            if (category == null || integrity.categoryExists(category) == 0) fail("商品分类不存在");
        }
    }

    private Object value(BeanWrapper bean, String property)
    { return bean.isReadableProperty(property) ? bean.getPropertyValue(property) : null; }

    private void fail(String message) { throw new ServiceException(message); }
}
