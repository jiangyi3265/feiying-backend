package com.ruoyi.web.controller.app;
import static com.ruoyi.feiying.operations.OperationsValues.*;
import java.util.*;
import javax.servlet.http.*;
import org.springframework.web.bind.annotation.*;
import com.ruoyi.common.annotation.Anonymous;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.feiying.operations.*;
import com.ruoyi.feiying.service.AppTokenService;

@Anonymous @RestController @RequestMapping("/app/operations")
public class AppOperationsController {
    private final OperationsService service;private final OperationsPayments payment;private final AppTokenService tokens;
    public AppOperationsController(OperationsService service,OperationsPayments payment,AppTokenService tokens){this.service=service;this.payment=payment;this.tokens=tokens;}
    private long member(){return tokens.currentMemberId();}
    private AjaxResult ok(Object value){return AjaxResult.success(value);}
    @GetMapping("/trips") public AjaxResult trips(@RequestParam(required=false) Long activityId){return ok(service.trips(activityId));}
    @GetMapping("/trips/{id}") public AjaxResult trip(@PathVariable long id){return ok(service.trip(id));}
    @GetMapping("/reviews") public AjaxResult reviews(@RequestParam long activityId){return ok(service.publicReviews(activityId));}
    @GetMapping("/signup-payments/{id}") public AjaxResult signupPayment(@PathVariable long id,HttpServletResponse response){response.setHeader("Cache-Control","no-store");return ok(service.signupPayment(member(),id));}
    @PostMapping("/signup-payments/{id}/refund") public AjaxResult signupRefund(@PathVariable long id,@RequestBody Map<String,Object> body){return ok(service.requestSignupRefund(member(),id,body));}
    @GetMapping("/channels") public AjaxResult channels(){return ok(payment.status());}
    @GetMapping("/features") public AjaxResult features(){return ok(service.features());}
    @GetMapping("/bookings") public AjaxResult bookings(@RequestParam(defaultValue="ALL") String status){return ok(service.bookings(member(),status));}
    @GetMapping("/booking-participants") public AjaxResult bookingParticipants(HttpServletResponse response){response.setHeader("Cache-Control","no-store");return ok(service.bookingParticipants(member()));}
    @PostMapping("/bookings") public AjaxResult create(@RequestBody Map<String,Object> b){return ok(service.createBooking(member(),b));}
    @GetMapping("/bookings/{id}") public AjaxResult booking(@PathVariable long id,HttpServletResponse response){response.setHeader("Cache-Control","no-store");return ok(service.booking(member(),id));}
    @PostMapping("/bookings/{id}/review") public AjaxResult review(@PathVariable long id,@RequestBody Map<String,Object> b){service.review(member(),id,b);return ok(null);}
    @PostMapping("/bookings/{id}/contract") public AjaxResult contract(@PathVariable long id,@RequestBody Map<String,Object> b){service.acknowledge(member(),id,string(b,"hash",64,64));return ok(null);}
    @PostMapping("/payments/{kind}/{id}") public AjaxResult pay(@PathVariable String kind,@PathVariable long id){return ok(payment.prepare(member(),kind,id));}
    @PostMapping("/payments/{kind}/{id}/refresh") public AjaxResult refresh(@PathVariable String kind,@PathVariable long id){return ok(payment.refresh(member(),kind,id));}
    @PostMapping("/payments/{kind}/{id}/cancel") public AjaxResult cancel(@PathVariable String kind,@PathVariable long id){payment.cancel(member(),kind,id);return ok(null);}
    @PostMapping("/payments/{kind}/{id}/balance") public AjaxResult balance(@PathVariable String kind,@PathVariable long id){service.balancePayment(member(),kind,id);return ok(null);}
    @GetMapping("/benefits") public AjaxResult benefits(){return ok(service.benefits(member()));}
    @PostMapping("/membership") public AjaxResult purchase(@RequestBody Map<String,Object> b){return ok(service.purchase(member(),b));}
    @GetMapping("/coupons") public AjaxResult coupons(){return ok(service.coupons(member()));}
    @PostMapping("/coupons/{id}/convert") public AjaxResult convert(@PathVariable long id){service.convertCoupon(member(),id);return ok(null);}
    @GetMapping("/wallet") public AjaxResult wallet(){return ok(service.wallet(member()));}
    @PostMapping("/payouts") public AjaxResult payout(@RequestBody Map<String,Object> b){return ok(payment.requestPayout(member(),b));}
    @GetMapping("/payouts/{id}/confirmation") public AjaxResult confirm(@PathVariable long id){return ok(payment.confirmTransfer(member(),id));}
    @GetMapping("/notices") public AjaxResult notices(){return ok(service.notices(member()));}
    @PostMapping("/notices/{id}/read") public AjaxResult read(@PathVariable long id){service.readNotice(member(),id);return ok(null);}
    @PostMapping("/share/{activity}") public AjaxResult share(@PathVariable long activity){return ok(service.share(member(),activity));}
    @PostMapping("/share/{activity}/visit") public AjaxResult visit(@PathVariable long activity,@RequestBody Map<String,Object> b){service.shareVisit(member(),number(b,"referrer_id"),activity,string(b,"share_request_id",0,64));return ok(null);}
    @PostMapping("/share/{activity}/track") public AjaxResult track(@PathVariable long activity,@RequestBody Map<String,Object> b){service.trackShare(member(),activity,b);return ok(null);}
    @GetMapping("/invitation/store/{id}") public AjaxResult invitationStore(@PathVariable long id){return ok(service.invitationStore(id));}
    @GetMapping("/invitation") public AjaxResult invitation(@RequestParam(required=false) Long storeId){return ok(service.invitation(member(),storeId));}
    @PostMapping("/invitation/track") public AjaxResult trackInvitation(@RequestBody Map<String,Object> b){service.trackInvitation(member(),b);return ok(null);}
    @PostMapping("/invitation/visit") public AjaxResult visitInvitation(@RequestBody Map<String,Object> b){service.invitationVisit(member(),b);return ok(null);}
    @GetMapping("/promotion") public AjaxResult promotion(){return ok(service.promotion(member()));}
    @GetMapping("/leader") public AjaxResult leader(){return ok(service.leader(member()));}
    @PostMapping("/leader/apply") public AjaxResult apply(@RequestBody Map<String,Object> b){service.applyLeader(member(),b);return ok(null);}
    @PostMapping("/leader/proposals") public AjaxResult proposal(@RequestBody Map<String,Object> b){return ok(service.submitProposal(member(),b));}
    @GetMapping("/leader/trips/{id}") public AjaxResult leaderTrip(@PathVariable long id,HttpServletResponse response){response.setHeader("Cache-Control","no-store");return ok(service.leaderTrip(member(),id));}
    @PostMapping("/leader/trips/{id}/form") public AjaxResult form(@PathVariable long id,@RequestBody Map<String,Object> b){service.form(id,member(),string(b,"reason",2,200),true);return ok(null);}
    @PostMapping("/leader/trips/{id}/complete") public AjaxResult complete(@PathVariable long id){long user=member();service.completeTrip(id,user,"leader:"+user);return ok(null);}
    @PostMapping("/leader/trips/{id}/support") public AjaxResult support(@PathVariable long id,@RequestBody Map<String,Object> b){service.support(member(),id,b.get("support"));return ok(null);}
    @PostMapping({"/payment-notify","/payment-notify/{merchant}"})
    public Map<String,Object> callback(@PathVariable(value="merchant",required=false) String merchant,@RequestBody String raw,HttpServletRequest request){
        check(raw.length()<100000,"回调过大");
        payment.acceptNotification(merchant,request.getHeader("Wechatpay-Serial"),request.getHeader("Wechatpay-Timestamp"),request.getHeader("Wechatpay-Nonce"),request.getHeader("Wechatpay-Signature"),raw);
        return map("code","SUCCESS","message","成功");
    }
}
