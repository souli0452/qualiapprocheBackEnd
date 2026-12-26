package com.qualiapproche.storage;

import io.minio.MinioClient;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Conditional;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;

/**
 * Câblage automatique du dépôt de fichiers.
 *
 * <p>Les applications du dépôt déclarent un {@code scanBasePackages} explicite : une simple
 * {@code @Configuration} dans {@code com.qualiapproche.storage} ne serait vue par personne, et
 * chaque service aurait dû élargir son balayage. Passer par une auto-configuration enregistrée
 * dans {@code AutoConfiguration.imports} suffit : ajouter la dépendance {@code lib-storage}
 * apporte le service, sans une ligne de configuration côté hôte.</p>
 *
 * <p>{@link MinioClient} n'est créé que si les trois clés sont renseignées ({@link StockageRenseigne}).
 * {@link StorageService} est toujours enregistré : quand le client est absent, le stub lève une
 * {@link StorageException} explicite à l'usage, sans bloquer le démarrage.</p>
 */
@AutoConfiguration
@ConditionalOnClass(MinioClient.class)
@EnableConfigurationProperties(StorageProperties.class)
public class StorageAutoConfiguration {

    /** Établir la connexion au serveur de fichiers. */
    static final long DELAI_CONNEXION_MS = 5_000;
    /** Envoyer ou recevoir un fichier : assez pour une pièce de 25 Mo sur une liaison lente. */
    static final long DELAI_TRANSFERT_MS = 60_000;

    /**
     * Le client du serveur de fichiers, aux délais bornés.
     * Créé seulement quand les trois propriétés MinIO sont renseignées.
     */
    @Bean
    @ConditionalOnMissingBean
    @Conditional(StockageRenseigne.class)
    public MinioClient minioClient(StorageProperties properties) {
        MinioClient client = MinioClient.builder()
                .endpoint(properties.getUrl())
                .credentials(properties.getAccessKey(), properties.getSecretKey())
                .build();
        client.setTimeout(DELAI_CONNEXION_MS, DELAI_TRANSFERT_MS, DELAI_TRANSFERT_MS);
        return client;
    }

    /** Service de stockage réel, câblé quand le client MinIO est disponible. */
    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnBean(MinioClient.class)
    public StorageService storageService(MinioClient minioClient, StorageProperties properties) {
        return new StorageService(minioClient, properties);
    }

    /**
     * Stub de démarrage : enregistré quand les clés MinIO sont absentes.
     * Le service démarre normalement ; seul le dépôt effectif d'un fichier est refusé,
     * avec un message qui indique ce qui manque.
     */
    @Bean
    @ConditionalOnMissingBean(StorageService.class)
    public StorageService storageServiceNonConfigure(StorageProperties properties) {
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
