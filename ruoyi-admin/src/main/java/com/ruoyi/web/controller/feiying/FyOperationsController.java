package com.ruoyi.web.controller.feiying;
import static com.ruoyi.feiying.operations.OperationsValues.*;
import java.util.*;
import javax.servlet.http.HttpServletResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.utils.SecurityUtils;
import com.ruoyi.feiying.operations.*;

@RestController @RequestMapping("/feiying/operations")
public class FyOperationsController extends BaseController {
    @org.springframework.beans.factory.annotation.Autowired private ShopOperations commerce;
    private final OperationsExpansion extra;private final OperationsAdmin admin;private final OperationsService service;private final OperationsPayments pay;
    public FyOperationsController(OperationsAdmin admin,OperationsService service,OperationsPayments pay,OperationsExpansion extra){this.extra=extra;this.admin=admin;this.service=service;this.pay=pay;}
    @PreAuthorize("@ss.hasPermi('feiying:operations:manage')") @GetMapping("/catalog") public AjaxResult catalog(){return success(admin.catalog());}
    @PreAuthorize("@ss.hasPermi('feiying:operations:manage')") @GetMapping("/trips/by-activity/{activityId}") public AjaxResult activityTrips(@PathVariable long activityId){return success(admin.activityTrips(activityId));}
    @PreAuthorize("@ss.hasPermi('feiying:operations:manage')")
    @PostMapping("/trips/{id}/referral-rate")
    public AjaxResult updateReferralRate(@PathVariable long id,@RequestBody Map<String,Object> input){
        admin.updateReferralRate(id,input,getUsername());
        return success();
    }
    @PreAuthorize("@ss.hasPermi('feiying:operations:manage')") @GetMapping("/{kind}/list") public AjaxResult list(@PathVariable String kind){return success(admin.list(kind));}
    @PreAuthorize("@ss.hasPermi('feiying:operations:manage')") @PostMapping("/{kind}/save") public AjaxResult save(@PathVariable String kind,@RequestBody Map<String,Object> b){if("drafts".equals(kind))return success(extra.publishDraft(number(b,"draft_id"),b,getUsername()));if("trips".equals(kind))return success(service.saveTrip(b,getUsername()));admin.save(kind,b,getUsername());return success();}
    @PreAuthorize("@ss.hasPermi('feiying:operations:manage')") @PostMapping("/{kind}/{id}/action") public AjaxResult action(@PathVariable String kind,@PathVariable long id,@RequestBody Map<String,Object> b){String action=text(b,"action"),reason=string(b,"reason",0,500),actor=getUsername();boolean approve="approve".equals(action);
        if("shop-refunds".equals(kind)){check(approve||"reject".equals(action),"操作不支持");commerce.auditRefund(id,approve,reason,actor);}
        else if("signup-refunds".equals(kind)){check(approve||"reject".equals(action),"操作不支持");service.reviewSignupRefund(id,approve,reason,actor);}
        else if("gifts".equals(kind)&&"fulfill".equals(action))commerce.fulfillGift(id,reason,actor);
        else if("completions".equals(kind)){check(approve||"reject".equals(action),"操作不支持");extra.auditCompletion(id,approve,reason,actor);}
        else if("refund-requests".equals(kind)){check(approve||"reject".equals(action),"操作不支持");extra.auditRefund(id,approve,reason,actor);}
        else if("rewards".equals(kind)){if("process".equals(action))extra.rewardsDue();else {check(approve||"reject".equals(action),"操作不支持");extra.rewardReview(id,approve,reason,actor);}}
        else if("drafts".equals(kind)&&"reject".equals(action))extra.rejectDraft(id,reason,actor);
        else if("community".equals(kind))extra.moderatePost(id,action,reason,actor);
        else if("leaders".equals(kind)||"proposals".equals(kind)||"payouts".equals(kind)){check(approve||"reject".equals(action),"操作不支持");if("leaders".equals(kind))service.auditLeader(id,approve,reason,actor);else if("proposals".equals(kind))service.auditProposal(id,approve,reason,actor);else service.auditPayout(id,approve,reason,actor);}
        else if("trips".equals(kind)){if("complete".equals(action))service.completeTrip(id,null,actor);else if("settle".equals(action))return success(service.settle(id,actor));else if("check-deadline".equals(action))service.failTrip(id);else throw new com.ruoyi.common.exception.ServiceException("操作不支持");}
        else if("reviews".equals(kind)){check(Arrays.asList("show","hide","delete").contains(action),"操作不支持");service.moderateReview(id,"show".equals(action),"delete".equals(action),reason,actor);}
        else if("access".equals(kind)&&"revoke".equals(action))admin.revoke(id,actor);
        else if("payments".equals(kind)&&"retry".equals(action))pay.query(id,false);
        else if("refunds".equals(kind)&&"retry".equals(action))pay.refund(id);
        else if("transfers".equals(kind)&&"retry".equals(action))pay.transfer(id);
        else throw new com.ruoyi.common.exception.ServiceException("操作不支持");return success();}
    @PreAuthorize("@ss.hasPermi('feiying:operations:insurance')") @GetMapping("/insurance") public AjaxResult insurance(){return success(service.assigned(getUserId(),SecurityUtils.isAdmin(getUserId()),"INSURANCE"));}
    @PreAuthorize("@ss.hasPermi('feiying:operations:customer')") @GetMapping("/customer") public AjaxResult customer(){return success(service.assigned(getUserId(),SecurityUtils.isAdmin(getUserId()),"CUSTOMER_SERVICE"));}
    @PreAuthorize("@ss.hasPermi('feiying:operations:insurance')") @GetMapping("/insurance/{id}") public AjaxResult insuranceRoster(@PathVariable long id,HttpServletResponse response){response.setHeader("Cache-Control","no-store");return success(service.rosterForStaff(getUserId(),SecurityUtils.isAdmin(getUserId()),id,true));}
    @PreAuthorize("@ss.hasPermi('feiying:operations:customer')") @GetMapping("/customer/{id}") public AjaxResult customerRoster(@PathVariable long id,HttpServletResponse response){response.setHeader("Cache-Control","no-store");return success(service.rosterForStaff(getUserId(),SecurityUtils.isAdmin(getUserId()),id,false));}
}
