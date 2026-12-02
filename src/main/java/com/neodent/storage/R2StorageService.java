package com.neodent.storage;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;

import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;

import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;

import java.net.URI;
import java.time.Duration;

@Slf4j
@Service
@RequiredArgsConstructor
public class R2StorageService implements StorageService {

    @Value("${storage.r2.endpoint}")
    private String endpoint;

    @Value("${storage.r2.access-key}")
    private String accessKey;

    @Value("${storage.r2.secret-key}")
    private String secretKey;

    @Value("${storage.r2.bucket}")
    private String bucket;

    @Value("${storage.r2.public-url:}")
    private String publicUrl;

    private S3Client s3Client;
    private S3Presigner s3Presigner;

    @PostConstruct
    void inicializar() {
        if (accessKey == null || accessKey.isBlank() || secretKey == null || secretKey.isBlank() || endpoint == null || endpoint.isBlank()) {
            log.warn("Cloudflare R2 no está configurado (accessKey/secretKey/endpoint faltante). R2StorageService correrá en modo inactivo.");
            return;
        }
        try {
            AwsBasicCredentials credentials = AwsBasicCredentials.create(accessKey, secretKey);
            S3Configuration configuracionS3 = S3Configuration.builder().pathStyleAccessEnabled(true).chunkedEncodingEnabled(false).build();
            s3Client = S3Client.builder()
                    .endpointOverride(URI.create(endpoint))
                    .region(Region.of("auto"))
                    .credentialsProvider(StaticCredentialsProvider.create(credentials))
                    .serviceConfiguration(configuracionS3)
                    .build();

            s3Presigner = S3Presigner.builder()
                    .endpointOverride(URI.create(endpoint))
                    .region(Region.of("auto"))
                    .credentialsProvider(StaticCredentialsProvider.create(credentials))
                    .serviceConfiguration(configuracionS3)
                    .build();

            log.info("S3Client y S3Presigner para Cloudflare R2 inicializados correctamente.");
        } catch (Exception e) {
            log.warn("No se pudo inicializar S3Client/S3Presigner para Cloudflare R2: {}", e.getMessage());
        }
    }

    @PreDestroy
    void cerrar() {
        if (s3Presigner != null) {
            try {
                s3Presigner.close();
            } catch (Exception ignored) {}
        }
        if (s3Client != null) {
            try {
                s3Client.close();
            } catch (Exception ignored) {}
        }
    }

    @Override
    public void guardar(String clave, byte[] contenido, String contentType) {
        PutObjectRequest request = PutObjectRequest.builder().bucket(bucket).key(clave).contentType(contentType).contentLength((long) contenido.length).build();

        try {
            s3Client.putObject(request, RequestBody.fromBytes(contenido));
        } catch (S3Exception ex) {
            throw new IllegalStateException("No se pudo guardar el archivo en Cloudflare R2.", ex);
        }
    }

    @Override
    public byte[] obtener(String clave) {
        GetObjectRequest request = GetObjectRequest.builder().bucket(bucket).key(clave).build();

        try {
            return s3Client.getObjectAsBytes(request).asByteArray();
        } catch (NoSuchKeyException ex) {
            throw new IllegalStateException("El archivo solicitado no existe.", ex);

        } catch (S3Exception ex) {
            throw new IllegalStateException("No se pudo obtener el archivo desde Cloudflare R2.", ex);
        }
    }

    @Override
    public void eliminar(String clave) {

        DeleteObjectRequest request = DeleteObjectRequest.builder().bucket(bucket).key(clave).build();

        try {
            s3Client.deleteObject(request);
        } catch (S3Exception ex) {
            throw new IllegalStateException("No se pudo eliminar el archivo de Cloudflare R2.", ex);
        }
    }

    @Override
    public boolean existe(String clave) {

        HeadObjectRequest request = HeadObjectRequest.builder().bucket(bucket).key(clave).build();

        try {
            s3Client.headObject(request);
            return true;
        } catch (S3Exception ex) {
            if (ex.statusCode() == 404) { return false; }
            throw new IllegalStateException("No se pudo verificar el archivo en Cloudflare R2.", ex);
        }
    }

    @Override
    public String obtenerUrl(String clave) {
        if (publicUrl != null && !publicUrl.isBlank()) {
            String base = publicUrl.endsWith("/") ? publicUrl.substring(0, publicUrl.length() - 1) : publicUrl;
            return base + "/" + clave;
        }

        // Generar URL prefirmada temporal para visualización/descarga segura
        if (s3Presigner != null) {
            try {
                GetObjectRequest getObjectRequest = GetObjectRequest.builder()
                        .bucket(bucket)
                        .key(clave)
                        .build();

                GetObjectPresignRequest presignRequest = GetObjectPresignRequest.builder()
                        .signatureDuration(Duration.ofMinutes(60))
                        .getObjectRequest(getObjectRequest)
                        .build();

                return s3Presigner.presignGetObject(presignRequest).url().toString();
            } catch (Exception e) {
                log.warn("No se pudo generar URL prefirmada para {}: {}", clave, e.getMessage());
            }
        }

        String base = endpoint != null && endpoint.endsWith("/") ? endpoint.substring(0, endpoint.length() - 1) : endpoint;
        if (base != null && !base.contains(bucket)) {
            base = base.replace("https://", "https://" + bucket + ".");
        }
        return (base != null ? base : "") + "/" + clave;
    }
}
