package com.ruoyi.feiying.service;

import java.math.BigDecimal;
import java.util.Collections;
import java.lang.reflect.Field;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.feiying.domain.*;
import com.ruoyi.feiying.mapper.*;
import com.ruoyi.feiying.service.impl.FeiyingAppServiceImpl;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SignupFlowTest {
    FeiyingAppServiceImpl service;
    FyMemberMapper members;
    FySignupMapper signups;
    FyActivityMapper activities;
    FyVehicleMapper vehicles;

    @BeforeEach void setup() throws Exception {
        service = new FeiyingAppServiceImpl();
        inject("signupIdentity", new SignupIdentityService(new MemberIdentityService("")));
        inject("operationsStore", mock(com.ruoyi.feiying.operations.OperationsStore.class));
        members = mock(FyMemberMapper.class); signups = mock(FySignupMapper.class);
        activities = mock(FyActivityMapper.class); vehicles = mock(FyVehicleMapper.class);
        inject("memberMapper", members); inject("signupMapper", signups); inject("activityMapper", activities); inject("vehicleMapper", vehicles);
        FyMember member = new FyMember(); member.setMemberId(1L); member.setStatus("0"); member.setNickName("账号昵称"); member.setPhone("18900000000");
        when(members.selectFyMemberByMemberId(1L)).thenReturn(member);
        FyActivity activity = new FyActivity(); activity.setActivityId(2L); activity.setStatus("0"); activity.setTitle("测试活动"); activity.setPrice(new BigDecimal("100")); activity.setRecruitStatus("招募中"); activity.setCapacity(20); activity.setJoined(0);
        when(activities.selectFyActivityByActivityId(2L)).thenReturn(activity);
        when(activities.increaseJoined(eq(2L), anyInt())).thenReturn(1);
        FyVehicle vehicle = new FyVehicle(); vehicle.setVehicleId(3L); vehicle.setMemberId(1L); vehicle.setName("测试车辆");
        when(vehicles.selectFyVehicleByVehicleId(3L)).thenReturn(vehicle);
        doAnswer(call -> { ((FySignup) call.getArgument(0)).setSignupId(8L); return 1; }).when(signups).insertFySignup(any());
    }
    void inject(String name, Object value) throws Exception { Field f = FeiyingAppServiceImpl.class.getDeclaredField(name); f.setAccessible(true); f.set(service, value); }
    FySignup request(String key) { FySignup s = new FySignup(); s.setActivityId(2L); s.setVehicleId(3L); s.setPeopleNum(2); s.setContactName("实际联系人"); s.setPhone("13800000000"); s.setSignupVersion(1); s.setRequestId(key); return s; }
    FySignup existing() { FySignup s = request("old-key"); s.setSignupId(8L); s.setMemberId(1L); s.setSignupStatus("待付款"); return s; }

    @Test void personalInformationIsRequiredBeforeReservingSeats() {
        FySignup s = request("missing"); s.setContactName(" ");
        assertThrows(ServiceException.class, () -> service.createSignup(1L, s));
        verify(activities, never()).increaseJoined(anyLong(), anyInt()); verify(signups, never()).insertFySignup(any());
    }
    @Test void invalidPhoneIsRejected() {
        FySignup s = request("bad-phone"); s.setPhone("123");
        assertThrows(ServiceException.class, () -> service.createSignup(1L, s));
        verify(signups, never()).insertFySignup(any());
    }
    @Test void confirmedContactAndPeopleAreSavedWithServerCalculatedAmount() {
        FySignup s = request("new-key"); s.setAmount(BigDecimal.ONE);
        FySignup saved = service.createSignup(1L, s);
        assertEquals("实际联系人", saved.getContactName()); assertEquals("13800000000", saved.getPhone());
        assertEquals(new BigDecimal("200"), saved.getAmount()); assertEquals("待付款", saved.getSignupStatus());
        verify(activities).increaseJoined(2L, 2);
    }
    @Test void aNewRequestKeyForTheSameActiveBookingDoesNotReserveAgain() {
        FySignup previous = existing(); when(signups.selectFySignupList(any())).thenReturn(Collections.singletonList(previous));
        assertSame(previous, service.createSignup(1L, request("new-key")));
        verify(members).lockMember(1L); verify(activities, never()).increaseJoined(anyLong(), anyInt()); verify(signups, never()).insertFySignup(any());
    }
    @Test void sameRequestRetryReturnsExistingBooking() {
        FySignup previous = existing(); when(signups.selectFySignupByRequestId("old-key")).thenReturn(previous);
        assertSame(previous, service.createSignup(1L, request("old-key")));
        verify(signups, never()).insertFySignup(any());
    }
    @Test void cancelledBookingDoesNotPreventNewBooking() {
        FySignup previous = existing(); previous.setSignupStatus("已取消");
        when(signups.selectFySignupList(any())).thenReturn(Collections.singletonList(previous));
        assertNotSame(previous, service.createSignup(1L, request("new-key")));
        verify(activities).increaseJoined(2L, 2);
    }
    @Test void signupCapacityRefreshDoesNotOverwriteExplicitAdminClosure() {
        FyActivity activity=activities.selectFyActivityByActivityId(2L);activity.setCapacity(2);
        // Simulate an admin closure becoming visible after the atomic reservation.
        when(activities.countManualRecruitClosure(2L)).thenReturn(1);
        service.createSignup(1L,request("closure-race"));
        verify(activities,never()).updateRecruitStatusAutomatically(any());
        verify(activities,never()).setManualRecruitClosure(anyLong(),anyBoolean());
    }
    @Test void newClientMustSendCompleteRosterAndServerControlsPriceAndVersion() {
        FySignup s = request("family"); s.setSignupVersion(2);
        assertThrows(ServiceException.class, () -> service.createSignup(1L, s));
        SignupCompanion person = new SignupCompanion(); person.setName("孩子"); person.setRelation("子女"); person.setPhone("");
        s.setCompanions(Collections.singletonList(person)); s.setAmount(BigDecimal.ONE); s.setCompanionsVersion(99);
        FySignup saved = service.createSignup(1L, s);
        assertEquals(0, saved.getCompanionsVersion()); assertEquals(new BigDecimal("200"), saved.getAmount());
        assertEquals("孩子", saved.getCompanions().get(0).getName());
    }
    @Test void retryCannotSilentlyAcceptADifferentFamilyRoster() {
        FySignup previous = existing(); when(signups.selectFySignupByRequestId("old-key")).thenReturn(previous);
        FySignup s = request("old-key"); s.setSignupVersion(2);
        SignupCompanion person = new SignupCompanion(); person.setName("配偶"); person.setRelation("配偶"); person.setPhone("");
        s.setCompanions(Collections.singletonList(person));
        assertThrows(ServiceException.class, () -> service.createSignup(1L, s));
        verify(signups, never()).insertFySignup(any());
    }
    @Test void detailIsOnlyVisibleToItsMemberAndNeverExposesAnotherMembersVehicle() {
        FySignup s = existing(); when(signups.selectFySignupBySignupId(8L)).thenReturn(s);
        assertNotNull(service.signupDetail(1L, 8L).get("vehicle"));
        FyVehicle transferred = new FyVehicle(); transferred.setMemberId(9L);
        when(vehicles.selectFyVehicleByVehicleId(3L)).thenReturn(transferred);
        assertNull(service.signupDetail(1L, 8L).get("vehicle"));
        s.setMemberId(9L);
        assertThrows(ServiceException.class, () -> service.signupDetail(1L, 8L));
    }
}
