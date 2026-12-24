package com.janeullah.healthinspectionrecords.controller;

import com.janeullah.healthinspectionrecords.services.external.firebase.FirebaseInitialization;
import org.junit.Test;
import com.janeullah.healthinspectionrecords.config.MaintenanceSecurityConfiguration;
import com.janeullah.healthinspectionrecords.config.CorsConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit4.SpringRunner;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

//https://spring.io/guides/gs/testing-web/
//https://docs.spring.io/spring-boot/docs/current/reference/html/boot-features-testing.html
//https://spring.io/blog/2016/04/15/testing-improvements-in-spring-boot-1-4
@Import({MaintenanceSecurityConfiguration.class, CorsConfiguration.class})
@RunWith(SpringRunner.class)
@WebMvcTest(HealthCheckController.class)
public class HealthCheckControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private FirebaseInitialization firebaseInitialization;

    @Test
    public void testCheckIsAlive() throws Exception {
        mvc.perform(get("/healthcheck/isAlive"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("OK")));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    public void testIsFirebaseInitialized_True() throws Exception {
        when(firebaseInitialization.isDatabaseInitialized()).thenReturn(true);
        mvc.perform(get("/healthcheck/testFirebaseConnectivity"))
                .andDo(print())
                .andExpect(status().isOk());
        verify(firebaseInitialization, never()).printCounties();
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    public void uninitializedFirebaseReturnsStatusWithoutReadingRecords() throws Exception {
        when(firebaseInitialization.isDatabaseInitialized()).thenReturn(false);
        mvc.perform(get("/healthcheck/testFirebaseConnectivity"))
                .andExpect(status().isFailedDependency());
        verify(firebaseInitialization, never()).printCounties();
    }
    @Test
    public void anonymousCallerCannotInspectProviderConnectivity() throws Exception {
        mvc.perform(get("/healthcheck/testFirebaseConnectivity")).andExpect(status().isUnauthorized());
        org.mockito.Mockito.verifyNoInteractions(firebaseInitialization);
    }
}
