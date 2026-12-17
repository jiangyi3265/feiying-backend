package com.ruoyi.feiying.service;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.feiying.domain.FyMember;

/** 身份证仅以独立密钥加密落库；普通接口和导出均使用脱敏字段。 */
@Service
public class MemberIdentityService
{
    private final byte[] key;
    private static final SecureRandom RANDOM = new SecureRandom();
    public static LocalDate today() { return LocalDate.now(ZoneId.of("Asia/Shanghai")); }

    public MemberIdentityService(@Value("${FEIYING_MEMBER_IDENTITY_KEY:}") String secret)
    {
        if (secret == null || secret.isEmpty()) { key = null; return; }
        try { key = Base64.getDecoder().decode(secret); }
        catch (IllegalArgumentException error) { throw new IllegalStateException("会员资料加密密钥格式不正确"); }
        if (key.length != 32) throw new IllegalStateException("会员资料加密密钥须为32字节");
    }

    public void prepareNew(FyMember member)
    {
        if (member.getRealName() == null || member.getRealName().trim().isEmpty()
                || member.getIdCard() == null || member.getIdCard().trim().isEmpty())
            throw new ServiceException("首次加入会员，请填写本人真实姓名和身份证号，用于活动保险资料准备", 428);
        prepare(member, null);
    }

    public void prepare(FyMember update, FyMember current)
    {
        // Never accept database-only values supplied by a caller.
        update.setIdCardCipher(null);
        update.setIdCardLast4(null);
        update.setIdentityConsentTime(null);
        if (update.getRealName() != null)
        {
            String name = update.getRealName().trim();
            if (name.length() > 50 || name.chars().anyMatch(Character::isISOControl))
                throw new ServiceException("真实姓名不能超过50字");
            update.setRealName(name);
        }
        if (update.getBirthday() != null && !update.getBirthday().isEmpty()) validateBirthday(update.getBirthday());
        if (update.getIdCard() != null)
        {
            String number = update.getIdCard().trim().toUpperCase(Locale.ROOT);
            if (number.isEmpty())
            {
                update.setIdCardCipher(""); update.setIdCardLast4("");
            }
            else
            {
                String birth = validateIdCard(number);
                if (!Boolean.TRUE.equals(update.getIdentityConfirmed()))
                    throw new ServiceException("请先确认会员同意将身份证信息用于活动保险资料");
                if (update.getBirthday() != null && !update.getBirthday().isEmpty() && !birth.equals(update.getBirthday()))
                    throw new ServiceException("生日与身份证出生日期不一致，请核对");
                update.setBirthday(birth);
                update.setIdCardCipher(encrypt(number));
                update.setIdCardLast4(number.substring(14));
                update.setIdentityConsentTime(new Date());
            }
        }
        String stored = update.getIdCardCipher() != null ? update.getIdCardCipher() : current == null ? null : current.getIdCardCipher();
        String name = update.getRealName() != null ? update.getRealName() : current == null ? null : current.getRealName();
        if (stored != null && !stored.isEmpty() && (name == null || name.trim().isEmpty()))
            throw new ServiceException("填写身份证号时请同时填写真实姓名");
        if (stored != null && !stored.isEmpty() && update.getIdCard() == null && update.getBirthday() != null)
        {
            String birth = validateIdCard(decrypt(stored));
            if (!birth.equals(update.getBirthday())) throw new ServiceException("生日与已保存的身份证不一致，请同时更新身份证或清除身份证资料");
        }
        update.setIdCard(null);
    }

    public static LocalDate validateBirthday(String birthday)
    {
        try
        {
            if (birthday == null || !birthday.matches("\\d{4}-\\d{2}-\\d{2}")) throw new IllegalArgumentException();
            LocalDate date = LocalDate.parse(birthday);
            if (date.isBefore(LocalDate.of(1900, 1, 1)) || date.isAfter(today())) throw new IllegalArgumentException();
            return date;
        }
        catch (RuntimeException error) { throw new ServiceException("请填写1900年至今天之间的有效公历生日"); }
    }

    public static String validateIdCard(String value)
    {
        if (value == null || !value.matches("[1-9][0-9]{16}[0-9X]")) throw new ServiceException("请填写18位居民身份证号");
        int[] weights = {7, 9, 10, 5, 8, 4, 2, 1, 6, 3, 7, 9, 10, 5, 8, 4, 2};
        int sum = 0;
        for (int i = 0; i < weights.length; i++) sum += (value.charAt(i) - '0') * weights[i];
        if ("10X98765432".charAt(sum % 11) != value.charAt(17) || "000".equals(value.substring(14, 17)))
            throw new ServiceException("身份证校验未通过，请检查号码");
        String birthday = value.substring(6, 10) + "-" + value.substring(10, 12) + "-" + value.substring(12, 14);
        validateBirthday(birthday);
        return birthday;
    }

    public String encrypt(String value)
    {
        if (key == null) throw new ServiceException("身份证资料功能尚未配置，请联系管理员");
        try
        {
            byte[] nonce = new byte[12]; RANDOM.nextBytes(nonce);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, nonce));
            return "v1:" + Base64.getEncoder().encodeToString(nonce) + ":" + Base64.getEncoder().encodeToString(cipher.doFinal(value.getBytes(StandardCharsets.UTF_8)));
        }
        catch (Exception error) { throw new ServiceException("身份证资料保存失败，请稍后重试"); }
    }

    public String decrypt(String value)
    {
        if (value == null || value.isEmpty()) return "";
        if (key == null) throw new ServiceException("身份证资料功能尚未配置，请联系管理员");
        try
        {
            String[] parts = value.split(":");
            if (parts.length != 3 || !"v1".equals(parts[0])) throw new IllegalArgumentException();
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, Base64.getDecoder().decode(parts[1])));
            return new String(cipher.doFinal(Base64.getDecoder().decode(parts[2])), StandardCharsets.UTF_8);
        }
        catch (Exception error) { throw new ServiceException("身份证资料暂时无法读取，请联系管理员核对加密配置"); }
    }

    /** 公历生日，2月29日在非闰年按2月28日提醒，跨年仍计算下一次生日。 */
    public static int birthdayInDays(String birthday, LocalDate now)
    {
        if (birthday == null || birthday.isEmpty()) return -1;
        LocalDate born = LocalDate.parse(birthday);
        LocalDate next = born.withYear(now.getYear());
        if (next.isBefore(now)) next = born.withYear(now.getYear() + 1);
        return (int) java.time.temporal.ChronoUnit.DAYS.between(now, next);
    }

    public static void prepareBirthdayFilter(FyMember query)
    {
        query.setBirthdayDates(null);
        String window = query.getBirthdayWindow();
        if (window == null || window.isEmpty()) return;
        int days;
        switch (window) { case "today": days = 1; break; case "week": days = 7; break; case "month": days = 30; break; default: throw new ServiceException("生日筛选条件无效"); }
        LocalDate now = today();
        List<String> dates = new ArrayList<>();
        for (int i = 0; i < days; i++)
        {
            LocalDate day = now.plusDays(i);
            dates.add(day.format(DateTimeFormatter.ofPattern("MM-dd")));
            if (!day.isLeapYear() && day.getMonthValue() == 2 && day.getDayOfMonth() == 28) dates.add("02-29");
        }
        query.setBirthdayDates(dates);
    }
}
