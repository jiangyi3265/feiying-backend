package com.ruoyi.feiying.domain.dto;
import java.util.List;
import javax.validation.Valid;
import javax.validation.constraints.*;

public class ShopBasketRequest {
    @NotEmpty @Size(max=20) @Valid public List<@NotNull Item> items;
    @NotBlank @Pattern(regexp="[A-Za-z0-9_-]{8,64}") public String requestId;
    @NotBlank @Size(max=40) public String recipient;
    @NotBlank @Pattern(regexp="1[3-9][0-9]{9}") public String phone;
    @NotBlank @Size(min=5,max=300) public String address;
    public static class Item {
        @NotNull @Positive public Long productId;
        @NotNull @Positive public Long quotedUnitCents;
        @Min(1) @Max(99) public int quantity;
    }
}
