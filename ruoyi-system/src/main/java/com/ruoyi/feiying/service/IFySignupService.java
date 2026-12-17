package com.ruoyi.feiying.service;

import java.util.List;
import com.ruoyi.feiying.domain.FySignup;

/**
 * 活动报名Service接口
 *
 * @author feiying
 */
public interface IFySignupService
{
    /**
     * 查询活动报名列表
     */
    public List<FySignup> selectFySignupList(FySignup fySignup);

    /**
     * 查询活动报名
     */
    public FySignup selectFySignupBySignupId(Long signupId);

    /**
     * 新增活动报名
     */
    public int insertFySignup(FySignup fySignup);

    /**
     * 修改活动报名
     */
    public int updateFySignup(FySignup fySignup);

    /**
     * 删除活动报名
     */
    public int deleteFySignupBySignupId(Long signupId);

    /**
     * 批量删除活动报名
     */
    public int deleteFySignupBySignupIds(Long[] signupIds);
}
