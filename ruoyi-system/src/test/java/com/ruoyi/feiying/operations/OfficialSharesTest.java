package com.ruoyi.feiying.operations;

import static org.junit.jupiter.api.Assertions.*;
import static com.ruoyi.feiying.operations.OperationsValues.*;
import java.nio.file.*;
import java.util.*;
import com.ruoyi.common.exception.ServiceException;
import org.junit.jupiter.api.*;
import org.springframework.core.io.FileSystemResource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.mock.web.MockMultipartFile;
import com.ruoyi.common.config.RuoYiConfig;
import com.ruoyi.common.utils.file.FileUploadUtils;
import com.ruoyi.common.utils.file.MimeTypeUtils;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import javax.imageio.ImageIO;

class OfficialSharesTest {
    RegressionDatabase db;OfficialShares shares;
    @BeforeEach void setup(){
        db=new RegressionDatabase();db.schema("create table fy_activity(activity_id bigint primary key,title varchar(200),status varchar(1),del_flag varchar(1))",
            "create table fy_operations_audit(id bigint auto_increment primary key,actor varchar(64),action varchar(64),business_id bigint,detail varchar(1000))");
        migrate(db);db.jdbc.update("insert into fy_activity values(1,'路线一','0','0'),(2,'路线草稿','1','0'),(3,'已删除路线','0','2'),(4,'路线四','0','0')");shares=db.transactional(new OfficialShares(db.store));
    }
    void migrate(RegressionDatabase target){Path p=Paths.get("../sql/feiying_migration_20261029_official_shares.sql");if(!Files.exists(p))p=Paths.get("sql/feiying_migration_20261029_official_shares.sql");new ResourceDatabasePopulator(new FileSystemResource(p)).execute(target.source);new ResourceDatabasePopulator(new FileSystemResource(p)).execute(target.source);}
    Map<String,Object> body(boolean publish){return map("request_key",UUID.randomUUID().toString(),"activity_id",1,"heading","沿途风景","content","平台自己的路线图文","images",Arrays.asList("/profile/upload/2026/10/29/route-1.jpg","/profile/upload/2026/10/29/route-2.PNG"),"publish",publish);}
    @SuppressWarnings("unchecked") List<Map<String,Object>> items(long activity,long before){return (List<Map<String,Object>>)shares.published(activity,before).get("items");}
    Map<String,Object> edit(long id,boolean publish){Map<String,Object> b=new HashMap<>(shares.list().stream().filter(r->number(r,"id")==id).findFirst().get());b.put("publish",publish);return b;}
    void act(long id,String action){shares.action(id,map("action",action,"revision",db.store.required("select revision from fy_official_share where id=?",id).get("revision")),"editor");}
    @Test void draftAndDirectPublishDoNotNeedCustomerOrBooking(){long draft=shares.save(body(false),"editor"),live=shares.save(body(true),"editor");assertEquals(2,shares.list().size());assertEquals(1,items(1,0).size());assertEquals(live,number(items(1,0).get(0),"id"));assertEquals(2,db.store.count("select count(*) from fy_operations_audit"));act(draft,"publish");assertEquals(2,items(1,0).size());}
    @Test void publicFieldsFixOfficialIdentityAndExcludeAdminFields(){Map<String,Object> b=body(true);b.put("rating",5);b.put("publisher_name","客户");b.put("source_type","CUSTOMER");shares.save(b,"private-admin");Map<String,Object> row=items(1,0).get(0);assertEquals(new HashSet<>(Arrays.asList("id","heading","content","images","source_type","publisher_name","published_on")),row.keySet());assertEquals("OFFICIAL",row.get("source_type"));assertEquals("寰球户外生态",row.get("publisher_name"));assertFalse(row.toString().contains("private-admin"));assertEquals(b.get("images"),row.get("images"));}
    @Test void hideRepublishEditAndDraftLifecycle(){long id=shares.save(body(true),"editor");act(id,"hide");assertTrue(items(1,0).isEmpty());act(id,"publish");Map<String,Object> b=edit(id,true);b.put("content","修改后内容");shares.save(b,"editor");assertEquals("修改后内容",items(1,0).get(0).get("content"));shares.save(edit(id,false),"editor");assertTrue(items(1,0).isEmpty());}
    @Test void staleEditsAndActionsCannotOverwriteNewerWork(){long id=shares.save(body(true),"editor");Map<String,Object> b=edit(id,true);act(id,"hide");assertThrows(ServiceException.class,()->shares.save(b,"other"));assertThrows(ServiceException.class,()->shares.action(id,map("action","publish","revision",1),"other"));assertTrue(items(1,0).isEmpty());}
    @Test void retriesAreIdempotentAndChangedContentNeedsEdit(){Map<String,Object> b=body(true);long id=shares.save(b,"editor");assertEquals(id,shares.save(b,"editor"));assertEquals(1,shares.list().size());b.put("content","另一内容");assertThrows(ServiceException.class,()->shares.save(b,"editor"));}
    @Test void allowsTextOnlyAndNinePhotosInChosenOrder(){Map<String,Object> b=body(true);b.put("heading","");b.put("images",Collections.emptyList());shares.save(b,"editor");assertEquals(Collections.emptyList(),items(1,0).get(0).get("images"));List<String> photos=new ArrayList<>();for(int i=9;i>=1;i--)photos.add("/profile/upload/2026/10/29/"+i+".jpg");b=body(true);b.put("images",photos);shares.save(b,"editor");assertEquals(photos,items(1,0).get(0).get("images"));}
    @Test void realUploadedChineseAndCameraFilenamesCanPublishAndEdit(@org.junit.jupiter.api.io.TempDir Path folder) throws Exception {
        RuoYiConfig config=new RuoYiConfig();String previous=RuoYiConfig.getProfile();
        try {
            config.setProfile(folder.toString());List<String> paths=new ArrayList<>();
            for(String name:Arrays.asList("微信图片_高原风景.jpg","营地 合影 (1).jpg","旅行（精选）.PNG","IMG_20261030 (2).JPEG","日落+星空.jpg","车队📷合影.jpg")) {
                String format=name.toLowerCase(Locale.ROOT).endsWith("png")?"png":"jpg";
                ByteArrayOutputStream bytes=new ByteArrayOutputStream();ImageIO.write(new BufferedImage(2,2,BufferedImage.TYPE_INT_RGB),format,bytes);
                String path=FileUploadUtils.upload(RuoYiConfig.getUploadPath(),new MockMultipartFile("file",name,"image/"+format,bytes.toByteArray()),MimeTypeUtils.IMAGE_EXTENSION);
                assertTrue(Files.isRegularFile(folder.resolve(path.substring("/profile/".length()))));paths.add(path);
            }
            Map<String,Object> b=body(true);b.put("images",paths);long id=shares.save(b,"editor");
            assertEquals(paths,items(1,0).get(0).get("images"));
            Collections.reverse(paths);b=edit(id,true);b.put("images",paths);shares.save(b,"editor");assertEquals(paths,items(1,0).get(0).get("images"));
            shares.save(edit(id,false),"editor");assertTrue(items(1,0).isEmpty());act(id,"publish");assertEquals(paths,items(1,0).get(0).get("images"));
        } finally {config.setProfile(previous);}
    }
    @Test void rejectsEncodedTraversalAndUrlDelimitersAfterFilenameCompatibilityFix(){
        for(String path:Arrays.asList("/profile/upload/./a.jpg","/profile/upload/a/../b.jpg","/profile/upload/a\\b.jpg","/profile/upload/%252e%252e/a.jpg","/profile/upload/a.jpg#b.png","/profile/upload/a.jpg?x=b.png","/profile/upload/a;path/b.jpg","/profile/upload/a\nb.jpg","/profile/upload/a\u0000b.jpg","/profile/upload/https://example.com/a.jpg")) {
            Map<String,Object> b=body(true);b.put("images",Arrays.asList(path));assertThrows(ServiceException.class,()->shares.save(b,"editor"),path);
        }
        assertTrue(shares.list().isEmpty());
    }
    @Test void rejectsUnsafeImagePathsWrongTypesAndDuplicates(){for(Object images:Arrays.asList("[]",Arrays.asList(1),Arrays.asList("https://external.example/a.jpg"),Arrays.asList("/profile/upload/../../private.jpg"),Arrays.asList("/profile/upload/%2e%2e/a.jpg"),Arrays.asList("/profile/upload/a.svg"),Arrays.asList("/profile/upload/a.jpg?x=1"),Arrays.asList("/profile/upload//a.jpg"),Arrays.asList("/profile/upload/a.jpg","/profile/upload/a.jpg"),Collections.nCopies(10,"/profile/upload/a.jpg"))){Map<String,Object> b=body(true);b.put("images",images);assertThrows(ServiceException.class,()->shares.save(b,"editor"));}assertTrue(shares.list().isEmpty());}
    @Test void rejectsEmptyOversizedContentAndAmbiguousPublish(){for(Object value:Arrays.asList("", "  ", String.join("",Collections.nCopies(2001,"长")))){Map<String,Object> b=body(true);b.put("content",value);assertThrows(ServiceException.class,()->shares.save(b,"editor"));}for(Object value:Arrays.asList("true",1)){Map<String,Object> b=body(true);b.put("publish",value);assertThrows(ServiceException.class,()->shares.save(b,"editor"));}}
    @Test void blocksDeletedUnknownRoutesAndUnpublishedRoutePublication(){for(int id:Arrays.asList(3,999)){Map<String,Object> b=body(false);b.put("activity_id",id);assertThrows(ServiceException.class,()->shares.save(b,"editor"));}Map<String,Object> draft=body(false);draft.put("activity_id",2);long id=shares.save(draft,"editor");assertThrows(ServiceException.class,()->act(id,"publish"));draft.put("publish",true);assertThrows(ServiceException.class,()->shares.save(draft,"editor"));}
    @Test void routeUnlistingAndMovingShareRespectVisibility(){long id=shares.save(body(true),"editor");db.jdbc.update("update fy_activity set status='1' where activity_id=1");assertTrue(items(1,0).isEmpty());Map<String,Object> b=edit(id,true);b.put("activity_id",4);shares.save(b,"editor");assertTrue(items(1,0).isEmpty());assertEquals(1,items(4,0).size());db.jdbc.update("update fy_activity set del_flag='2' where activity_id=4");assertTrue(items(4,0).isEmpty());}
    @Test void cursorPagesNeverDuplicateAndHideDrafts(){for(int i=0;i<13;i++)shares.save(body(true),"editor");shares.save(body(false),"editor");Map<String,Object> first=shares.published(1,0);assertEquals(true,first.get("has_more"));List<Map<String,Object>> a=items(1,0),b=items(1,number(first,"next_before_id"));assertEquals(10,a.size());assertEquals(3,b.size());Set<Long> ids=new HashSet<>();a.forEach(r->ids.add(number(r,"id")));b.forEach(r->assertTrue(ids.add(number(r,"id"))));assertEquals(false,shares.published(1,number(first,"next_before_id")).get("has_more"));}
    @Test void rejectsInvalidCursorAndUnknownAction(){assertThrows(ServiceException.class,()->shares.published(0,0));assertThrows(ServiceException.class,()->shares.published(1,-1));long id=shares.save(body(false),"editor");assertThrows(ServiceException.class,()->act(id,"delete"));}
    @Test void officialSharesNeverChangeRealReviewSummary(){ReviewInsightsTest fixture=new ReviewInsightsTest();fixture.setup();fixture.review(1,1,10,4,3,5,true,false);migrate(fixture.db);fixture.db.schema("create table fy_operations_audit(id bigint auto_increment primary key,actor varchar(64),action varchar(64),business_id bigint,detail varchar(1000))");Map<String,Object> before=fixture.service.published(101,0);OfficialShares other=fixture.db.transactional(new OfficialShares(fixture.db.store));Map<String,Object> b=body(true);b.put("activity_id",101);other.save(b,"editor");assertEquals(before,fixture.service.published(101,0));assertEquals(1,fixture.db.store.count("select count(*) from fy_trip_booking"));assertEquals(1,fixture.db.store.count("select count(*) from fy_trip_review"));}
}
