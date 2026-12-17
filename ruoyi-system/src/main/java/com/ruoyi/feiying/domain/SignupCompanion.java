package com.ruoyi.feiying.domain;

import java.util.Objects;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.alibaba.fastjson2.annotation.JSONField;

/** 同车同行人，不包含已经填写的报名联系人。 */
public class SignupCompanion
{
    private String name;
    private String relation;
    private String phone;
    private String companionId;
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    @JSONField(serialize = false)
    private String idCard;
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private Boolean identityConfirmed;
    @JsonIgnore @JSONField(serialize = false, deserialize = false)
    private String idCardCipher;
    @JsonIgnore @JSONField(serialize = false, deserialize = false)
    private String idCardLast4;
    @JsonIgnore @JSONField(serialize = false, deserialize = false)
    private Long identityConsentTime;
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private String birthday;

    public String getCompanionId() { return companionId; }
    public void setCompanionId(String value) { companionId = value; }
    public String getIdCard() { return idCard; }
    public void setIdCard(String value) { idCard = value; }
    public Boolean getIdentityConfirmed() { return identityConfirmed; }
    public void setIdentityConfirmed(Boolean value) { identityConfirmed = value; }
    public String getIdCardCipher() { return idCardCipher; }
    public void setIdCardCipher(String value) { idCardCipher = value; }
    public String getIdCardLast4() { return idCardLast4; }
    public void setIdCardLast4(String value) { idCardLast4 = value; }
    public Long getIdentityConsentTime() { return identityConsentTime; }
    public void setIdentityConsentTime(Long value) { identityConsentTime = value; }
    public String getBirthday() { return birthday; }
    public void setBirthday(String value) { birthday = value; }
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    public String getIdCardMasked() { return idCardLast4 == null || idCardLast4.isEmpty() ? "" : "**************" + idCardLast4; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getRelation() { return relation; }
    public void setRelation(String relation) { this.relation = relation; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    @Override public boolean equals(Object other)
    {
        if (!(other instanceof SignupCompanion)) return false;
        SignupCompanion value = (SignupCompanion) other;
        return Objects.equals(name, value.name) && Objects.equals(relation, value.relation)
                && Objects.equals(phone, value.phone) && Objects.equals(idCardCipher, value.idCardCipher);
    }
    @Override public int hashCode() { return Objects.hash(name, relation, phone, idCardCipher); }
}
