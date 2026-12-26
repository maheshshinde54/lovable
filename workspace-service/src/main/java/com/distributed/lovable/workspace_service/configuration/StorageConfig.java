package com.distributed.lovable.workspace_service.configuration;


import io.minio.MinioClient;
import lombok.Data;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@Data
public class StorageConfig {

    @Value("${minio.url}")
    private String url;

    @Value("${minio.secret-key}")
    private String accessKey;

    @Value("${minio.secret-key}")
    private String secreteKey;

    @Bean
    public MinioClient minioClient() {
        return MinioClient.builder()
                          .endpoint(url)
                          .credentials(accessKey, secreteKey)
                          .build();
    }


}
