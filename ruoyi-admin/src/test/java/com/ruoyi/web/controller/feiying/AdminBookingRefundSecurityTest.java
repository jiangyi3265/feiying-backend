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
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import com.ruoyi.common.core.domain.entity.SysUser;
import com.ruoyi.common.core.domain.model.LoginUser;
import com.ruoyi.feiying.operations.AdminBookingRefunds;
import com.ruoyi.framework.web.service.PermissionService;

class AdminBookingRefundSecurityTest {
    AnnotationConfigApplicationContext context;
    AdminBookingRefundController controller;
    AdminBookingRefunds refunds;
    @Configuration
    @EnableGlobalMethodSecurity(prePostEnabled=true)
    static class Config {
        @Bean(name="ss") PermissionService permissions(){return new PermissionService();}
        @Bean AdminBookingRefunds refunds(){return mock(AdminBookingRefunds.class);}
        @Bean AdminBookingRefundController controller(AdminBookingRefunds refunds){return new AdminBookingRefundController(refunds);}
    }
    @BeforeEach void setup(){RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(new MockHttpServletRequest()));context=new AnnotationConfigApplicationContext(Config.class);controller=context.getBean(AdminBookingRefundController.class);refunds=context.getBean(AdminBookingRefunds.class);}
    @AfterEach void close(){SecurityContextHolder.clearContext();RequestContextHolder.resetRequestAttributes();context.close();}
    void login(String... permissions){
        SysUser user=new SysUser();user.setUserId(7L);user.setUserName("refund-staff");
        LoginUser login=new LoginUser(7L,1L,user,new HashSet<>(Arrays.asList(permissions)));
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(login,null,Collections.emptyList()));
    }
    @Test void viewingBookingsAloneCannotPreviewOrRefund(){deny("feiying:signup:list");}
    @Test void operationsPermissionAloneCannotPreviewOrRefund(){deny("feiying:operations:manage");}
    @Test void unrelatedStaffCannotPreviewOrRefund(){deny("feiying:activity:list");}
    void deny(String permission){
        login(permission);
        assertThrows(AccessDeniedException.class,()->controller.preview(11,new MockHttpServletResponse()));
        assertThrows(AccessDeniedException.class,()->controller.refund(11,new HashMap<>(),new MockHttpServletResponse()));
        verifyNoInteractions(refunds);
    }
    @Test void bothPermissionsAllowPreviewAndAuditedSubmission(){
        login("feiying:signup:list","feiying:operations:manage");
        when(refunds.preview(11)).thenReturn(Collections.singletonMap("can_refund",true));
        MockHttpServletResponse response=new MockHttpServletResponse();
        assertEquals(200,controller.preview(11,response).get("code"));assertEquals("no-store",response.getHeader("Cache-Control"));
        Map<String,Object> body=Collections.singletonMap("confirmed",true);
        when(refunds.refund(11,body,"refund-staff")).thenReturn(Collections.singletonMap("can_refund",false));
        assertEquals(200,controller.refund(11,body,response).get("code"));
        verify(refunds).refund(11,body,"refund-staff");
    }
}
