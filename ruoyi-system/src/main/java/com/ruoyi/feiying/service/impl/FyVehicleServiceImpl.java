package com.ruoyi.feiying.service.impl;

import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.ruoyi.common.utils.DateUtils;
import com.ruoyi.feiying.util.OperatorUtils;
import com.ruoyi.feiying.domain.FyVehicle;
import com.ruoyi.feiying.mapper.FyVehicleMapper;
import com.ruoyi.feiying.service.IFyVehicleService;

/**
 * 车辆档案Service业务层处理
 *
 * @author feiying
 */
@Service
public class FyVehicleServiceImpl implements IFyVehicleService
{
    @Autowired
    private com.ruoyi.feiying.service.BusinessValidator businessValidator;
    @Autowired
    private FyVehicleMapper fyVehicleMapper;
    @Autowired private com.ruoyi.feiying.service.IFeiyingAppService appService;
    @Autowired private com.ruoyi.feiying.mapper.FyMemberMapper memberMapper;
    @Autowired private com.ruoyi.feiying.mapper.BusinessIntegrityMapper integrity;

    @Override
    public List<FyVehicle> selectFyVehicleList(FyVehicle fyVehicle)
    {
        return fyVehicleMapper.selectFyVehicleList(fyVehicle);
    }

    @Override
    public FyVehicle selectFyVehicleByVehicleId(Long vehicleId)
    {
        return fyVehicleMapper.selectFyVehicleByVehicleId(vehicleId);
    }

    @Override
    @org.springframework.transaction.annotation.Transactional
    public int insertFyVehicle(FyVehicle fyVehicle)
    {
        businessValidator.validate(fyVehicle, true);
        fyVehicle.setCreateBy(OperatorUtils.current());
        fyVehicle.setCreateTime(DateUtils.getNowDate());
        appService.saveVehicle(fyVehicle.getMemberId(), fyVehicle);
        return 1;
    }

    @Override
    @org.springframework.transaction.annotation.Transactional
    public int updateFyVehicle(FyVehicle fyVehicle)
    {
        businessValidator.validate(fyVehicle, false);
        fyVehicle.setUpdateBy(OperatorUtils.current());
        fyVehicle.setUpdateTime(DateUtils.getNowDate());
        FyVehicle current = fyVehicleMapper.selectFyVehicleByVehicleId(fyVehicle.getVehicleId());
        if (current == null) throw new com.ruoyi.common.exception.ServiceException("车辆不存在");
        if (fyVehicle.getMemberId() != null && !fyVehicle.getMemberId().equals(current.getMemberId()))
            throw new com.ruoyi.common.exception.ServiceException("车辆所属会员不可变更");
        appService.saveVehicle(current.getMemberId(), fyVehicle);
        return 1;
    }

    @Override
    @org.springframework.transaction.annotation.Transactional
    public int deleteFyVehicleByVehicleId(Long vehicleId)
    {
        FyVehicle current = fyVehicleMapper.selectFyVehicleByVehicleId(vehicleId);
        if (current == null) throw new com.ruoyi.common.exception.ServiceException("车辆不存在");
        memberMapper.lockMember(current.getMemberId());
        if (integrity.vehicleReferences(vehicleId) > 0)
            throw new com.ruoyi.common.exception.ServiceException("车辆已关联报名记录，不可删除");
        return fyVehicleMapper.deleteFyVehicleByVehicleId(vehicleId);
    }

    @Override
    @org.springframework.transaction.annotation.Transactional
    public int deleteFyVehicleByVehicleIds(Long[] vehicleIds)
    {
        int rows = 0;
        for (Long id : vehicleIds) rows += deleteFyVehicleByVehicleId(id);
        return rows;
    }
}
