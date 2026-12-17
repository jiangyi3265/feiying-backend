package com.ruoyi.feiying.domain.dto;

import javax.validation.constraints.*;

/** Explicit write DTO: client cannot set author, timestamps or parent activity. */
public class FootprintRequest {
    @NotBlank @Size(max=80) public String title;
    @NotBlank @Size(max=2000) public String content;
    /**
     * 现场图片。地址规则与其他实体统一走 MediaPath（见 FootprintService.normalize），
     * 不在这里用正则：原先的 [a-zA-Z0-9_/-] 会把后台上传保留的中文原文件名判成非法，
     * 而且校验失败时会把正则原文回显给运营。
     */
    @NotNull @Size(max=255)
    public String image = "";
    @NotNull @Pattern(regexp="[01]") public String status = "1";
    @Pattern(regexp="[a-zA-Z0-9_-]{8,64}") public String requestId;
    @Min(0) public Integer version;
}
