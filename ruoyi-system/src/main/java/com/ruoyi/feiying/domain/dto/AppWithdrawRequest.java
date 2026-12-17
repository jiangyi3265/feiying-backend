package com.ruoyi.feiying.domain.dto;

import java.math.BigDecimal;
import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.Digits;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;

/** 用户端提现请求。 */
public class AppWithdrawRequest
{
    @NotNull(message = "提现金额不能为空")
    @DecimalMin(value = "0.01", message = "提现金额必须大于0")
    @Digits(integer = 5, fraction = 2, message = "提现金额最多保留两位小数")
    private BigDecimal amount;

    @NotBlank(message = "提现请求标识不能为空")
    @Size(max = 64, message = "提现请求标识不能超过64个字符")
    private String requestId;

    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public String getRequestId() { return requestId; }
    public void setRequestId(String requestId) { this.requestId = requestId; }
}
