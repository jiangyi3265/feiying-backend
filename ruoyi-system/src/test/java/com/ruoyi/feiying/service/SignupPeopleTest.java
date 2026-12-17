package com.ruoyi.feiying.service;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.feiying.domain.*;
import com.ruoyi.feiying.domain.dto.AppSignupPeopleRequest;
import com.ruoyi.feiying.mapper.*;
import com.ruoyi.feiying.service.impl.FeiyingAppServiceImpl;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SignupPeopleTest
{
    FeiyingAppServiceImpl service;
    FyMemberMapper members;
    FySignupMapper signups;
    FyActivityMapper activities;
    FySignup signup;
    FyActivity activity;

    @BeforeEach void setup() throws Exception
    {
        service = new FeiyingAppServiceImpl();
        inject("signupIdentity", new SignupIdentityService(new MemberIdentityService("")));
        members = mock(FyMemberMapper.class); signups = mock(FySignupMapper.class); activities = mock(FyActivityMapper.class);
        when(signups.selectSignupPaymentIdForUpdate(anyLong())).thenReturn(null);
        inject("memberMapper", members); inject("signupMapper", signups); inject("activityMapper", activities);
        FyMember member = new FyMember(); member.setMemberId(1L); member.setStatus("0");
        when(members.selectFyMemberByMemberId(1L)).thenReturn(member);
        signup = new FySignup(); signup.setSignupId(8L); signup.setMemberId(1L); signup.setActivityId(2L);
        signup.setPeopleNum(2); signup.setAmount(new BigDecimal("199.98")); signup.setSignupStatus("待付款");
        when(signups.selectFySignupForUpdate(8L)).thenReturn(signup);
        when(signups.updateFySignup(any())).thenReturn(1);
        activity = new FyActivity(); activity.setActivityId(2L); activity.setStatus("0"); activity.setRecruitStatus("招募中");
        activity.setJoined(2); activity.setCapacity(20); activity.setPrice(new BigDecimal("999"));
        when(activities.selectFyActivityForUpdate(2L)).thenReturn(activity);
        when(activities.increaseJoined(eq(2L), anyInt())).thenReturn(1);
        when(activities.decreaseJoined(eq(2L), anyInt())).thenReturn(1);
    }

    void inject(String name, Object value) throws Exception
    {
        Field f = FeiyingAppServiceImpl.class.getDeclaredField(name); f.setAccessible(true); f.set(service, value);
    }
    AppSignupPeopleRequest request(int people)
    {
        AppSignupPeopleRequest r = new AppSignupPeopleRequest(); r.setPeopleNum(people); r.setExpectedPeopleNum(2); r.setExpectedAmount(new BigDecimal("199.98")); return r;
    }
    FySignup save(AppSignupPeopleRequest body) { return service.updateSignupPeople(1L, 8L, body); }
    void unchanged() { verify(signups, never()).updateFySignup(any()); verify(activities, never()).increaseJoined(anyLong(), anyInt()); verify(activities, never()).decreaseJoined(anyLong(), anyInt()); }

    @Test void addsOnlyExtraSeatsAndKeepsOriginalUnitPriceAndIdentity()
    {
        FySignup result = save(request(3));
        assertEquals(8L, result.getSignupId()); assertEquals(3, result.getPeopleNum()); assertEquals(new BigDecimal("299.97"), result.getAmount());
        verify(activities).increaseJoined(2L, 1);
        ArgumentCaptor<FySignup> update = ArgumentCaptor.forClass(FySignup.class); verify(signups).updateFySignup(update.capture());
        assertNull(update.getValue().getMemberId()); assertNull(update.getValue().getSignupStatus()); assertNull(update.getValue().getVehicleId());
        verify(signups, never()).insertFySignup(any());
    }
    @Test void decreasingReleasesOnlyRemovedSeats()
    {
        assertEquals(new BigDecimal("99.99"), save(request(1)).getAmount()); verify(activities).decreaseJoined(2L, 1);
    }
    @Test void repeatAfterLostResponseDoesNotReserveAgain()
    {
        AppSignupPeopleRequest body = request(3); save(body); save(body);
        verify(activities, times(1)).increaseJoined(2L, 1); verify(signups, times(1)).updateFySignup(any());
    }
    @Test void anotherMemberCannotEdit()
    {
        signup.setMemberId(9L); assertThrows(ServiceException.class, () -> save(request(3))); unchanged();
    }
    @Test void preparedOnlinePaymentLocksRosterAndAmount()
    {
        when(signups.selectSignupPaymentIdForUpdate(8L)).thenReturn(1L);
        ServiceException failure = assertThrows(ServiceException.class, () -> save(request(3)));
        assertEquals(409, failure.getCode()); unchanged();
    }
    @Test void missingBookingCannotEdit()
    {
        when(signups.selectFySignupForUpdate(8L)).thenReturn(null); assertThrows(ServiceException.class, () -> save(request(3))); unchanged();
    }
    @ParameterizedTest @ValueSource(strings = {"进行中", "已完成", "已取消"})
    void onlyUnpaidBookingCanChange(String status)
    {
        signup.setSignupStatus(status); assertThrows(ServiceException.class, () -> save(request(3))); unchanged();
    }
    @ParameterizedTest @ValueSource(ints = {0, 9, -1})
    void boundsAreEnforced(int count)
    {
        assertThrows(ServiceException.class, () -> save(request(count))); unchanged();
    }
    @Test void staleCountOrAmountNeedsReload()
    {
        AppSignupPeopleRequest count = request(3); count.setExpectedPeopleNum(1);
        assertEquals(409, assertThrows(ServiceException.class, () -> save(count)).getCode());
        AppSignupPeopleRequest amount = request(3); amount.setExpectedAmount(BigDecimal.ONE);
        assertEquals(409, assertThrows(ServiceException.class, () -> save(amount)).getCode()); unchanged();
    }
    @Test void capacityFailureCannotUpdateBooking()
    {
        when(activities.increaseJoined(2L, 1)).thenReturn(0);
        assertThrows(ServiceException.class, () -> save(request(3))); verify(signups, never()).updateFySignup(any());
    }
    @Test void closedActivityCannotGainPeopleAndReducingDoesNotReopenIt()
    {
        when(activities.countManualRecruitClosure(2L)).thenReturn(1);
        activity.setRecruitStatus("已结束"); assertThrows(ServiceException.class, () -> save(request(3))); unchanged();
        save(request(1)); verify(activities).decreaseJoined(2L, 1); verify(activities, never()).updateRecruitStatusAutomatically(any());
    }
    @Test void fullManuallyClosedActivityStaysClosedWhenCompanionsAreRemoved()
    {
        activity.setCapacity(2);activity.setRecruitStatus("已结束");
        when(activities.countManualRecruitClosure(2L)).thenReturn(1);
        save(request(1));verify(activities).decreaseJoined(2L,1);verify(activities,never()).updateRecruitStatusAutomatically(any());
    }
    @Test void automaticallyFullActivityReopensWhenCompanionsAreRemoved()
    {
        activity.setCapacity(2);activity.setRecruitStatus("已结束");
        save(request(1));verify(activities).decreaseJoined(2L,1);
        verify(activities).updateRecruitStatusAutomatically(argThat(a->"即将满员".equals(a.getRecruitStatus())));
    }
    @Test void offShelfActivityCannotChange()
    {
        activity.setStatus("1"); assertThrows(ServiceException.class, () -> save(request(3))); unchanged();
    }
    @Test void malformedLegacyAmountIsNeverRoundedIntoNewTariff()
    {
        signup.setAmount(new BigDecimal("0.01")); AppSignupPeopleRequest r = request(3); r.setExpectedAmount(new BigDecimal("0.01"));
        assertThrows(ServiceException.class, () -> save(r)); unchanged();
    }
    @Test void zeroPriceActivityStaysFree()
    {
        signup.setAmount(BigDecimal.ZERO); AppSignupPeopleRequest r = request(3); r.setExpectedAmount(BigDecimal.ZERO);
        assertEquals(new BigDecimal("0.00"), save(r).getAmount());
    }
    @Test void failedSaveThrowsToRollBackSeatChange()
    {
        when(signups.updateFySignup(any())).thenReturn(0); assertThrows(ServiceException.class, () -> save(request(3)));
    }

    SignupCompanion person(String name, String relation, String phone)
    {
        SignupCompanion person = new SignupCompanion(); person.setName(name); person.setRelation(relation); person.setPhone(phone); return person;
    }
    AppSignupPeopleRequest roster(SignupCompanion... people)
    {
        AppSignupPeopleRequest body = request(people.length + 1);
        body.setCompanions(java.util.Arrays.asList(people)); body.setExpectedCompanionsVersion(0); return body;
    }
    @Test void familyRosterReservesSeatsAndChildNeedsNoPhone()
    {
        AppSignupPeopleRequest body = roster(person(" 家人甲 ", "配偶", "13800000001"), person("孩子乙", "子女", ""));
        FySignup result = save(body);
        assertEquals(3, result.getPeopleNum()); assertEquals(new BigDecimal("299.97"), result.getAmount());
        assertEquals("家人甲", result.getCompanions().get(0).getName()); assertEquals("", result.getCompanions().get(1).getPhone());
        assertEquals(1, result.getCompanionsVersion()); verify(activities).increaseJoined(2L, 1);
        save(body); verify(signups, times(1)).updateFySignup(any());
    }
    @Test void legacyRosterCanBeCompletedWithoutReservingSeatsAgain()
    {
        FySignup result = save(roster(person("长辈甲", "长辈", "")));
        assertEquals(2, result.getPeopleNum()); assertEquals(new BigDecimal("199.98"), result.getAmount());
        assertEquals("长辈甲", result.getCompanions().get(0).getName());
        verify(activities, never()).increaseJoined(anyLong(), anyInt()); verify(activities, never()).decreaseJoined(anyLong(), anyInt());
    }
    @Test void sameCountRosterEditsRequireFreshVersion()
    {
        save(roster(person("长辈甲", "长辈", "")));
        AppSignupPeopleRequest stale = roster(person("长辈乙", "长辈", ""));
        assertEquals(409, assertThrows(ServiceException.class, () -> save(stale)).getCode());
        assertEquals("长辈甲", signup.getCompanions().get(0).getName());
        stale.setExpectedCompanionsVersion(1); save(stale);
        assertEquals("长辈乙", signup.getCompanions().get(0).getName()); assertEquals(2, signup.getCompanionsVersion());
    }
    @Test void oldClientCannotChangeCountAndDiscardSavedNames()
    {
        save(roster(person("副驾甲", "副驾", "")));
        assertThrows(ServiceException.class, () -> save(request(3)));
        assertEquals(2, signup.getPeopleNum()); assertEquals(1, signup.getCompanions().size());
    }
    @Test void invalidNamesRelationsPhonesAndMismatchedCountAreRejectedBeforeSeatsChange()
    {
        assertThrows(ServiceException.class, () -> save(roster(person(" ", "子女", ""))));
        assertThrows(ServiceException.class, () -> save(roster(person("孩子", "未知关系", ""))));
        assertThrows(ServiceException.class, () -> save(roster(person("孩子", "子女", "123"))));
        assertThrows(ServiceException.class, () -> save(roster((SignupCompanion) null)));
        AppSignupPeopleRequest mismatch = roster(person("孩子", "子女", "")); mismatch.setPeopleNum(1);
        assertThrows(ServiceException.class, () -> save(mismatch)); unchanged();
    }
    @Test void removeAllCompanionsPersistsEmptyRosterAndReleasesSeats()
    {
        FySignup result = save(roster());
        assertTrue(result.getCompanions().isEmpty()); assertEquals(1, result.getPeopleNum());
        verify(activities).decreaseJoined(2L, 1);
    }
}
