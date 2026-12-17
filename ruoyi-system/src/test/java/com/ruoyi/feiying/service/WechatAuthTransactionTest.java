package com.ruoyi.feiying.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.*;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.*;
import org.mybatis.spring.SqlSessionFactoryBean;
import org.mybatis.spring.SqlSessionTemplate;
import org.apache.ibatis.session.LocalCacheScope;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;
import org.springframework.transaction.support.TransactionTemplate;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.feiying.config.WechatAuthProperties;
import com.ruoyi.feiying.domain.FyMember;
import com.ruoyi.feiying.domain.WechatIdentity;
import com.ruoyi.feiying.mapper.FyMemberMapper;
import com.ruoyi.feiying.mapper.WechatBindingMapper;

/** Real production mappers and transaction-scoped MyBatis cache; only WeChat/Redis are mocked. */
class WechatAuthTransactionTest {
    static final String APP="wx0123456789abcdef";
    JdbcTemplate jdbc;
    DataSourceTransactionManager manager;
    FyMemberMapper members;
    WechatBindingMapper bindings;
    WechatCodeClient wechat;
    AppTokenService tokens;
    WechatAuthService auth;
    ExecutorService executor;

    @BeforeEach void setup() throws Exception {
        JdbcDataSource source=new JdbcDataSource();
        source.setURL("jdbc:h2:mem:"+UUID.randomUUID()+";MODE=LEGACY;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=5000");
        jdbc=new JdbcTemplate(source);manager=new DataSourceTransactionManager(source);
        jdbc.execute("create table fy_member(member_id bigint auto_increment primary key,real_name varchar(50),birthday varchar(20),id_card_cipher varchar(500),id_card_last4 varchar(4),identity_consent_time timestamp,open_id varchar(128),phone varchar(20) default null unique,password_hash varchar(100),nick_name varchar(50),avatar varchar(500),level_name varchar(50),earnings decimal(18,2) default 0,withdrawable decimal(18,2) default 0,share_count int default 0,visit_count int default 0,convert_count int default 0,status varchar(1) default '0',del_flag varchar(1) default '0',create_by varchar(64),create_time timestamp,update_by varchar(64),update_time timestamp,remark varchar(500))");
        jdbc.execute("create table fy_member_wechat(binding_id bigint auto_increment primary key,member_id bigint not null references fy_member(member_id),app_id varchar(32) not null,open_id varchar(128) not null,union_id varchar(128),create_time timestamp not null,unique(app_id,open_id),unique(app_id,member_id))");
        jdbc.update("insert into fy_member(member_id,phone,nick_name,status,withdrawable) values(10,'13800000001','原会员','0',88)");
        SqlSessionFactoryBean factory=new SqlSessionFactoryBean();factory.setDataSource(source);
        factory.setTypeAliasesPackage("com.ruoyi.feiying.domain");
        factory.setMapperLocations(new ClassPathResource("mapper/feiying/FyMemberMapper.xml"));
        org.apache.ibatis.session.SqlSessionFactory sessions=factory.getObject();
        assertEquals(LocalCacheScope.SESSION,sessions.getConfiguration().getLocalCacheScope());
        sessions.getConfiguration().addMapper(WechatBindingMapper.class);
        SqlSessionTemplate session=new SqlSessionTemplate(sessions);
        members=session.getMapper(FyMemberMapper.class);bindings=session.getMapper(WechatBindingMapper.class);
        wechat=mock(WechatCodeClient.class);tokens=mock(AppTokenService.class);
        when(tokens.createToken(anyLong())).thenAnswer(i->"test-token-"+i.getArgument(0));
        auth=proxy(bindings);executor=Executors.newFixedThreadPool(2);
    }
    WechatAuthService proxy(WechatBindingMapper mapper) {
        WechatAuthService target=new WechatAuthService(new WechatAuthProperties(true,APP,"test-secret"),wechat,mapper,members,tokens,new MemberIdentityService(Base64.getEncoder().encodeToString(new byte[32])));
        ProxyFactory proxy=new ProxyFactory(target);proxy.setProxyTargetClass(true);
        proxy.addAdvice(new TransactionInterceptor(manager,new AnnotationTransactionAttributeSource()));
        return (WechatAuthService)proxy.getProxy();
    }
    @AfterEach void shutdown(){executor.shutdownNow();}
    void updateAccountDuringExchange(boolean delete) {
        when(wechat.exchange("fresh-code")).thenAnswer(invocation->{
            executor.submit(()->new TransactionTemplate(manager).execute(status->{
                members.lockMember(10L);
                if(delete)members.deleteFyMemberByMemberId(10L);
                else{FyMember change=new FyMember();change.setMemberId(10L);change.setStatus("1");members.updateFyMember(change);}
                return null;
            })).get(3,TimeUnit.SECONDS);
            return new WechatIdentity("openid-first",null);
        });
    }
    @Test void disableCommittedDuringWechatExchangeCannotBeHiddenBySqlSessionCache() {
        updateAccountDuringExchange(false);
        assertEquals(403,assertThrows(ServiceException.class,()->auth.bind(10L,"fresh-code")).getCode());
        assertEquals(0,jdbc.queryForObject("select count(*) from fy_member_wechat",Integer.class));
        verifyNoInteractions(tokens);
    }
    @Test void deletionCommittedDuringWechatExchangeCannotBeHiddenBySqlSessionCache() {
        updateAccountDuringExchange(true);
        assertEquals(401,assertThrows(ServiceException.class,()->auth.bind(10L,"fresh-code")).getCode());
        assertEquals(0,jdbc.queryForObject("select count(*) from fy_member_wechat",Integer.class));
        verifyNoInteractions(tokens);
    }
    @Test void distinctWechatIdentitiesCreateSeparateNullPhoneAccountsWithoutTouchingOldRights() {
        when(wechat.exchange("one")).thenReturn(new WechatIdentity("open-one",null));
        when(wechat.exchange("two")).thenReturn(new WechatIdentity("open-two",null));
        FyMember one=(FyMember)auth.login("one").get("member"),two=(FyMember)auth.login("two",WechatAuthServiceTest.registration()).get("member");
        assertNull(one.getRealName());assertNull(one.getIdCardCipher());assertNull(one.getIdentityConsentTime());
        assertNotNull(two.getIdCardCipher());assertNotNull(two.getIdentityConsentTime());
        assertNotEquals(one.getMemberId(),two.getMemberId());assertNotEquals(10L,one.getMemberId());
        assertEquals(2,jdbc.queryForObject("select count(*) from fy_member where phone is null",Integer.class));
        assertEquals(0,new BigDecimal("88").compareTo(jdbc.queryForObject("select withdrawable from fy_member where member_id=10",BigDecimal.class)));
        assertEquals(2,jdbc.queryForObject("select count(*) from fy_member_wechat",Integer.class));
        assertEquals(one.getMemberId(),((FyMember)auth.login("one").get("member")).getMemberId());
        assertEquals(3,jdbc.queryForObject("select count(*) from fy_member",Integer.class));
    }
    @Test void concurrentFirstLoginsRollbackTheLosingMemberInsert() throws Exception {
        // Force both real SELECTs to see no binding before either transaction INSERTs.
        CyclicBarrier missing=new CyclicBarrier(2);
        WechatBindingMapper synchronizedReads=new WechatBindingMapper(){
            public Long memberForWechat(String app,String open){
                Long id=bindings.memberForWechat(app,open);
                try{missing.await(3,TimeUnit.SECONDS);}catch(Exception e){throw new IllegalStateException(e);}
                return id;
            }
            public String wechatForMember(String app,Long member){return bindings.wechatForMember(app,member);}
            public int insert(Long member,String app,String open,String union){return bindings.insert(member,app,open,union);}
        };
        WechatAuthService racing=proxy(synchronizedReads);
        when(wechat.exchange(anyString())).thenReturn(new WechatIdentity("same-open",null));
        Future<Map<String,Object>> first=executor.submit(()->racing.login("code-one"));
        Future<Map<String,Object>> second=executor.submit(()->racing.login("code-two",WechatAuthServiceTest.registration()));
        int passed=0,conflicts=0;
        for(Future<Map<String,Object>> result:Arrays.asList(first,second)){
            try{assertNotNull(result.get(8,TimeUnit.SECONDS).get("token"));passed++;}
            catch(ExecutionException error){assertTrue(error.getCause() instanceof ServiceException);assertEquals(409,((ServiceException)error.getCause()).getCode());conflicts++;}
        }
        assertEquals(1,passed);assertEquals(1,conflicts);
        assertEquals(2,jdbc.queryForObject("select count(*) from fy_member",Integer.class));
        assertEquals(1,jdbc.queryForObject("select count(*) from fy_member_wechat",Integer.class));
        verify(tokens,times(1)).createToken(anyLong());
        assertNotNull(auth.login("fresh-retry").get("token"));
        assertEquals(2,jdbc.queryForObject("select count(*) from fy_member",Integer.class));
    }
}
