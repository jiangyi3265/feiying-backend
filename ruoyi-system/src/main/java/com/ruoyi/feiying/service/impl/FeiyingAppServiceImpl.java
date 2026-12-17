package com.ruoyi.feiying.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.DateUtils;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.feiying.domain.FyActivity;
import com.ruoyi.feiying.domain.FyActivityGuarantee;
import com.ruoyi.feiying.domain.FyActivityItinerary;
import com.ruoyi.feiying.domain.FyFavorite;
import com.ruoyi.feiying.domain.FyMember;
import com.ruoyi.feiying.domain.FyProduct;
import com.ruoyi.feiying.domain.FyProductCategory;
import com.ruoyi.feiying.domain.FyPromotionCustomer;
import com.ruoyi.feiying.domain.FyPromotionStat;
import com.ruoyi.feiying.domain.FySignup;
import com.ruoyi.feiying.domain.FyStory;
import com.ruoyi.feiying.domain.FyVehicle;
import com.ruoyi.feiying.domain.FyVehicleRecommend;
import com.ruoyi.feiying.domain.FyWithdraw;
import com.ruoyi.feiying.domain.dto.AppProfileRequest;
import com.ruoyi.feiying.domain.dto.AppSignupPeopleRequest;
import com.ruoyi.feiying.domain.vo.AppActivityVo;
import com.ruoyi.feiying.domain.vo.AppVehicleVo;
import com.ruoyi.feiying.mapper.FyActivityGuaranteeMapper;
import com.ruoyi.feiying.mapper.FyActivityItineraryMapper;
import com.ruoyi.feiying.mapper.FyActivityMapper;
import com.ruoyi.feiying.mapper.FyFavoriteMapper;
import com.ruoyi.feiying.mapper.FyMemberMapper;
import com.ruoyi.feiying.mapper.FyProductCategoryMapper;
import com.ruoyi.feiying.mapper.FyProductMapper;
import com.ruoyi.feiying.mapper.FyPromotionCustomerMapper;
import com.ruoyi.feiying.mapper.FyPromotionStatMapper;
import com.ruoyi.feiying.mapper.FySignupMapper;
import com.ruoyi.feiying.mapper.FyStoryMapper;
import com.ruoyi.feiying.mapper.FyVehicleMapper;
import com.ruoyi.feiying.mapper.FyVehicleRecommendMapper;
import com.ruoyi.feiying.mapper.FyWithdrawMapper;
import com.ruoyi.feiying.service.AppTokenService;
import com.ruoyi.feiying.service.IFeiyingAppService;
import com.ruoyi.feiying.util.MediaPath;
import com.ruoyi.feiying.util.OperatorUtils;
import com.ruoyi.system.service.ISysDictTypeService;

/**
 * 用户端聚合接口实现
 *
 * @author feiying
 */
@Service
public class FeiyingAppServiceImpl implements IFeiyingAppService
{
    @Autowired private com.ruoyi.feiying.operations.OperationsService operationsService;
    @Autowired private com.ruoyi.feiying.operations.DiscoveryContent discoveryContent;
    @Autowired private com.ruoyi.feiying.operations.ActivityReputation activityReputation;
    /** 上架/发布状态 */
    private static final String STATUS_ON = "0";

    /** 未设置头像时的随包默认头像 */
    private static final String DEFAULT_AVATAR = "/static/images/member-avatar.jpg";

    /** 招募已结束，不再接受报名 */
    private static final String RECRUIT_CLOSED = "已结束";

    /** 我的活动状态筛选项 */
    private static final List<String> SIGNUP_STATUSES = java.util.Arrays.asList("全部", "待付款", "进行中", "已完成");

    @Autowired
    private FyActivityMapper activityMapper;

    @Autowired
    private com.ruoyi.feiying.operations.OperationsStore operationsStore;

    @Autowired
    private FyActivityItineraryMapper itineraryMapper;

    @Autowired
    private FyActivityGuaranteeMapper guaranteeMapper;

    @Autowired
    private FyStoryMapper storyMapper;

    @Autowired
    private FyProductMapper productMapper;

    @Autowired
    private FyProductCategoryMapper productCategoryMapper;

    @Autowired
    private FyMemberMapper memberMapper;
    @Autowired
    private com.ruoyi.feiying.service.MemberIdentityService memberIdentity;
    @Autowired
    private com.ruoyi.feiying.service.SignupIdentityService signupIdentity;

    @Autowired
    private FyVehicleMapper vehicleMapper;

    @Autowired
    private FyVehicleRecommendMapper recommendMapper;

    @Autowired
    private FySignupMapper signupMapper;

    @Autowired
    private FyPromotionCustomerMapper promotionCustomerMapper;

    @Autowired
    private FyPromotionStatMapper promotionStatMapper;

    @Autowired
    private FyWithdrawMapper withdrawMapper;

    @Autowired
    private FyFavoriteMapper favoriteMapper;

    @Autowired
    private AppTokenService appTokenService;

    @Autowired
    private ISysDictTypeService dictTypeService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Override
    public Map<String, Object> discover(Long memberId)
    {
        if (!com.ruoyi.feiying.operations.BusinessAvailability.enabled(operationsStore,"discoverEnabled")) {
            Map<String, Object> closed = new LinkedHashMap<>();
            closed.put("activities", new ArrayList<>());
            closed.put("featured", null);
            closed.put("content", new ArrayList<>());
            closed.put("heat", new LinkedHashMap<>());
            closed.put("stories", new ArrayList<>());
            return closed;
        }
        boolean routesOpen = com.ruoyi.feiying.operations.BusinessAvailability.enabled(operationsStore,"activitiesEnabled");
        List<AppActivityVo> activities = routesOpen ? listActivities(memberId, null) : new ArrayList<>();
        // 首页只推荐仍有实际可报名团期的路线；历史团期仍可在集结和订单中查看。
        activities.removeIf(item -> !Boolean.TRUE.equals(item.getBookable()));
        com.ruoyi.feiying.operations.ActivityReputation.sortRecommendations(activities);
        AppActivityVo featured = activities.stream().filter(item -> "Y".equals(item.getIsFeatured())).findFirst()
                .orElse(activities.isEmpty() ? null : activities.get(0));

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("activities", activities);
        data.put("featured", featured);
        Set<Long> bookableIds = activities.stream().map(AppActivityVo::getActivityId).collect(Collectors.toSet());
        data.put("content", routesOpen ? discoveryContent.published().stream()
                .filter(item -> bookableIds.contains(com.ruoyi.feiying.operations.OperationsValues.number(item, "activity_id")))
                .collect(Collectors.toList()) : new ArrayList<>());
        data.put("heat", routesOpen ? discoveryContent.heat() : new LinkedHashMap<>());
        data.put("stories", listStories(memberId));
        return data;
    }

