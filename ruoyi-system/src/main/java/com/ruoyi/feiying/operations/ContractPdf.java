package com.ruoyi.feiying.operations;

import static com.ruoyi.feiying.operations.OperationsValues.*;
import java.io.*;
import java.math.BigDecimal;
import java.util.*;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.multipdf.PDFMergerUtility;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.springframework.stereotype.Component;

/** Local, portable PDF; no signing service or network access is used. */
@Component
public class ContractPdf {
    public byte[] render(Map<String,Object> booking, byte[] attachment) throws IOException {
        try (PDDocument document = new PDDocument();
             InputStream source = ContractPdf.class.getResourceAsStream("/fonts/wqy-zenhei.ttf")) {
            if (source == null) throw new IOException("Contract font unavailable");
            PDType0Font font = PDType0Font.load(document, source, true);
            document.getDocumentInformation().setTitle("寰球户外生态活动合同 - " + text(booking,"booking_no"));
            document.getDocumentInformation().setAuthor("寰球户外生态");
            @SuppressWarnings("unchecked") Map<String,Object> trip=(Map<String,Object>)booking.get("trip");
            try (Layout page = new Layout(document,font)) {
                page.paragraph("寰球户外生态 · 活动合同",22,31);
                page.paragraph("报名编号："+text(booking,"booking_no"),10,18);
                page.paragraph("本地导出文件 · 用于下载、打印和留档",10,18);
                page.section("报名信息");
                page.paragraph("活动："+text(trip,"title"),12,21);
                page.paragraph("团期："+display(trip.get("start_at"))+" 至 "+display(trip.get("end_at")),11,20);
                page.paragraph("联系人："+text(booking,"contact_name")+"    电话："+text(booking,"phone"),11,20);
                page.paragraph("参加人数："+number(booking,"people")+" 人    出行方式："+("DRIVE".equals(text(booking,"mode"))?"自驾":"拼车"),11,20);
                page.paragraph("报名金额：人民币 "+BigDecimal.valueOf(number(booking,"total_cents"),2).toPlainString()+" 元（不作为已收款凭证）",11,20);
                page.section("合同正文");
                String content=text(booking,"contract_snapshot");
                page.paragraph(content.isEmpty()?"合同正文见本文件所附平台上传 PDF。":content,11,21);
                page.section("阅读确认记录");
                page.paragraph(booking.get("acknowledged_at")==null?"尚未确认阅读":"已确认阅读，时间："+display(booking.get("acknowledged_at")),11,21);
                page.paragraph("此记录仅表示阅读确认。本文件不含电子签名或电子印章。",10,19);
                page.paragraph("合同版本标识："+text(booking,"contract_hash"),9,17);
                if(attachment!=null) page.paragraph("附件：以下附平台为本次报名保存的合同 PDF。",10,19);
            }
            int generatedPages=document.getNumberOfPages();
            for(int i=0;i<generatedPages;i++) {
                try(PDPageContentStream c=new PDPageContentStream(document,document.getPage(i),PDPageContentStream.AppendMode.APPEND,true,true)){
                    c.beginText();c.setFont(font,9);c.newLineAtOffset(48,30);c.showText("寰球户外生态  |  "+(i+1)+" / "+generatedPages);c.endText();
                }
            }
            if(attachment!=null) {
                try(PDDocument original=Loader.loadPDF(attachment)) {
                    if(original.isEncrypted()||original.getNumberOfPages()>200)throw new IOException("Contract attachment unsupported");
                    new PDFMergerUtility().appendDocument(document,original);
                }
            }
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();document.save(bytes);return bytes.toByteArray();
        }
    }
    private static String display(Object value){return value==null?"未设置":String.valueOf(value).replace('T',' ');}
    private static final class Layout implements AutoCloseable {
        final PDDocument doc;final PDType0Font font;PDPageContentStream stream;float y;
        Layout(PDDocument doc,PDType0Font font)throws IOException{this.doc=doc;this.font=font;next();}
        void next()throws IOException{if(stream!=null)stream.close();PDPage p=new PDPage(PDRectangle.A4);doc.addPage(p);stream=new PDPageContentStream(doc,p);y=790;}
        void section(String text)throws IOException{if(y<115)next();y-=16;paragraph(text,14,25);}
        void paragraph(String raw,float size,float leading)throws IOException{
            String normalized=raw.replace("\r\n","\n").replace('\r','\n').replace("\t","    ");
            for(String paragraph:normalized.split("\n",-1)){
                StringBuilder line=new StringBuilder();float width=0;
                for(int cp:paragraph.codePoints().toArray()){
                    if(Character.isISOControl(cp))continue;
                    String glyph=new String(Character.toChars(cp));
                    try{font.encode(glyph);}catch(IllegalArgumentException unsupported){glyph="[U+"+Integer.toHexString(cp).toUpperCase(Locale.ROOT)+"]";}
                    float advance=font.getStringWidth(glyph)/1000*size;
                    if(width+advance>499&&line.length()>0){line(line.toString(),size,leading);line.setLength(0);width=0;}
                    line.append(glyph);width+=advance;
                }
                line(line.toString(),size,leading);
            }
        }
        void line(String text,float size,float leading)throws IOException{
            if(y-leading<55)next();stream.beginText();stream.setFont(font,size);stream.newLineAtOffset(48,y);stream.showText(text);stream.endText();y-=leading;
        }
        public void close()throws IOException{if(stream!=null){stream.close();stream=null;}}
    }
}
