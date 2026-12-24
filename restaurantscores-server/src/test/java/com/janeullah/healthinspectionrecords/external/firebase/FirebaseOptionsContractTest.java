package com.janeullah.healthinspectionrecords.external.firebase;

import com.google.firebase.FirebaseOptions;
import com.google.gson.Gson;
import com.janeullah.healthinspectionrecords.services.external.aws.AmazonS3ClientForFirebaseOperations;
import com.janeullah.healthinspectionrecords.services.external.firebase.FirebaseDataProcessing;
import com.janeullah.healthinspectionrecords.services.external.firebase.FirebaseInitialization;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.security.KeyPairGenerator;
import java.util.Base64;
import java.util.Map;
import org.junit.Test;
import org.springframework.test.util.ReflectionTestUtils;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class FirebaseOptionsContractTest {
    @Test
    public void currentCredentialParserAcceptsOnlyAnEphemeralSyntheticFixture() throws Exception {
        // Standard platform key generation is fixture setup only. No active account,
        // signing operation, authentication request or provider call is performed.
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        String encoded = Base64.getMimeEncoder(64, new byte[]{'\n'})
            .encodeToString(generator.generateKeyPair().getPrivate().getEncoded());
        String pem = "-----BEGIN PRIVATE KEY-----\n" + encoded + "\n-----END PRIVATE KEY-----\n";
        String json = new Gson().toJson(Map.of(
            "type", "service_account", "project_id", "synthetic-project",
            "private_key_id", "synthetic-key", "private_key", pem,
            "client_email", "synthetic@example.invalid", "client_id", "synthetic-client",
            "token_uri", "https://synthetic.invalid/token"));
        var s3 = mock(AmazonS3ClientForFirebaseOperations.class);
        var service = new FirebaseInitialization(mock(FirebaseDataProcessing.class), s3);
        ReflectionTestUtils.setField(service, "negaFirebaseDbUrl", "https://synthetic.invalid/database");
        try (var input = new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8))) {
            FirebaseOptions options = ReflectionTestUtils.invokeMethod(service, "getFirebaseOptions", input);
            assertNotNull(options);
            assertEquals("https://synthetic.invalid/database", options.getDatabaseUrl());
        }
        assertFalse(service.isDatabaseInitialized());
        verifyNoInteractions(s3);
    }
}
