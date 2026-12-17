package com.ruoyi.web.controller.feiying;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.context.annotation.*;
import org.springframework.security.config.annotation.method.configuration.EnableGlobalMethodSecurity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.mock.web.*;
import org.springframework.web.context.request.*;
import com.ruoyi.common.core.domain.entity.SysUser;
import com.ruoyi.common.core.domain.model.LoginUser;
import com.ruoyi.feiying.operations.AdminTripEnrollment;
import com.ruoyi.framework.web.service.PermissionService;
class AdminTripEnrollmentSecurityTest {
    AnnotationConfigApplicationContext context;AdminTripEnrollmentController controller;AdminTripEnrollment service;
    @Configuration @EnableGlobalMethodSecurity(prePostEnabled=true) static class Config {
        @Bean(name="ss") PermissionService permissions(){return new PermissionService();}
        @Bean AdminTripEnrollment enrollment(){return mock(AdminTripEnrollment.class);}
        @Bean AdminTripEnrollmentController controller(AdminTripEnrollment enrollment){return new AdminTripEnrollmentController(enrollment);}
    }
    @BeforeEach void setup(){RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(new MockHttpServletRequest()));context=new AnnotationConfigApplicationContext(Config.class);controller=context.getBean(AdminTripEnrollmentController.class);service=context.getBean(AdminTripEnrollment.class);}
    @AfterEach void close(){SecurityContextHolder.clearContext();RequestContextHolder.resetRequestAttributes();context.close();}
    void login(String permission){SysUser user=new SysUser();user.setUserId(7L);user.setUserName("staff");LoginUser login=new LoginUser(7L,1L,user,Collections.singleton(permission));SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(login,null,Collections.emptyList()));}
    @Test void ordinaryActivityEditorCannotChangeLiveLimits(){login("feiying:activity:edit");assertThrows(AccessDeniedException.class,()->controller.preview(3,new MockHttpServletResponse()));assertThrows(AccessDeniedException.class,()->controller.update(3,new HashMap<>(),new MockHttpServletResponse()));verifyNoInteractions(service);}
    @Test void operationsManagerCanUseBothEndpoints(){login("feiying:operations:manage");when(service.preview(3)).thenReturn(Collections.singletonMap("can_edit",true));assertEquals(200,controller.preview(3,new MockHttpServletResponse()).get("code"));Map<String,Object> input=Collections.singletonMap("version",0);when(service.update(3,input,"staff")).thenReturn(Collections.singletonMap("capacity",30));assertEquals(200,controller.update(3,input,new MockHttpServletResponse()).get("code"));verify(service).update(3,input,"staff");}
}
