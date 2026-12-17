package com.ruoyi.feiying.service;

import java.util.List;
import com.ruoyi.feiying.domain.FyMember;

/**
 * 飞鹰会员Service接口
 *
 * @author feiying
 */
public interface IFyMemberService
{
    /**
     * 查询飞鹰会员列表
     */
    public List<FyMember> selectFyMemberList(FyMember fyMember);

    /**
     * 查询飞鹰会员
     */
    public FyMember selectFyMemberByMemberId(Long memberId);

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
}
