package com.janeullah.healthinspectionrecords.services.external.aws;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import java.io.InputStream;

@Service
public class AmazonS3ClientForFirebaseOperations {
    private S3Client s3client;
    @Value("${integrations.enabled:false}")
    private boolean integrationsEnabled;
    @Value("${NEGA_BUCKET_ACCESS_KEY:}")
    private String negaBucketAccessKey;
    @Value("${NEGA_BUCKET_SECRET_KEY:}")
    private String negaBucketSecretKey;
    @Value("${NEGA_BUCKET_KEY:}")
    private String negaBucketFileNameKey;
    @Value("${NEGA_BUCKET_NAME_READONLY:}")
    private String negaReadOnlyBucketName;

    @PostConstruct
    private void initializeAmazon() {
        if (!integrationsEnabled) return;
        if (negaBucketAccessKey.isBlank() || negaBucketSecretKey.isBlank() ||
            negaBucketFileNameKey.isBlank() || negaReadOnlyBucketName.isBlank()) {
            throw new IllegalStateException("Explicit S3 integration configuration is required");
        }
        s3client = S3Client.builder()
            .credentialsProvider(StaticCredentialsProvider.create(
                AwsBasicCredentials.create(negaBucketAccessKey, negaBucketSecretKey)))
            .region(Region.US_EAST_1)
            .httpClientBuilder(UrlConnectionHttpClient.builder())
            .build();
    }

    public InputStream getFirebaseCredentials() {
        if (!integrationsEnabled || s3client == null) {
            throw new IllegalStateException("External integrations are disabled");
        }
        return s3client.getObject(GetObjectRequest.builder()
            .bucket(negaReadOnlyBucketName).key(negaBucketFileNameKey).build());
    }

    @PreDestroy
    private void closeClient() {
        if (s3client != null) s3client.close();
    }
}
