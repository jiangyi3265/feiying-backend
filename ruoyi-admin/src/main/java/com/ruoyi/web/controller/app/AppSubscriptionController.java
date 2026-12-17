package com.ruoyi.web.controller.app;
import org.springframework.web.bind.annotation.*;
import com.ruoyi.common.annotation.Anonymous;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.feiying.operations.OperationsMessages;
@Anonymous @RestController @RequestMapping("/app/operations/subscriptions")
public class AppSubscriptionController {private final OperationsMessages messages;public AppSubscriptionController(OperationsMessages messages){this.messages=messages;}@GetMapping public AjaxResult settings(){return AjaxResult.success(messages.settings());}}
