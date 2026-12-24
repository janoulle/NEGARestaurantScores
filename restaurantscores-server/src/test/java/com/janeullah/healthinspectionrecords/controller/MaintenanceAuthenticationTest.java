package com.janeullah.healthinspectionrecords.controller;

import com.janeullah.healthinspectionrecords.config.MaintenanceSecurityConfiguration;
import com.janeullah.healthinspectionrecords.config.CorsConfiguration;
import com.janeullah.healthinspectionrecords.services.external.firebase.FirebaseInitialization;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit4.SpringRunner;
import org.springframework.test.web.servlet.MockMvc;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@RunWith(SpringRunner.class)
@WebMvcTest(HealthCheckController.class)
@Import({MaintenanceSecurityConfiguration.class, CorsConfiguration.class})
public class MaintenanceAuthenticationTest {
    @Autowired private MockMvc mvc;
    @MockitoBean private FirebaseInitialization firebaseInitialization;
    // Generated only inside the isolated test runner, never a live account.
    private static final String SYNTHETIC_HASH = "{bcrypt}" + new BCryptPasswordEncoder().encode("synthetic-only");

    @DynamicPropertySource
    static void settings(DynamicPropertyRegistry properties) {
        properties.add("maintenance.admin.username", () -> "synthetic-admin");
        properties.add("maintenance.admin.password-hash", () -> SYNTHETIC_HASH);
    }

    @Test
    public void configuredAdministratorAuthenticatesThroughActualBasicFilter() throws Exception {
        when(firebaseInitialization.isDatabaseInitialized()).thenReturn(true);
        mvc.perform(get("/healthcheck/testFirebaseConnectivity")
                .with(httpBasic("synthetic-admin", "synthetic-only"))).andExpect(status().isOk());
        verify(firebaseInitialization).isDatabaseInitialized();
    }

    @Test
    public void incorrectPasswordNeverReachesProvider() throws Exception {
        mvc.perform(get("/healthcheck/testFirebaseConnectivity")
                .with(httpBasic("synthetic-admin", "incorrect-synthetic-input"))).andExpect(status().isUnauthorized());
        verifyNoInteractions(firebaseInitialization);
    }
}
