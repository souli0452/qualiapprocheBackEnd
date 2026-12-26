package com.qualiapproche.contexte.config;

import com.qualiapproche.storage.StorageException;
import com.qualiapproche.storage.StorageProperties;
import com.qualiapproche.storage.StorageService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;

/**
 * Fournit un StorageService de remplacement quand MinIO n'est pas configuré.
 * Le service démarre normalement ; seul le dépôt effectif d'un fichier est refusé.
 */
@Configuration
@EnableConfigurationProperties(StorageProperties.class)
class StorageStubConfig {

    @Bean
    @ConditionalOnMissingBean(StorageService.class)
    StorageService storageServiceStub(StorageProperties properties) {
        return new StorageService(null, properties) {
            private StorageException erreur() {
                return new StorageException(
                        "Le serveur de fichiers n'est pas configuré "
                        + "(MINIO_ACCESS_KEY et MINIO_SECRET_KEY sont requis).");
            }
            @Override
            public String uploadFile(MultipartFile f, String... d) throws Exception {
                throw erreur();
            }
            @Override
            public String uploadContent(byte[] c, String n, String t, String... d) throws Exception {
                throw erreur();
            }
            @Override
            public InputStream downloadFile(String o) throws Exception {
                throw erreur();
            }
            @Override
            public void deleteFile(String o) throws Exception {
                throw erreur();
            }
        };
    }
}
