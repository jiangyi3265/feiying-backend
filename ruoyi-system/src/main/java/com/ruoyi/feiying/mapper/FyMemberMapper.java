package com.ruoyi.feiying.mapper;

import java.math.BigDecimal;
import java.util.List;
import org.apache.ibatis.annotations.Param;
import com.ruoyi.feiying.domain.FyMember;

/**
 * 飞鹰会员Mapper接口
 *
 * @author feiying
 */
public interface FyMemberMapper
{
    /** Lock and discard pre-lock cached account reads before rechecking account state. */
    @org.apache.ibatis.annotations.Select("select member_id from fy_member where member_id = #{memberId} for update")
    @org.apache.ibatis.annotations.Options(flushCache = org.apache.ibatis.annotations.Options.FlushCachePolicy.TRUE)
    Long lockMember(Long memberId);

    /** A reset increments this value, invalidating every previously issued app session. */
    @org.apache.ibatis.annotations.Select("select credential_version from fy_member where member_id=#{memberId} and status='0' and del_flag='0'")
    Long credentialVersion(Long memberId);

    @org.apache.ibatis.annotations.Update("update fy_member set password_hash=#{hash}, credential_version=credential_version+1, update_by=#{operator}, update_time=CURRENT_TIMESTAMP where member_id=#{memberId} and status='0' and del_flag='0'")
    int resetPassword(@Param("memberId") Long memberId, @Param("hash") String hash, @Param("operator") String operator);
    /**
     * 查询飞鹰会员列表
     */
    public List<FyMember> selectFyMemberList(FyMember fyMember);

    /**
     * 查询飞鹰会员
     */
    public FyMember selectFyMemberByMemberId(Long memberId);

    /** 按手机号精确查询未删除会员 */
    public FyMember selectFyMemberByPhone(String phone);

    /**
     * 新增飞鹰会员
     */
    public int insertFyMember(FyMember fyMember);

    /**
     * 修改飞鹰会员
     */
    public int updateFyMember(FyMember fyMember);

    /**
     * 删除飞鹰会员
     */
    public int deleteFyMemberByMemberId(Long memberId);

    /**
     * 批量删除飞鹰会员
     */
    public int deleteFyMemberByMemberIds(Long[] memberIds);

    /**
     * 扣减可提现余额：校验与扣减在同一条语句里完成，避免并发提现重复支取。
     * 返回 0 表示余额不足。
     */
    public int deductWithdrawable(@Param("memberId") Long memberId, @Param("amount") BigDecimal amount);

    /**
     * 提现被驳回时把金额退回可提现余额
     */
    public int refundWithdrawable(@Param("memberId") Long memberId, @Param("amount") BigDecimal amount);
}
