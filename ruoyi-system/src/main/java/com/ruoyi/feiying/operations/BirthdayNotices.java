package com.ruoyi.feiying.operations;
import static com.ruoyi.feiying.operations.OperationsValues.*;
import java.time.LocalDate;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.core.env.Environment;

@Service
public class BirthdayNotices {
    private final OperationsStore db;private final OperationsService service;private final Environment env;
    public BirthdayNotices(OperationsStore db,OperationsService service,Environment env){this.db=db;this.service=service;this.env=env;}
    @Scheduled(fixedDelay=3600000,initialDelay=60000)
    public void tick(){if(env.getProperty("FEIYING_OPERATIONS_ENABLED",Boolean.class,false))generate(now().toLocalDate());}
    public void generate(LocalDate day){
        // In non-leap years, February 29 birthdays are observed on February 28.
        String date=day.toString().substring(5),leap=!day.isLeapYear()&&"02-28".equals(date)?"02-29":date;
        long cursor=0;
        while(true){
            java.util.List<Map<String,Object>> members=db.list("select member_id from fy_member where status='0' and del_flag='0' and substring(birthday,6,5) in (?,?) and member_id>? order by member_id limit 500",date,leap,cursor);
            for(Map<String,Object> member:members){long id=number(member,"member_id");service.notice(id,"birthday:"+day.getYear()+":"+id,"BIRTHDAY","生日快乐","寰球户外生态祝您生日快乐，愿新的一岁旅途平安、精彩常伴。","pages/member/notices");cursor=id;}
            if(members.size()<500)return;
        }
    }
}
