package com.ruoyi.feiying.service;

import java.util.*;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.feiying.domain.FyActivity;
import com.ruoyi.feiying.domain.dto.FootprintRequest;
import com.ruoyi.feiying.mapper.*;

class FootprintServiceTest {
    FootprintMapper mapper; FyActivityMapper activities; FootprintService service; FyActivity activity;
    FootprintRequest body() { FootprintRequest b=new FootprintRequest();b.title="记录";b.content="现场内容";b.requestId="request-0001";return b; }
    @BeforeEach void setup() {
        mapper=mock(FootprintMapper.class);activities=mock(FyActivityMapper.class);service=new FootprintService(mapper,activities);
        activity=new FyActivity();activity.setStatus("0");
        when(activities.selectFyActivityByActivityId(1L)).thenReturn(activity);when(activities.selectFyActivityForUpdate(1L)).thenReturn(activity);
    }
    /**
     * 让一次 create 走完"新请求"分支。
     * Mockito 对返回 Map 的方法默认给空 Map 而不是 null，不显式打桩的话
     * create() 会一直落到"请求标识已使用"，成功路径根本跑不到。
     */
    void stubFreshRequest() {
        Map<String,Object> saved=new HashMap<>();saved.put("footprintId",9L);saved.put("delFlag","0");
        when(mapper.byRequest(anyLong(),anyString())).thenReturn(null).thenReturn(saved);
    }
    @Test void uploadedChineseFileNameIsAccepted() {
        // 后台 /common/upload 保留原始文件名，运营上传"现场照片.png"必须能存
        stubFreshRequest();
        FootprintRequest b=body();b.image="/profile/upload/2026/09/14/现场照片_20260914.png";
        service.create(1L,b,"admin");
        verify(mapper).create(eq(1L),same(b),eq("admin"));
        assertEquals("/profile/upload/2026/09/14/现场照片_20260914.png",b.image);
    }
    @Test void bundledAssetStillAccepted() {
        stubFreshRequest();
        FootprintRequest b=body();b.image="/static/images/desert-car.jpg";
        assertDoesNotThrow(()->service.create(1L,b,"admin"));
        verify(mapper).create(eq(1L),same(b),eq("admin"));
    }
    @Test void blankImageIsNormalizedToEmpty() {
        stubFreshRequest();
        FootprintRequest b=body();b.image="   ";
        service.create(1L,b,"admin");
        assertEquals("",b.image);
    }
    @Test void freeTextImageRejectedWithoutLeakingRegex() {
        FootprintRequest b=body();b.image="随便写的";
        ServiceException error=assertThrows(ServiceException.class,()->service.create(1L,b,"admin"));
        // 旧实现用 @Pattern，报错会把正则原文甩给运营
        assertFalse(error.getMessage().contains("regexp"),error.getMessage());
        assertFalse(error.getMessage().contains("["),error.getMessage());
        verify(mapper,never()).create(anyLong(),any(),anyString());
    }
    @Test void updateAlsoValidatesImage() {
        FootprintRequest b=body();b.version=0;b.image="http://example.com/a.png";
        assertThrows(ServiceException.class,()->service.update(1L,5L,b,"admin"));
        verify(mapper,never()).update(anyLong(),anyLong(),any(),anyString());
    }
    @Test void invalidPaginationRejected() { for(int page:new int[]{0,-1,100001})assertThrows(ServiceException.class,()->service.list(1L,true,page,10));assertThrows(ServiceException.class,()->service.list(1L,true,1,21)); }
    @Test void hiddenParentNotPublic() {activity.setStatus("1");assertThrows(ServiceException.class,()->service.list(1L,true,1,10));verify(mapper,never()).list(anyLong(),anyBoolean(),anyInt(),anyInt());}
    @Test void missingParentCannotCreate() {assertThrows(ServiceException.class,()->service.create(2L,body(),"admin"));verify(mapper,never()).create(anyLong(),any(),anyString());}
    @Test void publicQueryFiltersDrafts() {service.list(1L,true,2,10);verify(mapper).list(1L,true,10,10);}
    @Test void repeatCreateDoesNotInsert() {FootprintRequest b=body();Map<String,Object> old=new HashMap<>();old.put("delFlag","0");old.put("title",b.title);old.put("content",b.content);old.put("image",b.image);old.put("status",b.status);when(mapper.byRequest(1L,b.requestId)).thenReturn(old);service.create(1L,b,"admin");verify(mapper,never()).create(anyLong(),any(),anyString());}
    @Test void repeatDifferentContentRejected() {Map<String,Object> old=new HashMap<>();old.put("delFlag","0");old.put("title","other");when(mapper.byRequest(1L,"request-0001")).thenReturn(old);assertThrows(ServiceException.class,()->service.create(1L,body(),"admin"));}
    @Test void staleWriteRejected() {FootprintRequest b=body();b.version=0;assertThrows(ServiceException.class,()->service.update(1L,5L,b,"admin"));}
    @Test void staleDeleteRejected() {assertThrows(ServiceException.class,()->service.remove(1L,5L,0,"admin"));}
    @Test void missingVersionRejected() {assertThrows(ServiceException.class,()->service.update(1L,5L,body(),"admin"));verify(mapper,never()).update(anyLong(),anyLong(),any(),anyString());}
}
