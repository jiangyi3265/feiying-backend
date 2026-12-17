package com.ruoyi.web.controller.app;

import java.math.BigDecimal;
import java.util.Map;
import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.ruoyi.common.annotation.Anonymous;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.constant.HttpStatus;
import com.ruoyi.feiying.domain.dto.AppAuthRequest;
import com.ruoyi.feiying.domain.dto.AppProfileRequest;
import com.ruoyi.feiying.domain.dto.AppSignupPeopleRequest;
import com.ruoyi.feiying.domain.dto.AppVehicleRequest;
import com.ruoyi.feiying.domain.dto.AppWithdrawRequest;
import com.ruoyi.feiying.domain.FySignup;
import com.ruoyi.feiying.domain.FyVehicle;
import com.ruoyi.feiying.service.AppTokenService;
import com.ruoyi.feiying.service.IFeiyingAppService;

/**
 * 用户端会员接口（登录、我的、车辆、报名、推广）
 *
 * @author feiying
 */
@Anonymous
@RestController
@RequestMapping("/app")
public class AppMemberController extends BaseController
{
    @Autowired
    private IFeiyingAppService feiyingAppService;

    @Autowired
    private AppTokenService appTokenService;

    @Autowired
    private com.ruoyi.feiying.operations.OperationsPayments operationsPayments;

    /**
     * 手机号与密码登录
     */
    @PostMapping("/auth/login")
    public AjaxResult login(@Valid @RequestBody AppAuthRequest body)
    {
        return success(feiyingAppService.login(body.getPhone(), body.getPassword()));
    }

    /** 注册并登录 */
    @PostMapping("/auth/register")
    public AjaxResult register(@Valid @RequestBody AppAuthRequest body)
    {
        return success(feiyingAppService.register(body.getPhone(), body.getPassword(), body.getNickName(), body));
    }

    /**
     * 退出登录
     */
    @PostMapping("/auth/logout")
    public AjaxResult logout(HttpServletRequest request)
    {
        appTokenService.currentMemberId();
        appTokenService.removeToken(request.getHeader(AppTokenService.HEADER));
        return success();
    }

    /**
     * 我的页面：会员资料与报名统计
     */
    @GetMapping("/member/profile")
    public AjaxResult profile()
    {
        return success(feiyingAppService.memberProfile(appTokenService.currentMemberId()));
    }

    /** 修改当前会员昵称、头像与联系手机号 */
    @PostMapping("/member/profile")
    public AjaxResult updateProfile(@Valid @RequestBody AppProfileRequest body)
    {
        return success(feiyingAppService.updateMemberProfile(appTokenService.currentMemberId(), body));
    }

    /** 我的收藏 */
    @GetMapping("/favorite/list")
    public AjaxResult favoriteList()
    {
        return success(feiyingAppService.favoriteList(appTokenService.currentMemberId()));
    }

    /**
     * 我的车辆：默认车辆与改装推荐
     */
    @GetMapping("/vehicle/profile")
    public AjaxResult vehicleProfile()
    {
        return success(feiyingAppService.vehicleProfile(appTokenService.currentMemberId()));
    }

    /**
     * 车辆档案编辑：当前车辆与可选配置
     */
    @GetMapping("/vehicle/form")
    public AjaxResult vehicleForm(@RequestParam(required = false) Long vehicleId)
    {
        return success(feiyingAppService.vehicleForm(appTokenService.currentMemberId(), vehicleId));
    }

    /**
     * 保存车辆档案
     */
    @PostMapping("/vehicle/save")
    public AjaxResult saveVehicle(@Valid @RequestBody AppVehicleRequest body)
    {
        // 只把白名单字段转成实体，memberId、completion、isDefault 等由服务端决定
        FyVehicle vehicle = new FyVehicle();
        vehicle.setVehicleId(body.getVehicleId());
        vehicle.setName(body.getName());
        vehicle.setModel(body.getModel());
        vehicle.setPlate(body.getPlate());
        vehicle.setPurchaseDate(body.getPurchaseDate());
        vehicle.setConfigs(body.getConfigs());
        vehicle.setEquipmentVersion(body.getEquipmentVersion());
        vehicle.setImage(body.getImage());
        Long vehicleId = feiyingAppService.saveVehicle(appTokenService.currentMemberId(), vehicle);
        return AjaxResult.success("车辆档案已保存", vehicleId);
    }

    /**
     * 设为默认车辆
     */
    @PostMapping("/vehicle/default/{vehicleId}")
    public AjaxResult setDefaultVehicle(@PathVariable("vehicleId") Long vehicleId)
    {
        feiyingAppService.setDefaultVehicle(appTokenService.currentMemberId(), vehicleId);
        return success();
    }

    /**
     * 我的报名列表
     */
    @GetMapping("/signup/list")
    public AjaxResult signupList(@RequestParam(required = false) String status)
    {
        return success(feiyingAppService.signupList(appTokenService.currentMemberId(), status));
    }

    /**
     * 提交活动报名
     */
    @PostMapping("/signup")
    public AjaxResult signup(@RequestBody FySignup signup)
    {
        return success(feiyingAppService.createSignup(appTokenService.currentMemberId(), signup));
    }

    @GetMapping("/signup/{signupId}")
    public AjaxResult signupDetail(@PathVariable("signupId") Long signupId)
    {
        return success(feiyingAppService.signupDetail(appTokenService.currentMemberId(), signupId));
    }

    @PutMapping("/signup/{signupId}/people")
    public AjaxResult updateSignupPeople(@PathVariable("signupId") Long signupId,
            @Valid @RequestBody AppSignupPeopleRequest body)
    {
        return success(feiyingAppService.updateSignupPeople(appTokenService.currentMemberId(), signupId, body));
    }

    /**
     * 推广看板
     */
    @GetMapping("/promotion/dashboard")
    public AjaxResult promotionDashboard()
    {
        return success(feiyingAppService.promotionDashboard(appTokenService.currentMemberId()));
    }

    /**
     * 申请提现
     */
    @PostMapping("/promotion/withdraw")
    public AjaxResult withdraw(@Valid @RequestBody AppWithdrawRequest body)
    {
        Long memberId = appTokenService.currentMemberId();
        operationsPayments.requireTransfers();
        feiyingAppService.createWithdraw(memberId, body.getAmount(), body.getRequestId());
        return success("提现申请已提交");
    }

    @GetMapping("/withdraw/list")
    public AjaxResult withdrawals()
    {
        return success(feiyingAppService.withdrawList(appTokenService.currentMemberId()));
    }

    /**
     * 收藏与取消收藏
     */
    @PostMapping("/favorite/toggle")
    public AjaxResult toggleFavorite(@RequestBody Map<String, Object> body)
    {
        Object targetId = body.get("targetId");
        if (targetId == null)
        {
            throw new ServiceException("缺少收藏目标", HttpStatus.BAD_REQUEST);
        }
        long id;
        try
        {
            id = Long.parseLong(targetId.toString().trim());
        }
        catch (NumberFormatException e)
        {
            throw new ServiceException("收藏目标不合法", HttpStatus.BAD_REQUEST);
        }
        Object rawType = body.get("targetType");
        if (rawType != null && !(rawType instanceof String))
            throw new ServiceException("收藏类型不合法", HttpStatus.BAD_REQUEST);
        String targetType = com.ruoyi.common.utils.StringUtils.defaultIfEmpty((String) rawType, "activity");
        boolean favorite = feiyingAppService.toggleFavorite(appTokenService.currentMemberId(), targetType, id);
        return AjaxResult.success(favorite ? "已收藏" : "已取消收藏", favorite);
    }
}