    @Override
    public Map<String, Object> gather(Long memberId, String category)
    {
        com.ruoyi.feiying.operations.BusinessAvailability.requireActivities(operationsStore);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("categories", activityCategories());
        List<AppActivityVo> activities = listActivities(memberId, category);
        activities.removeIf(activity -> !Boolean.TRUE.equals(activity.getBookable()));
        data.put("activities", activities);
        return data;
    }

    @Override
    public Map<String, Object> activityDetail(Long memberId, Long activityId)
    {
        com.ruoyi.feiying.operations.BusinessAvailability.requireActivities(operationsStore);
        FyActivity activity = activityMapper.selectFyActivityByActivityId(activityId);
        if (activity == null || !STATUS_ON.equals(activity.getStatus()))
        {
            throw new ServiceException("活动不存在或已下架");
        }

        FyActivityItinerary itineraryQuery = new FyActivityItinerary();
        itineraryQuery.setActivityId(activityId);
        FyActivityGuarantee guaranteeQuery = new FyActivityGuarantee();
        guaranteeQuery.setActivityId(activityId);

        Map<String, Object> data = new LinkedHashMap<>();
        AppActivityVo view = withTripRules(AppActivityVo.from(activity, isFavorite(memberId, FyFavorite.TYPE_ACTIVITY, activityId)));
        activityReputation.enrich(java.util.Collections.singletonList(view));
        data.put("activity", view);
        data.put("itinerary", itineraryMapper.selectFyActivityItineraryList(itineraryQuery));
        data.put("guarantees", guaranteeMapper.selectFyActivityGuaranteeList(guaranteeQuery));
        return data;
    }

