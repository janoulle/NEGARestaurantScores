package com.janeullah.healthinspectionrecords.external.firebase

import com.janeullah.healthinspectionrecords.services.external.aws.AmazonS3ClientForFirebaseOperations
import com.janeullah.healthinspectionrecords.services.external.firebase.FirebaseDataProcessing
import com.janeullah.healthinspectionrecords.services.external.firebase.FirebaseInitialization
import org.springframework.test.util.ReflectionTestUtils
import software.amazon.awssdk.core.exception.SdkClientException
import software.amazon.awssdk.services.s3.model.S3Exception
import spock.lang.Specification
import spock.lang.Unroll

class FirebaseInitializationSpec extends Specification {
    def processing = Mock(FirebaseDataProcessing)
    def s3 = Mock(AmazonS3ClientForFirebaseOperations)
    def service = new FirebaseInitialization(processing, s3)

    def setup() {
        ReflectionTestUtils.setField(service, 'integrationsEnabled', true)
        ReflectionTestUtils.setField(service, 'negaFirebaseDbUrl', 'https://synthetic.invalid')
    }

    @Unroll
    def 'provider initialization errors fail closed without sensitive details: #failure.class.simpleName'() {
        given:
        s3.getFirebaseCredentials() >> { throw failure }

        when:
        ReflectionTestUtils.invokeMethod(service, 'connectToFirebaseApp')

        then:
        def error = thrown(IllegalStateException)
        error.message == 'Firebase integration initialization failed'
        error.cause == null
        !service.isDatabaseInitialized()
        0 * processing._

        where:
        failure << [
            S3Exception.builder().message('synthetic-sensitive-provider-output').statusCode(403).build(),
            SdkClientException.builder().message('synthetic-sensitive-client-output').build(),
            new IOException('synthetic-sensitive-io-output'),
            new RuntimeException('synthetic-sensitive-output')
        ]
    }
}
