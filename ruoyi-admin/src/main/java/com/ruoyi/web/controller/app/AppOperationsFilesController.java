package com.ruoyi.web.controller.app;
import static com.ruoyi.feiying.operations.OperationsValues.*;
import java.util.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.*;
import com.ruoyi.common.annotation.Anonymous;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.feiying.operations.OperationsFiles;
import com.ruoyi.feiying.service.AppTokenService;
@Anonymous @RestController @RequestMapping("/app/operations/files")
public class AppOperationsFilesController {
    private final OperationsFiles files;private final AppTokenService tokens;
    public AppOperationsFilesController(OperationsFiles files,AppTokenService tokens){this.files=files;this.tokens=tokens;}
    @PostMapping public AjaxResult upload(@RequestParam MultipartFile file){return AjaxResult.success(files.upload(tokens.currentMemberId(),file,false));}
    @GetMapping("/{id}") public ResponseEntity<byte[]> get(@PathVariable String id){Map<String,Object> file=files.file(tokens.currentMemberId(),id,false);return response(file,files.bytes(file));}
    public static ResponseEntity<byte[]> response(Map<String,Object> file,byte[] bytes){return ResponseEntity.ok().header("Cache-Control","no-store").header("X-Content-Type-Options","nosniff").header("Content-Disposition","attachment; filename=\"document"+("application/pdf".equals(text(file,"media_type"))?".pdf":".jpg")+"\"").contentType(MediaType.parseMediaType(text(file,"media_type"))).body(bytes);}
}
