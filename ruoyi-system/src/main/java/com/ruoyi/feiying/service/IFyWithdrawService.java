package com.ruoyi.feiying.service;

import java.util.List;
import com.ruoyi.feiying.domain.FyWithdraw;

/**
 * 提现申请Service接口
 *
 * @author feiying
 */
public interface IFyWithdrawService
{
    /**
     * 查询提现申请列表
     */
    public List<FyWithdraw> selectFyWithdrawList(FyWithdraw fyWithdraw);

    /**
     * 查询提现申请
     */
    public FyWithdraw selectFyWithdrawByWithdrawId(Long withdrawId);

    /**
     * 新增提现申请
     */
    public int insertFyWithdraw(FyWithdraw fyWithdraw);

    /**
     * 修改提现申请
     */
    public int updateFyWithdraw(FyWithdraw fyWithdraw);

    /**
     * 删除提现申请
     */
    public int deleteFyWithdrawByWithdrawId(Long withdrawId);

    /**
     * 批量删除提现申请
     */
    public int deleteFyWithdrawByWithdrawIds(Long[] withdrawIds);
}
