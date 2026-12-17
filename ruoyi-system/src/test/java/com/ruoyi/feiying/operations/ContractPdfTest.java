package com.ruoyi.feiying.operations;
import static com.ruoyi.feiying.operations.OperationsValues.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.text.PDFTextStripper;
import com.ruoyi.common.exception.ServiceException;

class ContractPdfTest {
    private Map<String,Object> booking(String content){return map("booking_no","TB_LOCAL_DEMO","contact_name","测试联系人","phone","13800000000","people",3,"mode","DRIVE","total_cents",25000,"contract_snapshot",content,"contract_hash","ab".repeat(32),"acknowledged_at","2026-09-24 15:30:00","trip",map("title","飞鹰越野 · 家庭出行","start_at","2027-01-02 09:00:00","end_at","2027-01-04 18:00:00"));}
    @Test void chinesePortablePdfHasReadableTextAndNoSignatureFields()throws Exception{
        byte[] bytes=new ContractPdf().render(booking("第一条 活动约定\n请按约定时间到达集合地点，遵守领队安排。\n第二条 费用说明\n费用以报名时确认的信息为准。"),null);
        try(PDDocument doc=Loader.loadPDF(bytes)){
            String text=new PDFTextStripper().getText(doc);assertTrue(text.contains("测试联系人"));assertTrue(text.contains("250.00"));assertTrue(text.contains("第一条"));assertTrue(text.contains("2026-09-24 15:30:00"));assertEquals(1,doc.getNumberOfPages());assertNull(doc.getDocumentCatalog().getAcroForm());
            for(org.apache.pdfbox.cos.COSName name:doc.getPage(0).getResources().getFontNames())assertTrue(doc.getPage(0).getResources().getFont(name).isEmbedded());
        }
        Files.createDirectories(Paths.get("target/contract-qa"));Files.write(Paths.get("target/contract-qa/sample.pdf"),bytes);
    }
    @Test void longChineseContractAndUnbrokenAsciiPaginateWithoutDroppingContent()throws Exception{
        String content="行程条款：安全出行，按时集合，费用约定清晰。\n".repeat(250)+"x".repeat(600)+"\n结束标识";
        try(PDDocument doc=Loader.loadPDF(new ContractPdf().render(booking(content),null))){String text=new PDFTextStripper().getText(doc);assertTrue(doc.getNumberOfPages()>5);assertTrue(text.contains("结束标识"));assertEquals(250,text.split("行程条款",-1).length-1);}
    }
    @Test void uploadedContractPagesAreIncludedAndMalformedFileIsRejected()throws Exception{
        byte[] attached=new ContractPdf().render(booking("附件原文保留"),null);
        try(PDDocument doc=Loader.loadPDF(new ContractPdf().render(booking(""),attached))){assertEquals(2,doc.getNumberOfPages());assertTrue(new PDFTextStripper().getText(doc).contains("附件原文保留"));}
        assertThrows(IOException.class,()->new ContractPdf().render(booking("正文"),"%PDF-invalid".getBytes()));
    }
    @Test void unauthorizedMemberCannotReachPdfOrAttachment(){
        OperationsStore db=mock(OperationsStore.class);OperationsService service=mock(OperationsService.class);OperationsFiles files=mock(OperationsFiles.class);ContractPdf pdf=mock(ContractPdf.class);
        when(service.booking(2,9)).thenThrow(new ServiceException("无权访问"));
        assertThrows(ServiceException.class,()->new LocalContracts(db,service,files,pdf).forMember(2,9));verifyNoInteractions(files,pdf);
    }
    @Test void missingContractIsNotPresentedAsAnAgreement(){
        OperationsStore db=mock(OperationsStore.class);OperationsService service=mock(OperationsService.class);OperationsFiles files=mock(OperationsFiles.class);ContractPdf pdf=mock(ContractPdf.class);
        when(service.booking(2,9)).thenReturn(booking(""));
        assertThrows(ServiceException.class,()->new LocalContracts(db,service,files,pdf).forMember(2,9));verifyNoInteractions(files,pdf);
    }
}

