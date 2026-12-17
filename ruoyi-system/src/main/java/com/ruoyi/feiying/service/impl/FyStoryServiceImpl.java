package com.ruoyi.feiying.service.impl;

import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.ruoyi.common.utils.DateUtils;
import com.ruoyi.feiying.util.OperatorUtils;
import com.ruoyi.feiying.domain.FyStory;
import com.ruoyi.feiying.mapper.FyStoryMapper;
import com.ruoyi.feiying.service.IFyStoryService;

/**
 * 种草内容Service业务层处理
 *
 * @author feiying
 */
@Service
public class FyStoryServiceImpl implements IFyStoryService
{
    @Autowired
    private com.ruoyi.feiying.service.BusinessValidator businessValidator;
    @Autowired
    private FyStoryMapper fyStoryMapper;

    @Override
    public List<FyStory> selectFyStoryList(FyStory fyStory)
    {
        return fyStoryMapper.selectFyStoryList(fyStory);
    }

    @Override
    public FyStory selectFyStoryByStoryId(Long storyId)
    {
        return fyStoryMapper.selectFyStoryByStoryId(storyId);
    }

    @Override
    public int insertFyStory(FyStory fyStory)
    {
        businessValidator.validate(fyStory, true);
        fyStory.setCreateBy(OperatorUtils.current());
        fyStory.setCreateTime(DateUtils.getNowDate());
        return fyStoryMapper.insertFyStory(fyStory);
    }

    @Override
    public int updateFyStory(FyStory fyStory)
    {
        businessValidator.validate(fyStory, false);
        fyStory.setUpdateBy(OperatorUtils.current());
        fyStory.setUpdateTime(DateUtils.getNowDate());
        return fyStoryMapper.updateFyStory(fyStory);
    }

    @Override
    public int deleteFyStoryByStoryId(Long storyId)
    {
        return fyStoryMapper.deleteFyStoryByStoryId(storyId);
    }

    @Override
    public int deleteFyStoryByStoryIds(Long[] storyIds)
    {
        return fyStoryMapper.deleteFyStoryByStoryIds(storyIds);
    }
}
