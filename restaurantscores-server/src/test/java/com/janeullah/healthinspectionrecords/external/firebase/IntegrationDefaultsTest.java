package com.janeullah.healthinspectionrecords.external.firebase;

import com.janeullah.healthinspectionrecords.services.external.aws.AmazonS3ClientForFirebaseOperations;
import com.janeullah.healthinspectionrecords.services.external.firebase.FirebaseDataProcessing;
import com.janeullah.healthinspectionrecords.services.external.firebase.FirebaseInitialization;
import org.junit.Test;
import org.springframework.test.util.ReflectionTestUtils;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class IntegrationDefaultsTest {
    @Test
    public void defaultS3StateDoesNotCreateOrUseAClient() {
        var service = new AmazonS3ClientForFirebaseOperations();
        ReflectionTestUtils.invokeMethod(service, "initializeAmazon");
        assertNull(ReflectionTestUtils.getField(service, "s3client"));
        assertThrows(IllegalStateException.class, service::getFirebaseCredentials);
    }
    @Test
    public void defaultFirebaseStateDoesNotReadCredentials() {
        var s3 = mock(AmazonS3ClientForFirebaseOperations.class);
        var processing = mock(FirebaseDataProcessing.class);
        var service = new FirebaseInitialization(processing, s3);
        ReflectionTestUtils.invokeMethod(service, "connectToFirebaseApp");
        assertFalse(service.isDatabaseInitialized());
        assertFalse(service.readRecordsFromLocalAndWriteToRemote());
        verifyNoInteractions(s3, processing);
    }
    @Test
    public void enabledFirebaseRejectsNonHttpsBeforeReadingCredentials() {
        var s3 = mock(AmazonS3ClientForFirebaseOperations.class);
        var service = new FirebaseInitialization(mock(FirebaseDataProcessing.class), s3);
        ReflectionTestUtils.setField(service, "integrationsEnabled", true);
        ReflectionTestUtils.setField(service, "negaFirebaseDbUrl", "http://example.invalid/database");
        assertThrows(IllegalStateException.class, () -> ReflectionTestUtils.invokeMethod(service, "connectToFirebaseApp"));
        verifyNoInteractions(s3);
    }
}
