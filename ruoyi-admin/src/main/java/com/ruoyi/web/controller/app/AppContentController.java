package com.ruoyi.web.controller.app;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.ruoyi.common.annotation.Anonymous;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.feiying.service.AppTokenService;
import com.ruoyi.feiying.service.IFeiyingAppService;

/**
 * 用户端内容接口（发现、集结、活动详情、商城）
 *
 * 浏览类接口允许匿名访问，会员相关字段按 X-App-Token 解析出的会员返回。
 *
 * @author feiying
 */
@Anonymous
@RestController
@RequestMapping("/app")
public class AppContentController extends BaseController
{
    @Autowired
    private IFeiyingAppService feiyingAppService;

    @Autowired
    private AppTokenService appTokenService;

    /**
     * 发现页：推荐活动、活动列表、种草内容
     */
    @GetMapping("/discover")
    public AjaxResult discover()
    {
        return success(feiyingAppService.discover(appTokenService.currentMemberIdOrNull()));
    }

    /**
     * 集结页：活动分类与列表
     */
    @GetMapping("/gather")
    public AjaxResult gather(@RequestParam(required = false) String category)
    {
        return success(feiyingAppService.gather(appTokenService.currentMemberIdOrNull(), category));
    }

    /**
     * 活动详情：活动、行程、保障
     */
    @GetMapping("/activity/{activityId}")
    public AjaxResult activity(@PathVariable("activityId") Long activityId)
    {
        return success(feiyingAppService.activityDetail(appTokenService.currentMemberIdOrNull(), activityId));
    }

    /**
     * 商城：分类与商品
     */
    @GetMapping("/mall")
    public AjaxResult mall(@RequestParam(required = false) String category,
            @RequestParam(required = false) String keyword)
    {
        return success(feiyingAppService.mall(category, keyword));
    }

    @GetMapping("/story/{storyId}")
    public AjaxResult story(@PathVariable Long storyId)
    {
        return success(feiyingAppService.storyDetail(appTokenService.currentMemberIdOrNull(), storyId));
    }

    @GetMapping("/product/{productId}")
    public AjaxResult product(@PathVariable Long productId)
    {
        return success(feiyingAppService.productDetail(productId));
    }
}
