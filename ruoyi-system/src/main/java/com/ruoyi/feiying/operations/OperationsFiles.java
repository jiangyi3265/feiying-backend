package com.ruoyi.feiying.operations;
import static com.ruoyi.feiying.operations.OperationsValues.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import javax.imageio.*;
import javax.imageio.stream.ImageInputStream;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import com.ruoyi.common.config.RuoYiConfig;
import com.ruoyi.common.exception.ServiceException;

@Service
public class OperationsFiles {
    private final OperationsStore db;private final OperationsService service;private final Environment env;
    public OperationsFiles(OperationsStore db,OperationsService service,Environment env){this.db=db;this.service=service;this.env=env;}
    public Map<String,Object> upload(long owner,MultipartFile file,boolean contract){if(owner>0)service.member(owner);check(file!=null&&!file.isEmpty()&&file.getSize()<=10*1024*1024,"请选择不超过10MB的文件");check(db.count("select count(*) from fy_private_file where member_id=? and create_time>date_sub(now(),interval 1 hour)",owner)<40,"上传过于频繁，请稍后重试");
        try{byte[] data=file.getBytes();String media,suffix;if(contract){check(data.length>5&&new String(data,0,5,java.nio.charset.StandardCharsets.US_ASCII).equals("%PDF-"),"合同请上传PDF文件");media="application/pdf";suffix=".pdf";}
            else{try(ImageInputStream input=ImageIO.createImageInputStream(new ByteArrayInputStream(data))){Iterator<ImageReader> readers=ImageIO.getImageReaders(input);check(readers.hasNext(),"请选择JPG或PNG行驶证图片");ImageReader reader=readers.next();try{reader.setInput(input);String format=reader.getFormatName().toLowerCase(Locale.ROOT);check(Arrays.asList("jpeg","jpg","png").contains(format)&&((long)reader.getWidth(0)*reader.getHeight(0))<=40000000,"图片格式或尺寸不支持");suffix="png".equals(format)?".png":".jpg";media="png".equals(format)?"image/png":"image/jpeg";}finally{reader.dispose();}}}
            Path root=Paths.get(env.getProperty("FEIYING_PRIVATE_DIR",System.getProperty("user.dir")+"/../feiying-private")).toAbsolutePath().normalize();Path publicRoot=Paths.get(RuoYiConfig.getProfile()).toAbsolutePath().normalize();check(!root.startsWith(publicRoot),"证件存储目录不得位于公开上传目录内");Files.createDirectories(root);String id=no("PF");Path target=root.resolve(id+suffix);Files.write(target,data,StandardOpenOption.CREATE_NEW);
            db.update("insert into fy_private_file(id,member_id,filename,media_type,storage_path) values(?,?,?,?,?)",id,owner,contract?"活动合同.pdf":"行驶证"+suffix,media,target.toString());return map("id",id,"filename",contract?"活动合同.pdf":"行驶证"+suffix);
        }catch(ServiceException e){throw e;}catch(Exception e){throw new ServiceException("文件保存失败，请稍后重试");}
    }
    public Map<String,Object> file(long owner,String id,boolean admin){Map<String,Object> file=db.required("select * from fy_private_file where id=?",id);if(!admin){service.member(owner);check(number(file,"member_id")==owner||db.count("select count(*) from fy_trip_booking where member_id=? and contract_file=?",owner,id)>0,"无权读取该文件");}service.audit(admin?"admin":"member:"+owner,"PRIVATE_FILE",0,"读取受保护文件");return file;}
    public byte[] bytes(Map<String,Object> file){try{return Files.readAllBytes(Paths.get(text(file,"storage_path")));}catch(IOException e){throw new ServiceException("文件暂时无法读取");}}
}