    @Override
    public Map<String, Object> mall(String category, String keyword)
    {
        com.ruoyi.feiying.operations.BusinessAvailability.requireMall(operationsStore);
        FyProductCategory categoryQuery = new FyProductCategory();
        categoryQuery.setStatus(STATUS_ON);

        FyProduct productQuery = new FyProduct();
        productQuery.setStatus(STATUS_ON);
        if (StringUtils.isNotEmpty(category) && !"全部".equals(category))
        {
            productQuery.setCategory(category);
        }
        List<FyProduct> products = productMapper.selectFyProductList(productQuery);
        if (StringUtils.isNotEmpty(keyword))
        {
            String normalized = keyword.trim().toLowerCase();
            products = products.stream()
                    .filter(item -> (StringUtils.defaultString(item.getTitle()) + StringUtils.defaultString(item.getSpec()))
                            .toLowerCase().contains(normalized))
                    .collect(Collectors.toList());
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("categories", productCategoryMapper.selectFyProductCategoryList(categoryQuery));
        data.put("products", products);
        return data;
    }

    @Override
    public Map<String, Object> memberProfile(Long memberId)
    {
        FyMember member = requireActiveMember(memberId);

        member.setLevelName(operationsService.memberLevel(memberId));
        List<Map<String,Object>> metrics = new com.ruoyi.feiying.operations.MemberBookings(operationsStore).metrics(memberId);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("member", member);
        data.put("metrics", metrics);
        data.put("statuses", com.ruoyi.feiying.operations.MemberBookings.STATUSES);
        return data;
    }

    @Override
    public Map<String, Object> vehicleProfile(Long memberId)
    {
        requireActiveMember(memberId);
        FyVehicleRecommend recommendQuery = new FyVehicleRecommend();
        recommendQuery.setStatus(STATUS_ON);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("vehicle", defaultVehicle(memberId));
        data.put("vehicles", listVehicles(memberId));
        FyVehicle current=rawVehicles(memberId).stream().filter(v -> "Y".equals(v.getIsDefault())).findFirst().orElseGet(() -> rawVehicles(memberId).stream().findFirst().orElse(null));
        data.put("recommendations", recommendMapper.selectFyVehicleRecommendList(recommendQuery).stream().filter(r -> com.ruoyi.feiying.util.VehicleRecommendationRules.matches(r,current)).collect(Collectors.toList()));
        return data;
    }

    @Override
    public Map<String, Object> vehicleForm(Long memberId, Long vehicleId)
    {
        requireActiveMember(memberId);
        AppVehicleVo vehicle = null;
        if (vehicleId != null)
        {
            FyVehicle entity = vehicleMapper.selectFyVehicleByVehicleId(vehicleId);
            if (entity == null || !memberId.equals(entity.getMemberId()))
            {
                throw new ServiceException("车辆不存在或不属于当前会员");
            }
            vehicle = AppVehicleVo.from(entity);
        }
        if (vehicle == null)
        {
            vehicle = defaultVehicle(memberId);
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("vehicle", vehicle);
        data.put("vehicles", listVehicles(memberId));
        data.put("configOptions", dictLabels("fy_vehicle_config"));
        data.put("configGroups", com.ruoyi.feiying.util.VehicleEquipment.groups());
        return data;
    }

    @Override
    @Transactional
    public Long saveVehicle(Long memberId, FyVehicle vehicle)
    {
        memberMapper.lockMember(memberId);
        requireActiveMember(memberId);
        validateVehicle(vehicle);
        vehicle.setMemberId(memberId);
        vehicle.setCompletion(calcCompletion(vehicle));
        vehicle.setUpdateBy(OperatorUtils.current());
        vehicle.setUpdateTime(DateUtils.getNowDate());

        if (vehicle.getVehicleId() == null)
        {
            List<FyVehicle> exists = rawVehicles(memberId);
            vehicle.setIsDefault(exists.isEmpty() ? "Y" : StringUtils.defaultIfEmpty(vehicle.getIsDefault(), "N"));
            vehicle.setCreateBy(OperatorUtils.current());
            vehicle.setCreateTime(DateUtils.getNowDate());
            vehicleMapper.insertFyVehicle(vehicle);
        }
        else
        {
            FyVehicle exist = vehicleMapper.selectFyVehicleByVehicleId(vehicle.getVehicleId());
            if (exist == null || !memberId.equals(exist.getMemberId()))
            {
                throw new ServiceException("车辆不存在或不属于当前会员");
            }
            vehicleMapper.updateFyVehicle(vehicle);
        }

        if ("Y".equals(vehicle.getIsDefault()))
        {
            setDefaultVehicle(memberId, vehicle.getVehicleId());
        }
        return vehicle.getVehicleId();
    }

    @Override
    @Transactional
    public int setDefaultVehicle(Long memberId, Long vehicleId)
    {
        memberMapper.lockMember(memberId);
        requireActiveMember(memberId);
        FyVehicle target = vehicleMapper.selectFyVehicleByVehicleId(vehicleId);
        if (target == null || !memberId.equals(target.getMemberId()))
        {
            throw new ServiceException("车辆不存在或不属于当前会员");
        }
        int rows = 0;
        for (FyVehicle item : rawVehicles(memberId))
        {
            String expected = item.getVehicleId().equals(vehicleId) ? "Y" : "N";
            if (!expected.equals(item.getIsDefault()))
            {
                FyVehicle update = new FyVehicle();
                update.setVehicleId(item.getVehicleId());
                update.setIsDefault(expected);
                update.setUpdateBy(OperatorUtils.current());
                update.setUpdateTime(DateUtils.getNowDate());
                rows += vehicleMapper.updateFyVehicle(update);
            }
        }
        return rows;
    }

    @Override
    public Map<String, Object> promotionDashboard(Long memberId)
    {
        requireActiveMember(memberId);
        return new com.ruoyi.feiying.operations.PromotionInsights(operationsStore).dashboard(memberId);
    }

    @Override
    @Transactional
    public Long createWithdraw(Long memberId, BigDecimal amount, String requestId)
    {
        com.ruoyi.feiying.operations.BusinessAvailability.requireWithdrawal(operationsStore);
        memberMapper.lockMember(memberId);
        requireActiveMember(memberId);
        String normalizedRequestId = StringUtils.trim(requestId);
        if (StringUtils.isEmpty(normalizedRequestId) || normalizedRequestId.length() > 64)
        {
            throw new ServiceException("提现请求标识不合法");
        }
        FyWithdraw existing = withdrawMapper.selectFyWithdrawByRequestId(normalizedRequestId);
        if (existing != null)
        {
            if (!memberId.equals(existing.getMemberId()))
            {
                throw new ServiceException("提现请求标识已被占用");
            }
            if (amount == null || existing.getAmount().compareTo(amount) != 0)
                throw new ServiceException("重复请求的提现金额不一致");
            return existing.getWithdrawId();
        }
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0 || amount.scale() > 2)
        {
            throw new ServiceException("提现金额需大于0且最多保留两位小数");
        }
        if (amount.compareTo(new BigDecimal("50000")) > 0)
        {
            throw new ServiceException("单次提现不能超过50000元");
        }
        // 校验与扣减合并成一条语句，并发提现不会重复支取同一笔余额
        if (memberMapper.deductWithdrawable(memberId, amount) == 0)
        {
            throw new ServiceException("提现金额超出可提现余额");
        }

        FyWithdraw withdraw = new FyWithdraw();
        withdraw.setRequestId(normalizedRequestId);
        withdraw.setMemberId(memberId);
        withdraw.setAmount(amount);
        withdraw.setWithdrawStatus("待审核");
        withdraw.setCreateBy(OperatorUtils.current());
        withdraw.setCreateTime(DateUtils.getNowDate());
        try
        {
            withdrawMapper.insertFyWithdraw(withdraw);
        }
        catch (DuplicateKeyException ex)
        {
            throw new ServiceException("提现请求重复，请刷新后查看记录");
        }

        return withdraw.getWithdrawId();
    }

    @Override
    @Transactional
    public FySignup createSignup(Long memberId, FySignup signup)
    {
        memberMapper.lockMember(memberId);
        requireActiveMember(memberId);
        if (signup == null || signup.getActivityId() == null)
        {
            throw new ServiceException("请选择报名活动");
        }
        if (operationsStore.count("select count(*) from fy_trip where activity_id=?", signup.getActivityId()) > 0)
            throw new ServiceException("该活动已启用团期，请返回活动详情选择团期及自驾/拼车方式");
        String requestId = StringUtils.trim(signup.getRequestId());
        if (StringUtils.isEmpty(requestId) || requestId.length() > 64)
        {
            throw new ServiceException("报名请求标识不合法");
        }
        signup.setRequestId(requestId);
        if (signup.getSignupVersion() != null && signup.getSignupVersion() != 1 && signup.getSignupVersion() != 2 && signup.getSignupVersion() != 3)
            throw new ServiceException("报名版本不支持，请更新后重试");
        signup.setContactName(StringUtils.trim(signup.getContactName()));
        signup.setPhone(StringUtils.trim(signup.getPhone()));
        if (signup.getSignupVersion() != null && (StringUtils.isEmpty(signup.getContactName())
                || StringUtils.isEmpty(signup.getPhone()) || signup.getVehicleId() == null))
            throw new ServiceException("请完成车辆和个人信息后再提交报名");
        if (signup.getContactName() != null && signup.getContactName().length() > 50)
            throw new ServiceException("联系人姓名不能超过50字");
        if (StringUtils.isNotEmpty(signup.getPhone()) && !signup.getPhone().matches("^1[3-9]\\d{9}$"))
            throw new ServiceException("请填写正确的11位手机号");
        if (signup.getSignupVersion() != null && signup.getSignupVersion() >= 2 && signup.getCompanions() == null)
            throw new ServiceException("请填写同行人名单，无同行人时保留空名单");
        FySignup existing = signupMapper.selectFySignupByRequestId(requestId);
        if (existing != null && !memberId.equals(existing.getMemberId())) throw new ServiceException("报名请求标识已被占用");
        signup.setCompanions(signupIdentity.prepare(signup.getCompanions(), signup.getPeopleNum(),
                existing == null ? null : existing.getCompanions(), Integer.valueOf(3).equals(signup.getSignupVersion()), existing != null));
        if (signup.getCompanions() != null) signup.setPeopleNum(1 + signup.getCompanions().size());
        signup.setCompanionsVersion(0);
        if (existing != null)
        {
            if (!memberId.equals(existing.getMemberId()))
            {
                throw new ServiceException("报名请求标识已被占用");
            }
            if (!existing.getActivityId().equals(signup.getActivityId())
                    || !java.util.Objects.equals(existing.getVehicleId(), signup.getVehicleId())
                    || existing.getPeopleNum() != (signup.getPeopleNum() == null ? 1 : signup.getPeopleNum())
                    || (signup.getCompanions() != null && !java.util.Objects.equals(existing.getCompanions(), signup.getCompanions())))
                throw new ServiceException("重复请求的报名内容不一致");
            return existing;
        }
        // member 行锁串行化同会员的提交；不同 requestId 也不能重复占用同车同活动名额。
        FySignup activeQuery = new FySignup();
        activeQuery.setMemberId(memberId);
        activeQuery.setActivityId(signup.getActivityId());
        for (FySignup previous : signupMapper.selectFySignupList(activeQuery))
        {
            if (java.util.Objects.equals(previous.getVehicleId(), signup.getVehicleId())
                    && ("待付款".equals(previous.getSignupStatus()) || "进行中".equals(previous.getSignupStatus())))
                return previous;
        }
        FyActivity activity = activityMapper.selectFyActivityByActivityId(signup.getActivityId());
        if (activity == null || !STATUS_ON.equals(activity.getStatus()))
        {
            throw new ServiceException("活动不存在或已下架");
        }
        if (RECRUIT_CLOSED.equals(activity.getRecruitStatus()))
        {
            throw new ServiceException("活动已结束报名");
        }
        int people = signup.getPeopleNum() == null ? 1 : signup.getPeopleNum();
        if (people < 1 || people > 8)
        {
            throw new ServiceException("报名人数需为1至8人");
        }
        if (signup.getVehicleId() != null)
        {
            FyVehicle vehicle = vehicleMapper.selectFyVehicleByVehicleId(signup.getVehicleId());
            if (vehicle == null || !memberId.equals(vehicle.getMemberId()))
            {
                throw new ServiceException("报名车辆不存在或不属于当前会员");
            }
        }
        // 先原子占位再落单：并发报名时由数据库保证不会超卖，整个方法在同一事务内
        if (activityMapper.increaseJoined(activity.getActivityId(), people) == 0)
        {
            throw new ServiceException("剩余名额不足");
        }

        FyMember member = memberMapper.selectFyMemberByMemberId(memberId);
        signup.setMemberId(memberId);
        signup.setPeopleNum(people);
        signup.setActivityName(activity.getTitle());
        signup.setSignupNo("FY" + DateUtils.dateTimeNow("yyyyMMddHHmmss")
                + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase());
        signup.setAmount(activity.getPrice() == null ? BigDecimal.ZERO
                : activity.getPrice().multiply(new BigDecimal(people)));
        // Status and generated identity are server-owned, never accepted from clients.
        signup.setSignupId(null);
        signup.setSignupStatus("待付款");
        if (StringUtils.isEmpty(signup.getContactName()) && member != null)
        {
            signup.setContactName(member.getNickName());
        }
        if (StringUtils.isEmpty(signup.getPhone()) && member != null)
        {
            signup.setPhone(member.getPhone());
        }
        signup.setCreateBy(OperatorUtils.current());
        signup.setCreateTime(DateUtils.getNowDate());
        try
        {
            signupMapper.insertFySignup(signup);
        }
        catch (DuplicateKeyException ex)
        {
            throw new ServiceException("报名请求重复，请刷新后查看报名记录");
        }

        // 名额已由 increaseJoined 更新，这里按占位后的真实人数刷新招募状态
        FyActivity latest = activityMapper.selectFyActivityByActivityId(activity.getActivityId());
        String recruitStatus = calcRecruitStatus(latest);
        if (recruitStatus != null && !recruitStatus.equals(latest.getRecruitStatus()))
        {
            FyActivity activityUpdate = new FyActivity();
            activityUpdate.setActivityId(activity.getActivityId());
            activityUpdate.setRecruitStatus(recruitStatus);
            activityUpdate.setUpdateBy(OperatorUtils.current());
            activityUpdate.setUpdateTime(DateUtils.getNowDate());
            activityMapper.updateRecruitStatusAutomatically(activityUpdate);
        }

        return signup;
    }

    @Override
    public List<FySignup> signupList(Long memberId, String status)
    {
        requireActiveMember(memberId);
        FySignup query = new FySignup();
        query.setMemberId(memberId);
        if (StringUtils.isNotEmpty(status) && !"全部".equals(status))
        {
            query.setSignupStatus(status);
        }
        return signupMapper.selectFySignupList(query);
    }

    @Override
    public Map<String, Object> signupDetail(Long memberId, Long signupId)
    {
        requireActiveMember(memberId);
        FySignup signup = signupMapper.selectFySignupBySignupId(signupId);
        if (signup == null || !memberId.equals(signup.getMemberId()))
            throw new ServiceException("报名记录不存在或无权查看");
        FyVehicle vehicle = signup.getVehicleId() == null ? null : vehicleMapper.selectFyVehicleByVehicleId(signup.getVehicleId());
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("signup", signup);
        data.put("vehicle", vehicle != null && memberId.equals(vehicle.getMemberId()) ? AppVehicleVo.from(vehicle) : null);
        return data;
    }

    @Override
    @Transactional
    public FySignup updateSignupPeople(Long memberId, Long signupId, AppSignupPeopleRequest body)
    {
        memberMapper.lockMember(memberId);
        requireActiveMember(memberId);
        if (body == null || body.getPeopleNum() == null || body.getPeopleNum() < 1 || body.getPeopleNum() > 8
                || body.getExpectedPeopleNum() == null || body.getExpectedAmount() == null)
            throw new ServiceException("请选择1至8人，并刷新报名详情后重试");

        // 与后台取消/完成报名共用行锁，避免取消后继续占位或覆盖另一端刚保存的人数。
        FySignup signup = signupMapper.selectFySignupForUpdate(signupId);
        if (signup == null || !memberId.equals(signup.getMemberId()))
            throw new ServiceException("报名记录不存在或无权修改");
        if (!"待付款".equals(signup.getSignupStatus()))
            throw new ServiceException("仅待付款报名可修改同行人和人数，其他状态请联系活动组织者");
        if (signupMapper.selectSignupPaymentIdForUpdate(signupId) != null)
            throw new ServiceException("已发起支付，人数和金额已锁定。请先核对付款状态；需要调整时请取消原报名后重新报名", 409);
        if (signup.getPeopleNum() == null || signup.getPeopleNum() < 1 || signup.getPeopleNum() > 8
                || signup.getAmount() == null || signup.getAmount().signum() < 0)
            throw new ServiceException("原报名数据异常，请联系活动组织者");
        if (body.getCompanionIdentityVersion() != null && body.getCompanionIdentityVersion() != 1)
            throw new ServiceException("请更新小程序后再编辑同行人资料");
        java.util.List<com.ruoyi.feiying.domain.SignupCompanion> companions = signupIdentity.prepare(body.getCompanions(), body.getPeopleNum(),
                signup.getCompanions(), Integer.valueOf(1).equals(body.getCompanionIdentityVersion()), false);
        boolean rosterEdit = companions != null;
        if (rosterEdit && (body.getExpectedCompanionsVersion() == null || body.getExpectedCompanionsVersion() < 0))
            throw new ServiceException("请刷新报名详情后再修改同行人");
        if (!rosterEdit && signup.getCompanions() != null && !body.getPeopleNum().equals(signup.getPeopleNum()))
            throw new ServiceException("该报名已登记同行人，请更新小程序后通过同行人名单调整人数");
        // 重试相同目标不再次占位；同人数不同名单仍需检查版本。
        if (body.getPeopleNum().equals(signup.getPeopleNum())
                && (!rosterEdit || companions.equals(signup.getCompanions()))) return signup;
        int version = signup.getCompanionsVersion() == null ? 0 : signup.getCompanionsVersion();
        if (rosterEdit && body.getExpectedCompanionsVersion() != version)
            throw new ServiceException("同行人名单已更新，请重新加载详情后再修改", 409);
        if (!body.getExpectedPeopleNum().equals(signup.getPeopleNum())
                || body.getExpectedAmount().compareTo(signup.getAmount()) != 0)
            throw new ServiceException("报名人数或金额已更新，请重新加载详情后再修改", 409);

        BigDecimal amount;
        try
        {
            // 保留报名时单价，活动后续调价不能改变此订单的计价基础。
            amount = signup.getAmount().divide(BigDecimal.valueOf(signup.getPeopleNum()), 2, RoundingMode.UNNECESSARY)
                    .multiply(BigDecimal.valueOf(body.getPeopleNum()));
        }
        catch (ArithmeticException ex)
        {
            throw new ServiceException("原报名金额无法按人数计算，请联系活动组织者");
        }
        if (amount.compareTo(new BigDecimal("99999999.99")) > 0)
            throw new ServiceException("报名金额超出支持范围，请联系活动组织者");

        FyActivity activity = activityMapper.selectFyActivityForUpdate(signup.getActivityId());
        if (activity == null || !STATUS_ON.equals(activity.getStatus()))
            throw new ServiceException("活动不存在或已下架，请联系活动组织者");
        int delta = body.getPeopleNum() - signup.getPeopleNum();
        if (delta > 0 && RECRUIT_CLOSED.equals(activity.getRecruitStatus()))
            throw new ServiceException("活动已结束报名，无法增加人数，请联系活动组织者");
        if (activity.getJoined() == null || activity.getJoined() < signup.getPeopleNum())
            throw new ServiceException("活动名额数据异常，请联系活动组织者");
        int seatsUpdated = delta > 0 ? activityMapper.increaseJoined(activity.getActivityId(), delta)
                : delta < 0 ? activityMapper.decreaseJoined(activity.getActivityId(), -delta) : 1;
        if (seatsUpdated != 1) throw new ServiceException("剩余名额不足，请减少人数后重试");

        FySignup update = new FySignup();
        update.setSignupId(signupId);
        update.setPeopleNum(body.getPeopleNum());
        if (rosterEdit) { update.setCompanions(companions); update.setCompanionsVersion(version + 1); }
        update.setAmount(amount);
        update.setUpdateBy("app:" + memberId);
        update.setUpdateTime(DateUtils.getNowDate());
        if (signupMapper.updateFySignup(update) != 1) throw new ServiceException("报名保存失败，请重试");

        // Refresh capacity-driven closure only; the explicit admin closure marker wins at every size.
        activity.setJoined(activity.getJoined() + delta);
        String recruitStatus = calcRecruitStatus(activity);
        if (recruitStatus != null && !recruitStatus.equals(activity.getRecruitStatus()))
        {
            FyActivity activityUpdate = new FyActivity();
            activityUpdate.setActivityId(activity.getActivityId());
            activityUpdate.setRecruitStatus(recruitStatus);
            activityUpdate.setUpdateBy(update.getUpdateBy());
            activityUpdate.setUpdateTime(update.getUpdateTime());
            activityMapper.updateRecruitStatusAutomatically(activityUpdate);
        }
        signup.setPeopleNum(update.getPeopleNum());
        if (rosterEdit) { signup.setCompanions(companions); signup.setCompanionsVersion(version + 1); }
        signup.setAmount(amount);
        signup.setUpdateBy(update.getUpdateBy());
        signup.setUpdateTime(update.getUpdateTime());
        return signup;
    }

    @Override
    public boolean toggleFavorite(Long memberId, String targetType, Long targetId)
    {
        requireActiveMember(memberId);
        String type = StringUtils.defaultIfEmpty(targetType, FyFavorite.TYPE_ACTIVITY);
        if (targetId == null || targetId <= 0 || !(FyFavorite.TYPE_ACTIVITY.equals(type) || FyFavorite.TYPE_STORY.equals(type)))
        {
            throw new ServiceException("收藏目标不合法");
        }
        if (FyFavorite.TYPE_ACTIVITY.equals(type))
        {
            FyActivity target = activityMapper.selectFyActivityByActivityId(targetId);
            if (target == null || !STATUS_ON.equals(target.getStatus())) throw new ServiceException("活动不存在或已下架");
        }
        else
        {
            FyStory target = storyMapper.selectFyStoryByStoryId(targetId);
            if (target == null || !STATUS_ON.equals(target.getStatus())) throw new ServiceException("内容不存在或已下架");
        }
        // 先删后插：删除本身是原子的，插入用 insert ignore，连点两次也不会抛唯一键冲突
        if (favoriteMapper.deleteFavorite(memberId, type, targetId) > 0)
        {
            return false;
        }
        FyFavorite favorite = new FyFavorite();
        favorite.setMemberId(memberId);
        favorite.setTargetType(type);
        favorite.setTargetId(targetId);
        favorite.setCreateTime(new Date());
        favoriteMapper.insertFavorite(favorite);
        return true;
    }

    @Override
    @Transactional(isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public Map<String, Object> login(String phone, String password)
    {
        String normalizedPhone = StringUtils.trim(phone);
        appTokenService.assertLoginAllowed(normalizedPhone);
        FyMember member = memberMapper.selectFyMemberByPhone(normalizedPhone);
        if (member != null)
        {
            // Serialize credential verification/token issuance with an administrator's reset.
            memberMapper.lockMember(member.getMemberId());
            member = memberMapper.selectFyMemberByMemberId(member.getMemberId());
        }
        if (member == null || !normalizedPhone.equals(member.getPhone()) || StringUtils.isEmpty(member.getPasswordHash())
                || !passwordEncoder.matches(password, member.getPasswordHash()))
        {
            appTokenService.recordLoginFailure(normalizedPhone);
            throw new ServiceException("手机号或密码错误");
        }
        if (!STATUS_ON.equals(member.getStatus()))
        {
            throw new ServiceException("账号已停用，请联系客服");
        }
        appTokenService.clearLoginFailures(normalizedPhone);
        return authResult(member);
    }

    @Override
    @Transactional
    public Map<String, Object> register(String phone, String password, String nickName, com.ruoyi.feiying.domain.dto.MemberIdentityRequest registration)
    {
        String normalizedPhone = StringUtils.trim(phone);
        if (memberMapper.selectFyMemberByPhone(normalizedPhone) != null)
        {
            throw new ServiceException("该手机号已注册");
        }
        FyMember member = registration == null ? new FyMember() : registration.toMember();
        memberIdentity.prepareNew(member);
        member.setPhone(normalizedPhone);
        member.setPasswordHash(passwordEncoder.encode(password));
        member.setNickName(StringUtils.defaultIfEmpty(StringUtils.trim(nickName), FyMember.DEFAULT_NICK_NAME));
        member.setAvatar(DEFAULT_AVATAR);
        member.setLevelName("探路者 Lv.1");
        member.setEarnings(BigDecimal.ZERO);
        member.setWithdrawable(BigDecimal.ZERO);
        member.setShareCount(0);
        member.setVisitCount(0);
        member.setConvertCount(0);
        member.setStatus(STATUS_ON);
        member.setCreateBy(OperatorUtils.current());
        member.setCreateTime(DateUtils.getNowDate());
        try
        {
            memberMapper.insertFyMember(member);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("该手机号已注册");
        }
        return authResult(member);
    }

    private Map<String, Object> authResult(FyMember member)
    {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("token", appTokenService.createToken(member.getMemberId()));
        data.put("member", member);
        return data;
    }

    @Override
    public Map<String, Object> storyDetail(Long memberId, Long storyId)
    {
        FyStory story = storyMapper.selectFyStoryByStoryId(storyId);
        if (story == null || !STATUS_ON.equals(story.getStatus()))
        {
            throw new ServiceException("内容不存在或已下架", 404);
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("storyId", story.getStoryId());
        data.put("title", story.getTitle());
        data.put("meta", story.getMeta());
        data.put("image", story.getImage());
        data.put("video", story.getVideo());
        data.put("content", story.getContent());
        data.put("favorite", isFavorite(memberId, FyFavorite.TYPE_STORY, storyId));
        return data;
    }

    @Override
    public FyProduct productDetail(Long productId)
    {
        com.ruoyi.feiying.operations.BusinessAvailability.requireMall(operationsStore);
        FyProduct product = productMapper.selectFyProductByProductId(productId);
        if (product == null || !STATUS_ON.equals(product.getStatus()))
        {
            throw new ServiceException("商品不存在或已下架", 404);
        }
        return product;
    }

    @Override
    @Transactional
    public Map<String, Object> updateMemberProfile(Long memberId, AppProfileRequest body)
    {
        memberMapper.lockMember(memberId);
        FyMember current = requireActiveMember(memberId);
        String normalized = StringUtils.trim(body == null ? null : body.getNickName());
        if (StringUtils.isEmpty(normalized) || normalized.length() > 50)
        {
            throw new ServiceException("昵称不能为空且不能超过50个字符");
        }
        FyMember update = new FyMember();
        update.setMemberId(memberId);
        update.setNickName(normalized);
        update.setRealName(body.getRealName());
        update.setBirthday(body.getBirthday());
        update.setIdCard(body.getIdCard());
        update.setIdentityConfirmed(body.getIdentityConfirmed());
        memberIdentity.prepare(update, current);
        // null 表示本次不改动头像，空串表示恢复默认头像
        if (body.getAvatar() != null)
        {
            String avatar = MediaPath.normalize(body.getAvatar(), "头像");
            update.setAvatar(StringUtils.defaultIfEmpty(avatar, DEFAULT_AVATAR));
        }
        // 手机号是密码登录的账号标识，用户端只允许在为空时补充，改绑走客服或后台
        String phone = StringUtils.trim(body.getPhone());
        if (StringUtils.isNotEmpty(phone) && !phone.equals(StringUtils.trim(current.getPhone())))
        {
            if (StringUtils.isNotEmpty(current.getPhone()))
            {
                throw new ServiceException("已绑定手机号，如需更换请联系客服");
            }
            if (memberMapper.selectFyMemberByPhone(phone) != null)
            {
                throw new ServiceException("该手机号已被其他账号使用");
            }
            update.setPhone(phone);
        }
        update.setUpdateBy(OperatorUtils.current());
        update.setUpdateTime(DateUtils.getNowDate());
        try
        {
            memberMapper.updateFyMember(update);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("该手机号已被其他账号使用");
        }
        return memberProfile(memberId);
    }

    @Override
    public Map<String, Object> favoriteList(Long memberId)
    {
        requireActiveMember(memberId);
        Set<Long> activityIds = favoriteIds(memberId, FyFavorite.TYPE_ACTIVITY);
        Set<Long> storyIds = favoriteIds(memberId, FyFavorite.TYPE_STORY);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("activities", listActivities(memberId, null).stream()
                .filter(item -> activityIds.contains(item.getActivityId())).collect(Collectors.toList()));
        data.put("stories", listStories(memberId).stream()
                .filter(item -> storyIds.contains(((Number) item.get("storyId")).longValue())).collect(Collectors.toList()));
        return data;
    }

    private FyMember requireActiveMember(Long memberId)
    {
        FyMember member = memberId == null ? null : memberMapper.selectFyMemberByMemberId(memberId);
        if (member == null)
        {
            throw new ServiceException("会员不存在");
        }
        if (!STATUS_ON.equals(member.getStatus()))
        {
            throw new ServiceException("账号已停用，请重新登录", com.ruoyi.common.constant.HttpStatus.UNAUTHORIZED);
        }
        return member;
    }

    private void validateVehicle(FyVehicle vehicle)
    {
        if (vehicle == null || StringUtils.isEmpty(StringUtils.trim(vehicle.getName()))
                || StringUtils.isEmpty(StringUtils.trim(vehicle.getModel()))
                || StringUtils.isEmpty(StringUtils.trim(vehicle.getPlate())))
        {
            throw new ServiceException("请完整填写车辆名称、车型和车牌号");
        }
        if (vehicle.getName().length() > 50 || vehicle.getModel().length() > 50 || vehicle.getPlate().length() > 30)
        {
            throw new ServiceException("车辆资料长度超出限制");
        }
        vehicle.setConfigs(com.ruoyi.feiying.util.VehicleEquipment.normalize(vehicle.getConfigs(), vehicle.getEquipmentVersion()));
        // null 表示本次不改动照片，空串表示清除，其余必须是上传路径或 HTTPS 地址
        if (vehicle.getImage() != null)
        {
            vehicle.setImage(MediaPath.normalize(vehicle.getImage(), "车辆照片"));
        }
    }

    /** 上架活动列表，按分类过滤并标注收藏状态 */
    private AppActivityVo withTripRules(AppActivityVo vo)
    {
        List<Map<String,Object>> trips=operationsStore.list("select t.*,coalesce(b.paid,0) paid,coalesce(b.reserved,0) reserved,coalesce(b.drive_reserved,0) drive_reserved,coalesce(b.ride_reserved,0) ride_reserved from fy_trip t left join (select trip_id,sum(case when status in ('PAID','COMPLETED') then people else 0 end) paid,sum(people) reserved,sum(case when mode='DRIVE' then people else 0 end) drive_reserved,sum(case when mode='RIDE' then people else 0 end) ride_reserved from fy_trip_booking where status in ('UNPAID','PAID','COMPLETED') group by trip_id) b on b.trip_id=t.id where t.activity_id=?",vo.getActivityId());
        if(trips.isEmpty()) return vo;
        long minimum=Long.MAX_VALUE;int capacity=0,occupied=0,paid=0;
        Map<String,Object> commonGather=null,nextTrip=null;boolean differentGather=false;
        java.time.LocalDateTime current=com.ruoyi.feiying.operations.OperationsValues.now();
        vo.setGatherLat(null);vo.setGatherLng(null);vo.setGatherPlace("");vo.setGatherAddress("");
        for(Map<String,Object> t:trips){
            if(!Arrays.asList("OPEN","FORMED").contains(String.valueOf(t.get("status")))||!com.ruoyi.feiying.operations.OperationsValues.date(t.get("deadline")).isAfter(current))continue;
            int total=((Number)t.get("capacity")).intValue(),reserved=((Number)t.get("reserved")).intValue();
            capacity+=total;occupied+=reserved;paid+=((Number)t.get("paid")).intValue();
            boolean bookable=false;
            for(String mode:Arrays.asList("DRIVE","RIDE")) {
                long used=com.ruoyi.feiying.operations.OperationsValues.number(t,mode.toLowerCase(java.util.Locale.ROOT)+"_reserved");
                if(Math.min(total-reserved,com.ruoyi.feiying.operations.TripRules.modeCapacity(t,mode)-used)>0){
                    minimum=Math.min(minimum,((Number)t.get(mode.equals("DRIVE")?"drive_cents":"ride_cents")).longValue());
                    bookable=true;
                }
            }
            if(!bookable)continue;
            if(nextTrip==null||com.ruoyi.feiying.operations.OperationsValues.date(t.get("start_at")).isBefore(com.ruoyi.feiying.operations.OperationsValues.date(nextTrip.get("start_at"))))nextTrip=t;
            Map<String,Object> rules = com.ruoyi.feiying.operations.TripRules.read(t);
            Map<String,Object> gather=new java.util.LinkedHashMap<>();
            String name=com.ruoyi.feiying.operations.OperationsValues.text(rules,"gather_name").trim();
            String address=com.ruoyi.feiying.operations.OperationsValues.text(rules,"gather_address").trim();
            gather.put("name",name);gather.put("address",address.isEmpty()?name:address);
            boolean coordinates=rules.get("gather_lat") instanceof Number&&rules.get("gather_lng") instanceof Number;
            gather.put("lat",coordinates?((Number)rules.get("gather_lat")).doubleValue():null);
            gather.put("lng",coordinates?((Number)rules.get("gather_lng")).doubleValue():null);
            if(commonGather==null)commonGather=gather;else if(!commonGather.equals(gather))differentGather=true;
        }
        // Expose a default only when every currently bookable trip has the same complete target.
        if(commonGather!=null&&!differentGather){
            vo.setGatherPlace((String)commonGather.get("name"));vo.setGatherAddress((String)commonGather.get("address"));
            vo.setGatherLat((Double)commonGather.get("lat"));vo.setGatherLng((Double)commonGather.get("lng"));
        }
        vo.setBookable(minimum!=Long.MAX_VALUE);
        if(minimum!=Long.MAX_VALUE)vo.setPrice(BigDecimal.valueOf(minimum,2));
        // Paid registrations and temporary payment holds have different meanings.
        vo.setCapacity(capacity);vo.setJoined(paid);vo.setRemaining(minimum==Long.MAX_VALUE?0:Math.max(0,capacity-occupied));
        Map<String,Object> shown=nextTrip!=null?nextTrip:representativeTrip(trips,current);
        Object shownEnd=shown.get("end_at");
        if ("COMPLETED".equals(shown.get("status"))) {
            Map<String,Object> completion=operationsStore.one("select create_time from fy_trip_completion where trip_id=? and status='APPROVED'",shown.get("id"));
            if (completion!=null) shownEnd=completion.get("create_time");
        }
        java.time.format.DateTimeFormatter day=java.time.format.DateTimeFormatter.ofPattern("yyyy年M月d日");
        vo.setDateText(day.format(com.ruoyi.feiying.operations.OperationsValues.date(shown.get("start_at")))+" — "+day.format(com.ruoyi.feiying.operations.OperationsValues.date(shownEnd)));
        vo.setRecruitStatus(minimum!=Long.MAX_VALUE?"招募中":closedTripStatus(shown,current));return vo;
    }

    /** Not bookable does not mean the journey has ended: explain the actual trip state. */
    private Map<String,Object> representativeTrip(List<Map<String,Object>> trips, java.time.LocalDateTime current)
    {
        java.util.Comparator<Map<String,Object>> byStart=java.util.Comparator.comparing(
                t -> com.ruoyi.feiying.operations.OperationsValues.date(t.get("start_at")));
        return trips.stream()
                .filter(t -> "FORMED".equals(t.get("status")) || ("OPEN".equals(t.get("status"))
                        && com.ruoyi.feiying.operations.OperationsValues.date(t.get("start_at")).isAfter(current)))
                .min(byStart).orElseGet(() -> trips.stream().max(byStart).get());
    }
    private String closedTripStatus(Map<String,Object> trip, java.time.LocalDateTime current)
    {
        String status=String.valueOf(trip.get("status"));
        if("COMPLETED".equals(status))return "活动已结束";
        if("FAILED".equals(status))return "未成团";
        if("CANCELLED".equals(status))return "已取消";
        if(!Arrays.asList("OPEN","FORMED").contains(status))return "暂未开放";
        if("FORMED".equals(status)&&!com.ruoyi.feiying.operations.OperationsValues.date(trip.get("start_at")).isAfter(current))return "行程中";
        if(!com.ruoyi.feiying.operations.OperationsValues.date(trip.get("deadline")).isAfter(current))return "报名截止";
        return "已满员";
    }

    private List<AppActivityVo> listActivities(Long memberId, String category)
    {
        FyActivity query = new FyActivity();
        query.setStatus(STATUS_ON);
        if (StringUtils.isNotEmpty(category) && !"全部".equals(category))
        {
            query.setCategory(category);
        }
        Set<Long> favorites = favoriteIds(memberId, FyFavorite.TYPE_ACTIVITY);
        List<AppActivityVo> activities = activityMapper.selectFyActivityList(query).stream()
                .map(item -> withTripRules(AppActivityVo.from(item, favorites.contains(item.getActivityId()))))
                .collect(Collectors.toList());
        activityReputation.enrich(activities);
        return activities;
    }

    @Override
    public List<FyWithdraw> withdrawList(Long memberId)
    {
        requireActiveMember(memberId);
        FyWithdraw query = new FyWithdraw();
        query.setMemberId(memberId);
        return withdrawMapper.selectFyWithdrawList(query);
    }

    /** 发布中的种草内容，附带收藏状态 */
    private List<Map<String, Object>> listStories(Long memberId)
    {
        FyStory query = new FyStory();
        query.setStatus(STATUS_ON);
        Set<Long> favorites = favoriteIds(memberId, FyFavorite.TYPE_STORY);
        List<Map<String, Object>> list = new ArrayList<>();
        for (FyStory story : storyMapper.selectFyStoryList(query))
        {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("storyId", story.getStoryId());
            item.put("title", story.getTitle());
            item.put("meta", story.getMeta());
            item.put("image", story.getImage());
            item.put("favorite", favorites.contains(story.getStoryId()));
            list.add(item);
        }
        return list;
    }

    private List<String> activityCategories()
    {
        List<String> categories = new ArrayList<>();
        categories.add("全部");
        categories.addAll(dictLabels("fy_activity_category"));
        return categories;
    }

    private List<String> dictLabels(String dictType)
    {
        return dictTypeService.selectDictDataByType(dictType).stream().map(item -> item.getDictLabel())
                .collect(Collectors.toList());
    }

    private List<FyVehicle> rawVehicles(Long memberId)
    {
        FyVehicle query = new FyVehicle();
        query.setMemberId(memberId);
        return vehicleMapper.selectFyVehicleList(query);
    }

    private List<AppVehicleVo> listVehicles(Long memberId)
    {
        return rawVehicles(memberId).stream().map(AppVehicleVo::from).collect(Collectors.toList());
    }

    private AppVehicleVo defaultVehicle(Long memberId)
    {
        List<AppVehicleVo> vehicles = listVehicles(memberId);
        return vehicles.isEmpty() ? null : vehicles.get(0);
    }

    /** 按名额占用情况推算招募状态，不限名额（capacity=0）时保持后台设置不变 */
    private String calcRecruitStatus(FyActivity activity)
    {
        if (activityMapper.countManualRecruitClosure(activity.getActivityId()) > 0) return null;
        int capacity = activity.getCapacity() == null ? 0 : activity.getCapacity();
        int joined = activity.getJoined() == null ? 0 : activity.getJoined();
        if (capacity <= 0)
        {
            return null;
        }
        if (joined >= capacity)
        {
            return RECRUIT_CLOSED;
        }
        return capacity - joined <= 6 ? "即将满员" : "招募中";
    }

    /** 档案完整度：按已填字段与改装配置数量估算 */
    private int calcCompletion(FyVehicle vehicle)
    {
        int filled = 0;
        int total = 5;
        if (StringUtils.isNotEmpty(vehicle.getName())) filled++;
        if (StringUtils.isNotEmpty(vehicle.getModel())) filled++;
        if (StringUtils.isNotEmpty(vehicle.getPlate())) filled++;
        if (StringUtils.isNotEmpty(vehicle.getPurchaseDate())) filled++;
        if (StringUtils.isNotEmpty(vehicle.getConfigs())) filled++;
        return (int) Math.round(filled * 100.0 / total);
    }

    private boolean isFavorite(Long memberId, String type, Long targetId)
    {
        return favoriteMapper.selectFavorite(memberId, type, targetId) != null;
    }

    private Set<Long> favoriteIds(Long memberId, String type)
    {
        if (memberId == null)
        {
            return new HashSet<>();
        }
        return new HashSet<>(favoriteMapper.selectTargetIds(memberId, type));
    }

    private Map<String, Object> metric(String label, Number value)
    {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("label", label);
        item.put("value", value);
        return item;
    }
}
