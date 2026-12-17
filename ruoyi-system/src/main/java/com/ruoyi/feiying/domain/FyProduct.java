package com.ruoyi.feiying.domain;

import java.math.BigDecimal;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;
import com.ruoyi.common.annotation.Excel;
import com.ruoyi.common.core.domain.BaseEntity;

/**
 * 越野装备商品对象 fy_product
 *
 * @author feiying
 */
public class FyProduct extends BaseEntity
{
    private static final long serialVersionUID = 1L;
    private java.util.List<String> galleryImages;
    public java.util.List<String> getGalleryImages() { return galleryImages; }
    public void setGalleryImages(java.util.List<String> value) { galleryImages=value; }
    private java.util.List<ContentBlock> introBlocks;
    public java.util.List<ContentBlock> getIntroBlocks() { return introBlocks; }
    public void setIntroBlocks(java.util.List<ContentBlock> value) { introBlocks=value; }
    private String parameters;
    public String getParameters() { return parameters; }
    public void setParameters(String value) { parameters=value; }
    private String purchaseNotice;
    public String getPurchaseNotice() { return purchaseNotice; }
    public void setPurchaseNotice(String value) { purchaseNotice=value; }


    /** 商品ID */
    @Excel(name = "商品ID")
    private Long productId;

    /** 商品名称 */
    @Excel(name = "商品名称")
    private String title;

    /** 商品图 */
    @Excel(name = "商品图")
    private String image;

    /** 分类 */
    @Excel(name = "分类")
    private String category;

    /** 规格说明 */
    @Excel(name = "规格说明")
    private String spec;

    /** 价格 */
    @Excel(name = "价格")
    private BigDecimal price;

    /** 角标 */
    @Excel(name = "角标")
    private String badge;

    /** 显示顺序 */
    @Excel(name = "显示顺序")
    private Integer orderNum;

    /** 状态 */
    @Excel(name = "状态")
    private String status;

    public void setProductId(Long productId)
    {
        this.productId = productId;
    }

    public Long getProductId()
    {
        return productId;
    }

    public void setTitle(String title)
    {
        this.title = title;
    }

    public String getTitle()
    {
        return title;
    }

    public void setImage(String image)
    {
        this.image = image;
    }

    public String getImage()
    {
        return image;
    }

    public void setCategory(String category)
    {
        this.category = category;
    }

    public String getCategory()
    {
        return category;
    }

    public void setSpec(String spec)
    {
        this.spec = spec;
    }

    public String getSpec()
    {
        return spec;
    }

    public void setPrice(BigDecimal price)
    {
        this.price = price;
    }

    public BigDecimal getPrice()
    {
        return price;
    }

    public void setBadge(String badge)
    {
        this.badge = badge;
    }

    public String getBadge()
    {
        return badge;
    }

    public void setOrderNum(Integer orderNum)
    {
        this.orderNum = orderNum;
    }

    public Integer getOrderNum()
    {
        return orderNum;
    }

    public void setStatus(String status)
    {
        this.status = status;
    }

    public String getStatus()
    {
        return status;
    }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
            .append("productId", getProductId())
            .append("title", getTitle())
            .append("image", getImage())
            .append("category", getCategory())
            .append("spec", getSpec())
            .append("price", getPrice())
            .append("badge", getBadge())
            .append("orderNum", getOrderNum())
            .append("status", getStatus())
            .append("createBy", getCreateBy())
            .append("createTime", getCreateTime())
            .append("updateBy", getUpdateBy())
            .append("updateTime", getUpdateTime())
            .append("remark", getRemark())
            .toString();
    }
}
