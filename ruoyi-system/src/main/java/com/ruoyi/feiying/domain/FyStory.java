package com.ruoyi.feiying.domain;

import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;
import com.ruoyi.common.annotation.Excel;
import com.ruoyi.common.core.domain.BaseEntity;

/**
 * 种草内容对象 fy_story
 *
 * @author feiying
 */
public class FyStory extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 内容ID */
    @Excel(name = "内容ID")
    private Long storyId;

    /** 标题 */
    @Excel(name = "标题")
    private String title;

    /** 副标题 */
    @Excel(name = "副标题")
    private String meta;

    /** 正文（纯文本，保留换行） */
    private String content;

    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }

    /** 封面图 */
    @Excel(name = "封面图")
    private String image;

    /** 独立视频，封面图仍用于列表。 */
    private String video;
    public String getVideo() { return video; }
    public void setVideo(String video) { this.video = video; }

    /** 显示顺序 */
    @Excel(name = "显示顺序")
    private Integer orderNum;

    /** 状态 */
    @Excel(name = "状态")
    private String status;

    public void setStoryId(Long storyId)
    {
        this.storyId = storyId;
    }

    public Long getStoryId()
    {
        return storyId;
    }

    public void setTitle(String title)
    {
        this.title = title;
    }

    public String getTitle()
    {
        return title;
    }

    public void setMeta(String meta)
    {
        this.meta = meta;
    }

    public String getMeta()
    {
        return meta;
    }

    public void setImage(String image)
    {
        this.image = image;
    }

    public String getImage()
    {
        return image;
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
            .append("storyId", getStoryId())
            .append("title", getTitle())
            .append("meta", getMeta())
            .append("image", getImage())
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
