package com.ruoyi.feiying.operations;

import static com.ruoyi.feiying.operations.OperationsValues.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.lang.reflect.Field;
import org.junit.jupiter.api.Test;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.feiying.domain.FyActivity;
import com.ruoyi.feiying.mapper.FyActivityMapper;
import com.ruoyi.feiying.service.BusinessValidator;
import com.ruoyi.feiying.service.IFyActivityService;
import com.ruoyi.feiying.service.impl.FyActivityServiceImpl;

class ActivityBookingTransactionTest {
    private final FyActivityMapper mapper=mock(FyActivityMapper.class);
    private final OperationsService operations=mock(OperationsService.class);
    private final TripForecastService forecasts=mock(TripForecastService.class);
    private final RecordingTransactionManager tx=new RecordingTransactionManager();
    private IFyActivityService service() throws Exception {
        FyActivityServiceImpl target=new FyActivityServiceImpl();
        inject(target,"fyActivityMapper",mapper);inject(target,"businessValidator",mock(BusinessValidator.class));inject(target,"operationsService",operations);
        inject(target,"tripForecastService",forecasts);
        ProxyFactory proxy=new ProxyFactory(target);
        proxy.addAdvice(new TransactionInterceptor(tx,new AnnotationTransactionAttributeSource()));
        return (IFyActivityService)proxy.getProxy();
    }
    private static void inject(Object target,String name,Object value)throws Exception{Field field=target.getClass().getDeclaredField(name);field.setAccessible(true);field.set(target,value);}
    @Test void tripValidationFailureRollsBackActivityInsert() throws Exception {
        FyActivity activity=new FyActivity();activity.setBookingTrip(map("drive_cents",10000));
        when(mapper.insertFyActivity(activity)).thenAnswer(i->{activity.setActivityId(41L);return 1;});
        when(operations.saveActivityTrip(eq(41L),same(activity.getBookingTrip()),anyString())).thenThrow(new ServiceException("配置无效"));
        IFyActivityService service=service();assertThrows(ServiceException.class,()->service.insertFyActivity(activity));
        assertEquals(1,tx.rolledBack);assertEquals(0,tx.committed);
    }
    @Test void activityAndTripCommitTogether() throws Exception {
        FyActivity activity=new FyActivity();activity.setActivityId(41L);activity.setBookingTrip(map("ride_cents",20000));
        when(mapper.insertFyActivity(activity)).thenReturn(1);
        when(operations.saveActivityTrip(eq(41L),anyMap(),anyString())).thenReturn(map("id",99));
        assertEquals(1,service().insertFyActivity(activity));
        verify(operations).saveActivityTrip(eq(41L),same(activity.getBookingTrip()),anyString());
        assertEquals(1,tx.committed);assertEquals(0,tx.rolledBack);
    }
    @Test void adminClosureIgnoresForgedClientMarkerEvenAtFullCapacity() throws Exception {
        FyActivity activity=new com.fasterxml.jackson.databind.ObjectMapper()
                .configure(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES,false)
                .readValue("{\"activityId\":41,\"recruitStatus\":\"已结束\",\"recruitClosedManually\":false,\"recruit_closed_manually\":0}",FyActivity.class);
        FyActivity current=new FyActivity();current.setActivityId(41L);current.setJoined(20);current.setCapacity(20);current.setRecruitStatus("已结束");
        when(mapper.selectFyActivityForUpdate(41L)).thenReturn(current);when(mapper.updateFyActivity(activity)).thenReturn(1);
        assertEquals(1,service().updateFyActivity(activity));
        verify(mapper).setManualRecruitClosure(41L,true);
    }
    @Test void explicitAdminReopeningClearsManualClosure() throws Exception {
        FyActivity current=new FyActivity();current.setActivityId(41L);current.setJoined(2);current.setRecruitStatus("已结束");
        FyActivity update=new FyActivity();update.setActivityId(41L);update.setRecruitStatus("招募中");
        when(mapper.selectFyActivityForUpdate(41L)).thenReturn(current);when(mapper.updateFyActivity(update)).thenReturn(1);
        assertEquals(1,service().updateFyActivity(update));verify(mapper).setManualRecruitClosure(41L,false);
    }
    @Test void partialAdminEditWithoutStatusPreservesClosureOrigin() throws Exception {
        FyActivity current=new FyActivity();current.setActivityId(41L);current.setJoined(2);current.setRecruitStatus("已结束");
        FyActivity update=new FyActivity();update.setActivityId(41L);update.setTitle("更正标题");
        when(mapper.selectFyActivityForUpdate(41L)).thenReturn(current);when(mapper.updateFyActivity(update)).thenReturn(1);
        assertEquals(1,service().updateFyActivity(update));verify(mapper,never()).setManualRecruitClosure(anyLong(),anyBoolean());
    }
    @Test void creatingAnEndedActivityRecordsExplicitClosure() throws Exception {
        FyActivity activity=new FyActivity();activity.setActivityId(41L);activity.setRecruitStatus("已结束");
        when(mapper.insertFyActivity(activity)).thenReturn(1);
        assertEquals(1,service().insertFyActivity(activity));verify(mapper).setManualRecruitClosure(41L,true);
    }
    @Test void publishingForecastWithoutTripEditsStillSynchronizes() throws Exception {
        FyActivity activity=new FyActivity();activity.setActivityId(41L);
        when(mapper.insertFyActivity(activity)).thenReturn(1);
        service().insertFyActivity(activity);
        verify(forecasts).synchronize(eq(41L),isNull(),anyString());
    }
    @Test void editorialPatchNeverWritesTripsOrGeneratesForecasts() throws Exception {
        FyActivity content=new FyActivity();content.setActivityId(41L);content.setTitle("活动图文");
        when(mapper.updateFyActivity(content)).thenReturn(1);
        assertEquals(1,service().updateActivityContent(content));
        verifyNoInteractions(operations,forecasts);
        verify(mapper,never()).setManualRecruitClosure(anyLong(),anyBoolean());
    }
    @Test void publishingUsesTheTripSavedInTheSameTransaction() throws Exception {
        FyActivity activity=new FyActivity();activity.setActivityId(41L);activity.setBookingTrip(map("drive_cents",10000));
        when(mapper.insertFyActivity(activity)).thenReturn(1);
        when(operations.saveActivityTrip(eq(41L),anyMap(),anyString())).thenReturn(map("id",99));
        service().insertFyActivity(activity);
        verify(forecasts).synchronize(eq(41L),eq(99L),anyString());
    }
    @Test void forecastFailureRollsBackPublication() throws Exception {
        FyActivity activity=new FyActivity();activity.setActivityId(41L);
        when(mapper.insertFyActivity(activity)).thenReturn(1);
        when(forecasts.synchronize(eq(41L),isNull(),anyString())).thenThrow(new ServiceException("模板无效"));
        assertThrows(ServiceException.class,()->service().insertFyActivity(activity));
        assertEquals(1,tx.rolledBack);assertEquals(0,tx.committed);
    }
    private static class RecordingTransactionManager extends AbstractPlatformTransactionManager {
        int committed,rolledBack;
        protected Object doGetTransaction(){return new Object();}
        protected void doBegin(Object tx,TransactionDefinition definition){}
        protected void doCommit(DefaultTransactionStatus status){committed++;}
        protected void doRollback(DefaultTransactionStatus status){rolledBack++;}
    }
}
