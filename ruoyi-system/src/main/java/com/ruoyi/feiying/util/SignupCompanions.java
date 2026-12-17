package com.ruoyi.feiying.util;

import java.util.*;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.feiying.domain.SignupCompanion;

public final class SignupCompanions
{
    private static final Set<String> RELATIONS = new HashSet<>(Arrays.asList("配偶", "子女", "长辈", "副驾", "朋友", "其他"));
    private SignupCompanions() { }

    /** null 表示旧版本仅登记人数；空列表明确表示联系人独自参加。 */
    public static List<SignupCompanion> normalize(List<SignupCompanion> values, Integer peopleNum)
    {
        if (values == null) return null;
        if (values.size() > 7) throw new ServiceException("每辆车最多登记8人，含报名联系人");
        if (peopleNum != null && peopleNum != values.size() + 1)
            throw new ServiceException("参加人数需与联系人及同行人名单一致");
        List<SignupCompanion> result = new ArrayList<>();
        for (int i = 0; i < values.size(); i++)
        {
            SignupCompanion value = values.get(i);
            if (value == null) throw new ServiceException("请填写第" + (i + 1) + "位同行人信息");
            String name = trim(value.getName()), relation = trim(value.getRelation()), phone = trim(value.getPhone());
            if (name.isEmpty() || name.length() > 50 || name.chars().anyMatch(Character::isISOControl))
                throw new ServiceException("第" + (i + 1) + "位同行人姓名需为1至50字");
            if (!RELATIONS.contains(relation)) throw new ServiceException("请选择第" + (i + 1) + "位同行人与联系人的关系");
            if (!phone.isEmpty() && !phone.matches("^1[3-9]\\d{9}$"))
                throw new ServiceException("第" + (i + 1) + "位同行人手机号格式不正确，可留空使用联系人电话");
            SignupCompanion clean = new SignupCompanion();
            clean.setName(name); clean.setRelation(relation); clean.setPhone(phone);
            clean.setCompanionId(value.getCompanionId());
            clean.setIdCard(value.getIdCard());
            clean.setIdentityConfirmed(value.getIdentityConfirmed());
            result.add(clean);
        }
        return result;
    }
    private static String trim(String value) { return value == null ? "" : value.trim(); }
}
