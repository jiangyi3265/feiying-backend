package com.ruoyi.feiying.service;

import java.util.*;
import org.springframework.stereotype.Service;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.feiying.domain.SignupCompanion;
import com.ruoyi.feiying.util.SignupCompanions;

/** 同行人证件属于本次报名，不能借用会员或其他同行人的证件。 */
@Service
public class SignupIdentityService
{
    private final MemberIdentityService identity;
    public SignupIdentityService(MemberIdentityService identity) { this.identity = identity; }

    public List<SignupCompanion> prepare(List<SignupCompanion> input, Integer peopleNum,
            List<SignupCompanion> stored, boolean required, boolean createRetry)
    {
        List<SignupCompanion> result = SignupCompanions.normalize(input, peopleNum);
        if (result == null) {
            if (required) throw new ServiceException("请填写同行人名单");
            return null;
        }
        List<SignupCompanion> current = stored == null ? Collections.emptyList() : stored;
        Set<String> used = new HashSet<>(), numbers = new HashSet<>();
        for (int i = 0; i < result.size(); i++)
        {
            SignupCompanion person = result.get(i), previous = null;
            String label = "第" + (i + 1) + "位同行人：";
            String id = person.getCompanionId();
            if (id != null && !id.isEmpty()) {
                if (!used.add(id)) throw new ServiceException("同行人信息重复，请刷新后重试");
                previous = current.stream().filter(p -> id.equals(p.getCompanionId())).findFirst().orElse(null);
                if (previous == null) throw new ServiceException("同行人信息已变化，请刷新后重试");
            } else if (createRetry || (required && person.getIdCard() != null && !person.getIdCard().trim().isEmpty())) {
                // Lost-response retries still carry the original body without server-generated IDs.
                List<SignupCompanion> matches = new ArrayList<>();
                for (SignupCompanion old : current)
                    if (Objects.equals(old.getName(), person.getName()) && Objects.equals(old.getRelation(), person.getRelation())
                            && Objects.equals(old.getPhone(), person.getPhone()) && !used.contains(old.getCompanionId())) matches.add(old);
                if (matches.size() == 1) { previous = matches.get(0); used.add(previous.getCompanionId()); }
            }
            if (!createRetry && (id == null || id.isEmpty()) && current.stream().anyMatch(p -> p.getIdCardCipher() != null)
                    && !required)
                throw new ServiceException("同行人已登记保险资料，请更新小程序后再编辑");
            String number = person.getIdCard() == null ? "" : person.getIdCard().trim().toUpperCase(Locale.ROOT);
            if (!number.isEmpty()) {
                String birthday = MemberIdentityService.validateIdCard(number);
                if (!Boolean.TRUE.equals(person.getIdentityConfirmed())) throw new ServiceException(label + "请确认已获得本人或监护人同意");
                person.setCompanionId(previous == null || previous.getCompanionId() == null ? UUID.randomUUID().toString() : previous.getCompanionId());
                boolean unchanged = previous != null && number.equals(identity.decrypt(previous.getIdCardCipher()))
                        && Objects.equals(person.getName(), previous.getName());
                person.setIdCardCipher(unchanged ? previous.getIdCardCipher() : identity.encrypt(number));
                person.setIdCardLast4(number.substring(14));
                person.setBirthday(birthday);
                person.setIdentityConsentTime(unchanged ? previous.getIdentityConsentTime() : System.currentTimeMillis());
            } else if (previous != null && previous.getIdCardCipher() != null) {
                if (!Objects.equals(person.getName(), previous.getName())) throw new ServiceException(label + "姓名变更后请重新填写身份证并确认授权");
                person.setCompanionId(previous.getCompanionId());
                person.setIdCardCipher(previous.getIdCardCipher());
                person.setIdCardLast4(previous.getIdCardLast4());
                person.setBirthday(previous.getBirthday());
                person.setIdentityConsentTime(previous.getIdentityConsentTime());
                number = identity.decrypt(previous.getIdCardCipher());
            } else {
                if (required) throw new ServiceException(label + "请填写本人18位身份证号，儿童可查看户口簿");
                person.setCompanionId(null);
            }
            if (!number.isEmpty() && !numbers.add(number)) throw new ServiceException("不同同行人不能使用同一个身份证号，请核对");
            person.setIdCard(null); person.setIdentityConfirmed(null);
        }
        return result;
    }

    public List<Map<String, Object>> insuranceDetails(List<SignupCompanion> companions)
    {
        List<Map<String, Object>> result = new ArrayList<>();
        if (companions == null) return result;
        for (SignupCompanion person : companions) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("name", person.getName()); row.put("relation", person.getRelation());
            row.put("birthday", person.getBirthday()); row.put("idCard", identity.decrypt(person.getIdCardCipher()));
            result.add(row);
        }
        return result;
    }
}
