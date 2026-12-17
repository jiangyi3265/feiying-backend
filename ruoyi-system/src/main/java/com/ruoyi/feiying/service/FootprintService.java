package com.ruoyi.feiying.service;

import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.feiying.domain.FyActivity;
import com.ruoyi.feiying.domain.dto.FootprintRequest;
import com.ruoyi.feiying.mapper.FootprintMapper;
import com.ruoyi.feiying.mapper.FyActivityMapper;
import com.ruoyi.feiying.util.MediaPath;

@Service
public class FootprintService {
    private final FootprintMapper footprints;
    private final FyActivityMapper activities;
    public FootprintService(FootprintMapper footprints,FyActivityMapper activities) { this.footprints=footprints; this.activities=activities; }
    private void parent(Long id,boolean published,boolean lock) {
        FyActivity activity=lock?activities.selectFyActivityForUpdate(id):activities.selectFyActivityByActivityId(id);
        if(activity==null || published && !"0".equals(activity.getStatus())) throw new ServiceException("活动不存在或已下架",404);
    }
    public Map<String,Object> list(Long activity,boolean published,int page,int size) {
        if(page<1 || page>100000 || size<1 || size>20) throw new ServiceException("分页参数不合法",400);
        parent(activity,published,false);
        Map<String,Object> result=new LinkedHashMap<>();
        result.put("items",footprints.list(activity,published,(page-1)*size,size));
        result.put("total",footprints.count(activity,published));
        return result;
    }
    private void normalize(FootprintRequest body) {
        body.title=body.title.trim(); body.content=body.content.trim();
        body.image=MediaPath.normalize(body.image,"现场图片");
    }
    @Transactional
    public Map<String,Object> create(Long activity,FootprintRequest body,String operator) {
        if(body.requestId==null) throw new ServiceException("缺少请求标识",400);
        parent(activity,false,true); normalize(body);
        Map<String,Object> existing=footprints.byRequest(activity,body.requestId);
        if(existing!=null) {
            if(!"0".equals(existing.get("delFlag")) || !body.title.equals(existing.get("title")) || !body.content.equals(existing.get("content")) || !body.image.equals(existing.get("image")) || !body.status.equals(existing.get("status")))
                throw new ServiceException("请求标识已使用，请刷新后重试",409);
            existing.remove("delFlag"); return existing;
        }
        footprints.create(activity,body,operator);
        Map<String,Object> result=footprints.byRequest(activity,body.requestId); result.remove("delFlag"); return result;
    }
    @Transactional
    public void update(Long activity,Long id,FootprintRequest body,String operator) {
        parent(activity,false,true); normalize(body);
        if(body.version==null) throw new ServiceException("缺少记录版本",400);
        if(footprints.update(activity,id,body,operator)!=1) throw new ServiceException("记录已变更或不存在，请重新加载",409);
    }
    @Transactional
    public void remove(Long activity,Long id,int version,String operator) {
        parent(activity,false,true);
        if(version<0) throw new ServiceException("记录版本不合法",400);
        if(footprints.remove(activity,id,version,operator)!=1) throw new ServiceException("记录已变更或不存在，请重新加载",409);
    }
}
