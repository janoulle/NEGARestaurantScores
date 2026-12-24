package com.janeullah.healthinspectionrecords.controller;

import com.janeullah.healthinspectionrecords.events.ScheduledWebEvents;
import com.janeullah.healthinspectionrecords.events.WebEventOrchestrator;
import com.janeullah.healthinspectionrecords.services.external.firebase.FirebaseInitialization;
import com.janeullah.healthinspectionrecords.services.external.heroku.HerokuBonsaiElasticSearchDocumentService;
import com.janeullah.healthinspectionrecords.services.internal.RestaurantService;
import org.junit.Test;
import com.janeullah.healthinspectionrecords.config.MaintenanceSecurityConfiguration;
import com.janeullah.healthinspectionrecords.config.CorsConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.cache.CacheManager;
import org.springframework.test.context.junit4.SpringRunner;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Import({MaintenanceSecurityConfiguration.class, CorsConfiguration.class})
@RunWith(SpringRunner.class)
@WebMvcTest(MainController.class)
@WithMockUser(roles = "ADMIN")
public class MainControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private CacheManager cacheManager;
    @MockitoBean
    private WebEventOrchestrator webEventOrchestrator;
    @MockitoBean
    private FirebaseInitialization firebaseInitialization;
    @MockitoBean
    private HerokuBonsaiElasticSearchDocumentService herokuBonsaiElasticSearchDocumentService;
    @MockitoBean
    private RestaurantService restaurantService;
    @MockitoBean
    private ScheduledWebEvents scheduledWebEvents;

    @Test
    public void testInitializeLocalDB() throws Exception {
        mvc.perform(put("/admin/initializeLocalDB").with(csrf()))
                .andExpect(status().isOk());
    }

    @Test
    public void testInitializeFirebaseDB_Success() throws Exception {
        when(firebaseInitialization.readRecordsFromLocalAndWriteToRemote()).thenReturn(true);
        mvc.perform(put("/admin/initializeFirebaseDB").with(csrf()))
                .andExpect(status().isOk());
    }

    @Test
    public void testInitializeFirebaseDB_Failure() throws Exception {
        when(firebaseInitialization.readRecordsFromLocalAndWriteToRemote()).thenReturn(false);
        mvc.perform(put("/admin/initializeFirebaseDB").with(csrf()))
                .andExpect(status().isFailedDependency());
    }

    @Test
    public void testSeedElasticSearchDBHeroku_Success() throws Exception {
        when(herokuBonsaiElasticSearchDocumentService.handleProcessingOfData()).thenReturn(true);

        mvc.perform(post("/admin/seedElasticSearchDBHeroku").with(csrf()))
                .andExpect(status().isOk());
    }

    @Test
    public void testSeedElasticSearchDBHeroku_Failure() throws Exception {
        when(herokuBonsaiElasticSearchDocumentService.handleProcessingOfData()).thenReturn(false);

        mvc.perform(post("/admin/seedElasticSearchDBHeroku").with(csrf()))
                .andExpect(status().isBadRequest());
    }


    @Test
    public void testRunAll_Success() throws Exception {
        when(scheduledWebEvents.runAllUpdates()).thenReturn(true);

        mvc.perform(put("/admin/runAll").with(csrf()))
                .andExpect(status().isOk());
    }

    @Test
    public void testRunAll_Failure() throws Exception {
        when(scheduledWebEvents.runAllUpdates()).thenReturn(false);

        mvc.perform(put("/admin/runAll").with(csrf()))
                .andExpect(status().isBadRequest());
    }
    @Test
    public void anonymousMaintenanceRequestsNeverReachProviders() throws Exception {
        mvc.perform(put("/admin/initializeLocalDB").with(anonymous()).with(csrf())).andExpect(status().isUnauthorized());
        mvc.perform(put("/admin/initializeFirebaseDB").with(anonymous()).with(csrf())).andExpect(status().isUnauthorized());
        mvc.perform(post("/admin/seedElasticSearchDBHeroku").with(anonymous()).with(csrf())).andExpect(status().isUnauthorized());
        mvc.perform(put("/admin/runAll").with(anonymous()).with(csrf())).andExpect(status().isUnauthorized());
        mvc.perform(post("/admin/clearCaches").with(anonymous()).with(csrf())).andExpect(status().isUnauthorized());
        verifyNoInteractions(webEventOrchestrator, firebaseInitialization,
                herokuBonsaiElasticSearchDocumentService, scheduledWebEvents, cacheManager);
    }

    @Test
    public void authenticatedReaderCannotPerformMaintenance() throws Exception {
        mvc.perform(put("/admin/runAll").with(user("reader").roles("READER")).with(csrf()))
                .andExpect(status().isForbidden());
        verifyNoInteractions(scheduledWebEvents);
    }

    @Test
    public void adminWritesRequireValidCsrf() throws Exception {
        mvc.perform(put("/admin/runAll")).andExpect(status().isForbidden());
        mvc.perform(put("/admin/runAll").with(csrf().useInvalidToken())).andExpect(status().isForbidden());
        verifyNoInteractions(scheduledWebEvents);
    }

    @Test
    public void cacheClearingCannotBeTriggeredByGet() throws Exception {
        mvc.perform(get("/admin/clearCaches")).andExpect(status().isMethodNotAllowed());
        verifyNoInteractions(cacheManager);
    }

    @Test
    public void authorizedCacheClearingUsesPost() throws Exception {
        when(cacheManager.getCacheNames()).thenReturn(java.util.List.of("synthetic"));
        org.springframework.cache.Cache cache = mock(org.springframework.cache.Cache.class);
        when(cacheManager.getCache("synthetic")).thenReturn(cache);
        mvc.perform(post("/admin/clearCaches").with(csrf())).andExpect(status().isOk());
        verify(cache).clear();
    }

    @Test
    public void adminCanRetrieveCsrfTokenButAnonymousCallerCannot() throws Exception {
        mvc.perform(get("/admin/csrf"))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.token").isNotEmpty());
        mvc.perform(get("/admin/csrf").with(anonymous())).andExpect(status().isUnauthorized());
    }

    @Test
    public void emptyDefaultUserStoreDoesNotAcceptBootDefaultCredentials() throws Exception {
        mvc.perform(get("/admin/csrf").with(anonymous()).with(httpBasic("user", "synthetic-invalid")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    public void anonymousRepositoryWritesAreAlsoDenied() throws Exception {
        mvc.perform(post("/inspectionReports").with(anonymous()).with(csrf())).andExpect(status().isUnauthorized());
        mvc.perform(patch("/restaurants/1").with(anonymous()).with(csrf())).andExpect(status().isUnauthorized());
        mvc.perform(delete("/violations/1").with(anonymous()).with(csrf())).andExpect(status().isUnauthorized());
        mvc.perform(get("/actuator/env").with(anonymous())).andExpect(status().isUnauthorized());
    }
    @Test
    public void crossOriginMaintenancePreflightIsDenied() throws Exception {
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options("/admin/runAll")
                .with(anonymous()).header("Origin", "https://untrusted.example")
                .header("Access-Control-Request-Method", "PUT")).andExpect(status().isForbidden());
        verifyNoInteractions(scheduledWebEvents);
    }
}
