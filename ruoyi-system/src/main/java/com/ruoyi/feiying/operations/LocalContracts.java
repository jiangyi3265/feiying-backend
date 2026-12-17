package com.ruoyi.feiying.operations;
import static com.ruoyi.feiying.operations.OperationsValues.*;
import java.io.IOException;
import java.util.Map;
import org.springframework.stereotype.Service;
import com.ruoyi.common.exception.ServiceException;

@Service
public class LocalContracts {
    private final OperationsStore db;private final OperationsService service;private final OperationsFiles files;private final ContractPdf pdf;
    public LocalContracts(OperationsStore db,OperationsService service,OperationsFiles files,ContractPdf pdf){this.db=db;this.service=service;this.files=files;this.pdf=pdf;}
    public byte[] forMember(long member,long id){return export(member,id,"member:"+member);}
    public byte[] forAdmin(long user,long id){Map<String,Object>b=db.required("select member_id from fy_trip_booking where id=?",id);return export(number(b,"member_id"),id,"admin:"+user);}
    private byte[] export(long member,long id,String actor){
        Map<String,Object>b=service.booking(member,id);
        check(!text(b,"contract_snapshot").isEmpty()||!text(b,"contract_file").isEmpty(),"尚未配置合同，请联系平台");
        byte[] attachment=null;
        if(!text(b,"contract_file").isEmpty())attachment=files.bytes(files.file(member,text(b,"contract_file"),false));
        try{byte[] result=pdf.render(b,attachment);service.audit(actor,"CONTRACT_EXPORT",id,"导出本地合同PDF，身份证不包含在文件中");return result;}
        catch(IOException|IllegalArgumentException e){throw new ServiceException("合同PDF导出失败，请检查上传的PDF是否完整且未加密");}
    }
}
