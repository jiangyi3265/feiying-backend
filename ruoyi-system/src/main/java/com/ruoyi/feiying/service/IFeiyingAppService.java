package com.ruoyi.feiying.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import com.ruoyi.feiying.domain.FySignup;
import com.ruoyi.feiying.domain.FyVehicle;
import com.ruoyi.feiying.domain.dto.AppProfileRequest;
import com.ruoyi.feiying.domain.dto.AppSignupPeopleRequest;

/**
 * 用户端聚合接口
 *
 * 用户端页面一屏需要的数据在这里拼好再返回，减少小程序端的请求次数。
 *
 * @author feiying
 */
public interface IFeiyingAppService
{
    /** 发现页数据：推荐活动、活动列表、种草内容 */
    public Map<String, Object> discover(Long memberId);

    /** 集结页数据：分类与活动列表 */
    public Map<String, Object> gather(Long memberId, String category);

    /** 活动详情：活动、行程、保障 */
    public Map<String, Object> activityDetail(Long memberId, Long activityId);

    /** 商城数据：分类与商品 */
    public Map<String, Object> mall(String category, String keyword);

    public Map<String, Object> storyDetail(Long memberId, Long storyId);

    public com.ruoyi.feiying.domain.FyProduct productDetail(Long productId);

    /** 我的页面：会员、报名统计、状态筛选项 */
    public Map<String, Object> memberProfile(Long memberId);

    /** 更新当前会员可编辑资料 */
    public Map<String, Object> updateMemberProfile(Long memberId, AppProfileRequest body);

    /** 当前会员收藏列表 */
    public Map<String, Object> favoriteList(Long memberId);

    /** 车辆页面：默认车辆、改装推荐 */
    public Map<String, Object> vehicleProfile(Long memberId);

    /** 车辆编辑页：当前车辆、可选配置项 */
    public Map<String, Object> vehicleForm(Long memberId, Long vehicleId);

    /** 保存车辆档案，返回车辆ID */
    public Long saveVehicle(Long memberId, FyVehicle vehicle);

    /** 设为默认车辆 */
    public int setDefaultVehicle(Long memberId, Long vehicleId);

    /** 推广看板：收益、指标、趋势、客户 */
    public Map<String, Object> promotionDashboard(Long memberId);

    /** 提交提现申请 */
    public Long createWithdraw(Long memberId, BigDecimal amount, String requestId);
    public List<com.ruoyi.feiying.domain.FyWithdraw> withdrawList(Long memberId);

    /** 提交活动报名 */
    public FySignup createSignup(Long memberId, FySignup signup);

    /** 我的报名列表 */
    public List<FySignup> signupList(Long memberId, String status);

    public Map<String, Object> signupDetail(Long memberId, Long signupId);

    /** 修改本人待付款报名人数，并原子调整金额及名额。 */
    public FySignup updateSignupPeople(Long memberId, Long signupId, AppSignupPeopleRequest body);

    /** 收藏/取消收藏，返回收藏后的状态 */
    public boolean toggleFavorite(Long memberId, String targetType, Long targetId);

    /** 手机号与密码登录，返回令牌与会员信息 */
    public Map<String, Object> login(String phone, String password);

    /** 注册会员并直接签发令牌 */
    public Map<String, Object> register(String phone, String password, String nickName, com.ruoyi.feiying.domain.dto.MemberIdentityRequest registration);
}
