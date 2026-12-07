package org.mifos.processor.bulk.file.config;

import com.amazonaws.auth.AWSCredentials;
import com.amazonaws.auth.AWSStaticCredentialsProvider;
import com.amazonaws.auth.BasicAWSCredentials;
import com.amazonaws.client.builder.AwsClientBuilder;
import com.amazonaws.services.s3.AmazonS3;
import com.amazonaws.services.s3.AmazonS3ClientBuilder;
import org.mifos.processor.bulk.properties.AwsProperties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AwsStorageConfig {

    @Bean
    @ConditionalOnProperty(value = "cloud.aws.enabled", havingValue = "true")
    public AmazonS3 s3Client(AwsProperties aws) {
        // PHEE-547: from AwsProperties, not four @Value fields
        AWSCredentials credentials = new BasicAWSCredentials(aws.credentials().accessKey(), aws.credentials().secretKey());
        String endpoint = aws.s3BaseUrl();
        String region = aws.region().staticRegion();
        return AmazonS3ClientBuilder.standard().withCredentials(new AWSStaticCredentialsProvider(credentials))
                .withPathStyleAccessEnabled(true).withEndpointConfiguration(new AwsClientBuilder.EndpointConfiguration(endpoint, region))
                .build();

    }

}
