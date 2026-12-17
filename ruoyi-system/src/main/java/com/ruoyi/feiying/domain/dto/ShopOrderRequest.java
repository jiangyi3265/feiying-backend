package com.ruoyi.feiying.domain.dto;

import javax.validation.constraints.*;

/** Client provides selection and delivery details, never price, owner or status. */
public class ShopOrderRequest {
    @NotNull @Positive public Long productId;
    @Positive public Long quotedUnitCents;
    @Min(1) @Max(99) public int quantity = 1;
    @NotBlank @Pattern(regexp="[A-Za-z0-9_-]{8,64}") public String requestId;
    @NotBlank @Size(max=40) public String recipient;
    @NotBlank @Pattern(regexp="1[3-9][0-9]{9}") public String phone;
    @NotBlank @Size(min=5,max=300) public String address;
}
