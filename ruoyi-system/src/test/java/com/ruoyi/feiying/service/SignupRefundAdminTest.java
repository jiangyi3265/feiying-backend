package com.ruoyi.feiying.service;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import org.junit.jupiter.api.*;
import org.springframework.test.util.ReflectionTestUtils;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.feiying.domain.FySignup;
import com.ruoyi.feiying.domain.FyActivity;
import com.ruoyi.feiying.mapper.*;
import com.ruoyi.feiying.service.impl.FySignupServiceImpl;
class SignupRefundAdminTest {
    FySignupMapper mapper;FyActivityMapper activities;FySignupServiceImpl service;FySignup current;
    @BeforeEach void setup(){mapper=mock(FySignupMapper.class);activities=mock(FyActivityMapper.class);service=new FySignupServiceImpl();ReflectionTestUtils.setField(service,"fySignupMapper",mapper);ReflectionTestUtils.setField(service,"fyActivityMapper",activities);current=new FySignup();current.setSignupId(8L);current.setActivityId(10L);current.setSignupStatus("进行中");when(mapper.selectFySignupForUpdate(8L)).thenReturn(current);when(mapper.selectSignupPaymentIdForUpdate(8L)).thenReturn(2L);}
    FySignup change(String status){FySignup s=new FySignup();s.setSignupId(8L);s.setSignupStatus(status);return s;}
    @Test void pendingRefundBlocksCompletion(){when(mapper.countPendingRefund(8L)).thenReturn(1);assertThrows(ServiceException.class,()->service.updateFySignup(change("已完成")));verify(mapper,never()).updateFySignup(any());verifyNoInteractions(activities);}
    @Test void paidSignupWithoutRefundCanComplete(){when(mapper.updateFySignup(any())).thenReturn(1);assertEquals(1,service.updateFySignup(change("已完成")));}
    @Test void refundStatesCannotBeForgedForOfflineSignup(){when(mapper.selectSignupPaymentIdForUpdate(8L)).thenReturn(null);for(String s:new String[]{"退款中","已退款"})assertThrows(ServiceException.class,()->service.updateFySignup(change(s)));verify(mapper,never()).updateFySignup(any());}
    @Test void refundRecordAllowsContactCorrectionWithoutChangingFinancialState(){current.setSignupStatus("已退款");when(mapper.updateFySignup(any())).thenReturn(1);FySignup update=change("已退款");update.setContactName("更正联系人");assertEquals(1,service.updateFySignup(update));verifyNoInteractions(activities);}
    void offlineEndedActivity(int capacity){when(mapper.selectSignupPaymentIdForUpdate(8L)).thenReturn(null);current.setPeopleNum(2);FyActivity a=new FyActivity();a.setActivityId(10L);a.setJoined(0);a.setCapacity(capacity);a.setStatus("0");a.setRecruitStatus("已结束");when(activities.selectFyActivityByActivityId(10L)).thenReturn(a);}
    @Test void offlineCancellationKeepsManualClosure(){offlineEndedActivity(20);when(activities.countManualRecruitClosure(10L)).thenReturn(1);service.updateFySignup(change("已取消"));verify(activities).decreaseJoined(10L,2);verify(activities,never()).updateRecruitStatusAutomatically(any());}
    @Test void offlineDeletionKeepsManualClosure(){offlineEndedActivity(20);when(activities.countManualRecruitClosure(10L)).thenReturn(1);service.deleteFySignupBySignupId(8L);verify(activities).decreaseJoined(10L,2);verify(activities,never()).updateRecruitStatusAutomatically(any());}
    @Test void deletingAlreadyCancelledSignupDoesNotChangeActivity(){offlineEndedActivity(20);current.setSignupStatus("已取消");service.deleteFySignupBySignupId(8L);verifyNoInteractions(activities);}
    @Test void offlineCancellationReopensCapacityClosure(){offlineEndedActivity(2);service.updateFySignup(change("已取消"));verify(activities).updateRecruitStatusAutomatically(argThat(a->"即将满员".equals(a.getRecruitStatus())));}
    @Test void offlineCancellationKeepsManualClosureEvenWhenPreviouslyFull(){offlineEndedActivity(2);when(activities.countManualRecruitClosure(10L)).thenReturn(1);service.updateFySignup(change("已取消"));verify(activities).decreaseJoined(10L,2);verify(activities,never()).updateRecruitStatusAutomatically(any());}
    @Test void offlineDeletionKeepsManualClosureEvenWhenPreviouslyFull(){offlineEndedActivity(2);when(activities.countManualRecruitClosure(10L)).thenReturn(1);service.deleteFySignupBySignupId(8L);verify(activities).decreaseJoined(10L,2);verify(activities,never()).updateRecruitStatusAutomatically(any());}
}
