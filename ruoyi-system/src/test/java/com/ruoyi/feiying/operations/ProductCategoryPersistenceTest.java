package com.ruoyi.feiying.operations;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.SqlSessionFactoryBean;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.util.ReflectionTestUtils;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.feiying.domain.FyProductCategory;
import com.ruoyi.feiying.mapper.FyProductCategoryMapper;
import com.ruoyi.feiying.mapper.FyProductMapper;
import com.ruoyi.feiying.service.BusinessValidator;
import com.ruoyi.feiying.service.impl.FyProductCategoryServiceImpl;

/** Uses the real service and MyBatis mapper with an isolated in-memory database. */
class ProductCategoryPersistenceTest {
    RegressionDatabase db;
    FyProductCategoryMapper mapper;
    FyProductCategoryServiceImpl service;

    @BeforeEach void setup() throws Exception {
        db = new RegressionDatabase();
        db.schema("create table fy_product_category(category_id bigint auto_increment primary key, label varchar(30) not null, icon varchar(10) default '', order_num int default 0, status char(1) default '0', create_by varchar(64) default '', create_time timestamp, update_by varchar(64) default '', update_time timestamp)");
        SqlSessionFactoryBean factory = new SqlSessionFactoryBean();
        factory.setDataSource(db.source);
        factory.setTypeAliasesPackage("com.ruoyi.feiying.domain");
        factory.setMapperLocations(new ClassPathResource("mapper/feiying/FyProductCategoryMapper.xml"));
        mapper = new SqlSessionTemplate(factory.getObject()).getMapper(FyProductCategoryMapper.class);
        service = new FyProductCategoryServiceImpl();
        ReflectionTestUtils.setField(service, "businessValidator", new BusinessValidator());
        ReflectionTestUtils.setField(service, "fyProductCategoryMapper", mapper);
        ReflectionTestUtils.setField(service, "productMapper", mock(FyProductMapper.class));
    }

    @Test void newFormPayloadWithNoIconPersistsAndCanBeReadAgain() throws Exception {
        FyProductCategory category = new ObjectMapper().readValue("{\"label\":\"露营装备\",\"orderNum\":0,\"status\":\"0\"}", FyProductCategory.class);
        assertEquals(1, service.insertFyProductCategory(category));
        assertNotNull(category.getCategoryId());
        FyProductCategory saved = mapper.selectFyProductCategoryByCategoryId(category.getCategoryId());
        assertEquals("露营装备", saved.getLabel());
        assertEquals("", saved.getIcon());
        assertEquals("0", saved.getStatus());
    }

    @Test void repeatedNameIsRejectedWithoutCreatingAnotherRow() {
        FyProductCategory first = new FyProductCategory(); first.setLabel("救援装备");
        service.insertFyProductCategory(first);
        FyProductCategory duplicate = new FyProductCategory(); duplicate.setLabel(" 救援装备 ");
        ServiceException error = assertThrows(ServiceException.class, () -> service.insertFyProductCategory(duplicate));
        assertEquals("分类名称已存在", error.getMessage());
        assertEquals(1, mapper.selectFyProductCategoryList(new FyProductCategory()).size());
    }

    @Test void emptyNameIsRejectedBeforeInsertion() {
        FyProductCategory category = new FyProductCategory(); category.setLabel("  ");
        assertThrows(ServiceException.class, () -> service.insertFyProductCategory(category));
        assertTrue(mapper.selectFyProductCategoryList(new FyProductCategory()).isEmpty());
    }
}
