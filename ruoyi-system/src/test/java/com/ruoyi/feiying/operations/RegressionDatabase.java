package com.ruoyi.feiying.operations;

import java.util.UUID;
import org.h2.jdbcx.JdbcDataSource;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;

/** Real local transactions and SQL; never connects to a configured application database. */
class RegressionDatabase {
    final JdbcDataSource source=new JdbcDataSource();
    final JdbcTemplate jdbc;
    final OperationsStore store;
    final DataSourceTransactionManager manager;
    RegressionDatabase(){
        source.setURL("jdbc:h2:mem:"+UUID.randomUUID()+";MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=5000");
        jdbc=new JdbcTemplate(source);jdbc.execute("create table fy_trip_completed_booking(booking_id bigint primary key,trip_id bigint not null,member_id bigint not null)");store=new OperationsStore(jdbc);manager=new DataSourceTransactionManager(source);
    }
    @SuppressWarnings("unchecked")
    <T> T transactional(T target){
        ProxyFactory proxy=new ProxyFactory(target);proxy.setProxyTargetClass(true);
        proxy.addAdvice(new TransactionInterceptor(manager,new AnnotationTransactionAttributeSource()));
        return (T)proxy.getProxy();
    }
    void schema(String... sql){for(String statement:sql)jdbc.execute(statement);}
}
