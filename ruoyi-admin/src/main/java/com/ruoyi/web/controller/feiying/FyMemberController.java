package com.ruoyi.web.controller.feiying;

import java.util.List;
import javax.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.ruoyi.common.annotation.Log;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.enums.BusinessType;
import com.ruoyi.common.utils.poi.ExcelUtil;
import com.ruoyi.feiying.domain.FyMember;
import com.ruoyi.feiying.service.IFyMemberService;

/**
 * 飞鹰会员Controller
 *
 * @author feiying
 */
@RestController
@RequestMapping("/feiying/member")
public class FyMemberController extends BaseController
{
    @Autowired
    private com.ruoyi.feiying.service.MemberIdentityService identity;
    @Autowired
    private IFyMemberService fyMemberService;

    @Autowired
    private com.ruoyi.feiying.service.MemberPasswordService passwords;

    @PreAuthorize("@ss.hasPermi('feiying:member:resetPwd')")
    @Log(title = "重置会员密码", businessType = BusinessType.UPDATE, isSaveRequestData = false, isSaveResponseData = false)
    @PostMapping("/{memberId}/reset-password")
    public AjaxResult resetPassword(@PathVariable Long memberId, HttpServletResponse response)
    {
        response.setHeader("Cache-Control", "no-store");
        return success(passwords.reset(memberId));
    }

    /**
     * 查询飞鹰会员列表
     */
    @PreAuthorize("@ss.hasPermi('feiying:member:list')")
    @GetMapping("/list")
    public TableDataInfo list(FyMember fyMember)
    {
        startPage();
        List<FyMember> list = fyMemberService.selectFyMemberList(fyMember);
        return getDataTable(list);
    }

    /**
     * 导出飞鹰会员列表
     */
    @PreAuthorize("@ss.hasPermi('feiying:member:export')")
    @Log(title = "飞鹰会员", businessType = BusinessType.EXPORT)
    @PostMapping("/export")
    public void export(HttpServletResponse response, FyMember fyMember)
    {
        List<FyMember> list = fyMemberService.selectFyMemberList(fyMember);
        ExcelUtil<FyMember> util = new ExcelUtil<FyMember>(FyMember.class);
        util.exportExcel(response, list, "飞鹰会员数据");
    }

    /**
     * 获取飞鹰会员详细信息
     */
    @PreAuthorize("@ss.hasPermi('feiying:member:query')")
    @GetMapping(value = "/{memberId}")
    public AjaxResult getInfo(@PathVariable("memberId") Long memberId)
    {
        return success(fyMemberService.selectFyMemberByMemberId(memberId));
    }

    /**
     * 新增飞鹰会员
     */
    @PreAuthorize("@ss.hasPermi('feiying:member:add')")
    @Log(title = "飞鹰会员", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@RequestBody FyMember fyMember)
    {
        if (fyMember.getIdCard() != null && !com.ruoyi.common.utils.SecurityUtils.hasPermi("feiying:member:identity"))
            throw new com.ruoyi.common.exception.ServiceException("没有保险资料管理权限", 403);
        return toAjax(fyMemberService.insertFyMember(fyMember));
    }

    /**
     * 修改飞鹰会员
     */
    @PreAuthorize("@ss.hasPermi('feiying:member:edit')")
    @Log(title = "飞鹰会员", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@RequestBody FyMember fyMember)
    {
        if (fyMember.getIdCard() != null && !com.ruoyi.common.utils.SecurityUtils.hasPermi("feiying:member:identity"))
            throw new com.ruoyi.common.exception.ServiceException("没有保险资料管理权限", 403);
        return toAjax(fyMemberService.updateFyMember(fyMember));
    }

    @PreAuthorize("@ss.hasPermi('feiying:member:identity')")
    @Log(title = "查看会员保险资料", businessType = BusinessType.OTHER, isSaveRequestData = false, isSaveResponseData = false)
    @PostMapping("/{memberId}/insurance-identity")
    public AjaxResult insuranceIdentity(@PathVariable Long memberId, HttpServletResponse response)
    {
        response.setHeader("Cache-Control", "no-store");
        FyMember member = fyMemberService.selectFyMemberByMemberId(memberId);
        if (member == null) throw new com.ruoyi.common.exception.ServiceException("会员不存在");
        java.util.Map<String, Object> result = new java.util.LinkedHashMap<>();
        result.put("realName", member.getRealName());
        result.put("birthday", member.getBirthday());
        result.put("idCard", identity.decrypt(member.getIdCardCipher()));
        return success(result);
    }

    /**
     * 删除飞鹰会员
     */
    @PreAuthorize("@ss.hasPermi('feiying:member:remove')")
    @Log(title = "飞鹰会员", businessType = BusinessType.DELETE)
    @DeleteMapping("/{memberIds}")
    public AjaxResult remove(@PathVariable Long[] memberIds)
    {
        return toAjax(fyMemberService.deleteFyMemberByMemberIds(memberIds));
    }
}
