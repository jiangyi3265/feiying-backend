package com.ruoyi.web.controller.feiying;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import com.ruoyi.common.utils.SecurityUtils;
import com.ruoyi.feiying.operations.LocalContracts;
import com.ruoyi.web.controller.app.AppOperationsFilesController;
import static com.ruoyi.feiying.operations.OperationsValues.map;

@RestController @RequestMapping("/feiying/operations")
public class FyLocalContractController {
    private final LocalContracts contracts;
    public FyLocalContractController(LocalContracts contracts){this.contracts=contracts;}
    @GetMapping("/bookings/{id}/contract.pdf") @PreAuthorize("@ss.hasPermi('feiying:operations:manage')")
    public ResponseEntity<byte[]> export(@PathVariable long id){return AppOperationsFilesController.response(map("media_type","application/pdf"),contracts.forAdmin(SecurityUtils.getUserId(),id));}
}
