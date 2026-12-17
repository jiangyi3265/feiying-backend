package com.ruoyi.web.controller.feiying;
import java.util.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.feiying.operations.OperationsFiles;
import com.ruoyi.web.controller.app.AppOperationsFilesController;
@RestController @RequestMapping("/feiying/operations/files")
public class FyOperationsFilesController {
    private final OperationsFiles files;public FyOperationsFilesController(OperationsFiles files){this.files=files;}
    @PostMapping @PreAuthorize("@ss.hasPermi('feiying:operations:manage')") public AjaxResult upload(@RequestParam MultipartFile file){return AjaxResult.success(files.upload(0,file,true));}
    @GetMapping("/{id}") @PreAuthorize("@ss.hasPermi('feiying:operations:manage')") public ResponseEntity<byte[]> get(@PathVariable String id){Map<String,Object> file=files.file(0,id,true);return AppOperationsFilesController.response(file,files.bytes(file));}
}
