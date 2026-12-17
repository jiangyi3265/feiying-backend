package com.ruoyi.feiying.mapper;

import java.util.List;
import com.ruoyi.feiying.domain.FySignup;

/**
 * 活动报名Mapper接口
 *
 * @author feiying
 */
public interface FySignupMapper
{
    FySignup selectFySignupForUpdate(Long signupId);
    /** Caller holds the signup row lock, shared with payment creation. */
    Long selectSignupPaymentIdForUpdate(Long signupId);
    /** Caller holds the signup lock, shared with cancellation review. */
    @org.apache.ibatis.annotations.Select("select count(*) from fy_signup_refund_request where signup_id=#{signupId} and status='PENDING'")
    int countPendingRefund(Long signupId);
    /**
     * 查询活动报名列表
     */
    public List<FySignup> selectFySignupList(FySignup fySignup);

    /**
     * 查询活动报名
     */
    public FySignup selectFySignupBySignupId(Long signupId);

    /** 按客户端请求ID查询，用于报名幂等 */
    public FySignup selectFySignupByRequestId(String requestId);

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
