package com.ruoyi.web.controller.app;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.ResponseEntity;
import com.ruoyi.common.annotation.Anonymous;
import com.ruoyi.feiying.operations.LocalContracts;
import com.ruoyi.feiying.service.AppTokenService;
import static com.ruoyi.feiying.operations.OperationsValues.map;

@Anonymous @RestController @RequestMapping("/app/operations")
public class AppLocalContractController {
    private final LocalContracts contracts;private final AppTokenService tokens;
    public AppLocalContractController(LocalContracts contracts,AppTokenService tokens){this.contracts=contracts;this.tokens=tokens;}
    @GetMapping("/bookings/{id}/contract.pdf") public ResponseEntity<byte[]> export(@PathVariable long id){return AppOperationsFilesController.response(map("media_type","application/pdf"),contracts.forMember(tokens.currentMemberId(),id));}
}
