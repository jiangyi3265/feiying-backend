package com.ruoyi.feiying.service;

import java.util.List;
import com.ruoyi.feiying.domain.FyStory;

/**
 * 种草内容Service接口
 *
 * @author feiying
 */
public interface IFyStoryService
{
    /**
     * 查询种草内容列表
     */
    public List<FyStory> selectFyStoryList(FyStory fyStory);

    /**
     * 查询种草内容
     */
    public FyStory selectFyStoryByStoryId(Long storyId);

    /**
     * 新增种草内容
     */
    public int insertFyStory(FyStory fyStory);

    /**
     * 修改种草内容
     */
    public int updateFyStory(FyStory fyStory);

    /**
     * 删除种草内容
     */
    public int deleteFyStoryByStoryId(Long storyId);

    /**
     * 批量删除种草内容
     */
    public int deleteFyStoryByStoryIds(Long[] storyIds);
}
