package com.ruoyi.feiying.operations;
import static com.ruoyi.feiying.operations.OperationsValues.*;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import com.ruoyi.common.exception.ServiceException;
class TripRulesTest {
    @Test void switchingLegacyRewardsToPercentageOnlyAppliesToNewBookings(){
        Map<String,Object> base=map("version",1,"referral_fixed_cents",500,TripRules.NEW_BOOKING_REFERRAL_BPS,125);
        Map<String,Object> trip=map("rules_json",json(base),"drive_cents",168000,"ride_cents",168000);
        Map<String,Object> historical=TripRules.referralRulesForBooking(base,map("rules_snapshot",json(map("version",1))));
        assertEquals(1,number(historical,"version"));
        Map<String,Object> snapshot=TripRules.bookingRules(trip);
        Map<String,Object> current=TripRules.referralRulesForBooking(base,map("rules_snapshot",json(snapshot)));
        assertEquals(125,number(current,"referral_bps"));
        assertEquals(0,number(current,"referral_fixed_cents"));
        assertTrue(number(current,"version")>=2);
        assertEquals(500,number(TripRules.read(trip),"referral_fixed_cents"));
    }
    @Test void legacyAndSharedTripsRetainOnePersonLimit(){
        Map<String,Object> t=map("capacity",6);
        assertDoesNotThrow(()->TripRules.requireCapacity(t,"RIDE",2,4,0));
        assertThrows(ServiceException.class,()->TripRules.requireCapacity(t,"DRIVE",3,4,4));
        assertEquals("SHARED",TripRules.normalize(map()).get("quota_mode"));
    }
    @Test void splitModesCannotBorrowEachOthersPlaces(){
        Map<String,Object> t=map("capacity",10,"rules_json",json(map("quota_mode","SPLIT","drive_capacity",6,"ride_capacity",4)));
        assertDoesNotThrow(()->TripRules.requireCapacity(t,"DRIVE",2,5,4));
        assertThrows(ServiceException.class,()->TripRules.requireCapacity(t,"DRIVE",3,5,4));
        assertThrows(ServiceException.class,()->TripRules.requireCapacity(t,"RIDE",2,5,3));
    }
    @Test void zeroModeCapacityClosesOnlyThatMode(){
        Map<String,Object> r=TripRules.normalize(map("quota_mode","SPLIT","drive_capacity",0,"ride_capacity",5,"capacity",5));
        Map<String,Object> t=map("capacity",5,"rules_json",json(r));
        assertThrows(ServiceException.class,()->TripRules.requireCapacity(t,"DRIVE",1,0,0));
        assertDoesNotThrow(()->TripRules.requireCapacity(t,"RIDE",5,0,0));
    }
    @Test void splitConfigurationRequiresExactValidTotals(){
        for(Map<String,Object> b:Arrays.asList(
            map("quota_mode","OTHER"),
            map("quota_mode","SPLIT","drive_capacity",1,"ride_capacity",2,"capacity",4),
            map("quota_mode","SPLIT","drive_capacity",0,"ride_capacity",0,"capacity",0),
            map("quota_mode","SPLIT","drive_capacity",1.5,"ride_capacity",2,"capacity",3),
            map("quota_mode","SPLIT","drive_capacity",-1,"ride_capacity",2,"capacity",1)))
            assertThrows(ServiceException.class,()->TripRules.normalize(b));
    }
    private Map<String,Object> trip(String day){return map("start_at",day+" 09:00:00","drive_cents",10000,"ride_cents",10000,"rules_json",json(map("child_age",12,"child_bps",5000)));}
    @Test void exactTwelfthBirthdayIsAdult(){List<Map<String,Object>> people=Arrays.asList(map("birthday","2015-01-02"),map("birthday","2015-01-03"));assertEquals(15000,TripRules.gross(10000,people,trip("2027-01-02")));assertEquals(false,people.get(0).get("child"));assertEquals(true,people.get(1).get("child"));}
    @Test void roundsPerPersonAndNotWholeFamily(){Map<String,Object> t=trip("2027-01-02");t.put("drive_cents",101);t.put("ride_cents",100);assertEquals(102,TripRules.gross(100,Arrays.asList(map("birthday","2020-01-01"),map("birthday","2020-01-02")),t));}
    @Test void tripsWithoutChildRulesAlsoUseHighestAdultHalfForNewBookings(){assertEquals(5000,TripRules.gross(8000,Arrays.asList(map("birthday","2020-01-01")),map("start_at","2027-01-02 09:00:00","drive_cents",10000,"ride_cents",8000)));}
    @Test void bothModesCharge14900ForChildrenWhileAdultsKeepTheirModePrice(){
        Map<String,Object> t=trip("2027-01-02");t.put("drive_cents",2980000);t.put("ride_cents",2680000);
        for(long adult:new long[]{2980000,2680000}){
            List<Map<String,Object>> people=Arrays.asList(map("birthday","1990-01-01"),map("birthday","2020-01-01"));
            assertEquals(adult+1490000,TripRules.gross(adult,people,t));
            assertEquals(1490000L,people.get(1).get("price_cents"));
        }
        t.put("drive_cents",2680000);t.put("ride_cents",2980000);assertEquals(1490000,TripRules.childPrice(t));
    }
    @Test void oldDiscountSettingsCannotOverrideTheFixedHalfPrice(){
        Map<String,Object> t=trip("2027-01-02");t.put("rules_json",json(map("child_bps",3000)));
        assertEquals(5000,TripRules.gross(10000,Arrays.asList(map("birthday","2020-01-01")),t));
        assertEquals(5000,TripRules.normalize(map("child_bps",3000)).get("child_bps"));
    }
    @Test void zeroAndEqualAdultPricesAreSupported(){
        assertEquals(0,TripRules.childPrice(map("drive_cents",0,"ride_cents",0)));
        assertEquals(1490000,TripRules.childPrice(map("drive_cents",0,"ride_cents",2980000)));
        assertEquals(1490000,TripRules.childPrice(map("drive_cents",2980000,"ride_cents",2980000)));
    }
    @Test void existingBookingSnapshotKeepsItsOriginalChildPriceWhenEdited(){
        Map<String,Object> t=trip("2027-01-02");t.put("drive_cents",2980000);t.put("ride_cents",2680000);
        List<Map<String,Object>> people=Arrays.asList(map("birthday","2020-01-01"));
        assertEquals(1340000,TripRules.grossForBooking(2680000,people,t,map("child_age",12,"child_bps",5000)));
        assertEquals(2680000,TripRules.grossForBooking(2680000,people,t,map()));
        Map<String,Object> snapshot=TripRules.bookingRules(t);t.put("drive_cents",4000000);
        assertEquals(1490000,TripRules.grossForBooking(2680000,people,t,snapshot));
    }
    @Test void refundCannotBeEnabledWithoutPublishedTerms(){assertThrows(ServiceException.class,()->TripRules.normalize(map("refund_enabled",true)));}
    @Test void coordinatesMustBePairAndFinite(){assertThrows(ServiceException.class,()->TripRules.normalize(map("gather_lat",30)));assertThrows(ServiceException.class,()->TripRules.coordinate(map("lat","NaN"),"lat",90));}
    @Test void birthdayAfterDepartureRejected(){assertThrows(ServiceException.class,()->TripRules.gross(10000,Arrays.asList(map("birthday","2030-01-01")),trip("2027-01-02")));}
}
