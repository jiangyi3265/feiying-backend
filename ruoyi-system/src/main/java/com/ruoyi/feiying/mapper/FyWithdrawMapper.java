package com.ruoyi.feiying.mapper;

import java.util.List;
import com.ruoyi.feiying.domain.FyWithdraw;

/**
 * 提现申请Mapper接口
 *
 * @author feiying
 */
public interface FyWithdrawMapper
{
    FyWithdraw selectFyWithdrawForUpdate(Long withdrawId);
    /**
     * 查询提现申请列表
     */
    public List<FyWithdraw> selectFyWithdrawList(FyWithdraw fyWithdraw);

    /**
     * 查询提现申请
     */
    public FyWithdraw selectFyWithdrawByWithdrawId(Long withdrawId);

    /** 按客户端请求ID查询，用于提现幂等 */
    public FyWithdraw selectFyWithdrawByRequestId(String requestId);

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
