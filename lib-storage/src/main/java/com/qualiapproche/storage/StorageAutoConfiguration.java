package com.qualiapproche.storage;

import io.minio.MinioClient;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Conditional;

/**
 * Câblage automatique du dépôt de fichiers.
 *
 * <p>Les applications du dépôt déclarent un {@code scanBasePackages} explicite : une simple
 * {@code @Configuration} dans {@code com.qualiapproche.storage} ne serait vue par personne, et
 * chaque service aurait dû élargir son balayage. Passer par une auto-configuration enregistrée
 * dans {@code AutoConfiguration.imports} suffit : ajouter la dépendance {@code lib-storage}
 * apporte le service, sans une ligne de configuration côté hôte.</p>
 *
 * <p>Le câblage est conditionné à {@code minio.url} et aux deux clés ({@link StockageRenseigne}) —
 * un service qui ne dépose aucun fichier, ou dont le serveur de fichiers n'est pas encore configuré,
 * porte la dépendance sans tomber au démarrage.</p>
 */
@AutoConfiguration
@ConditionalOnClass(MinioClient.class)
@Conditional(StockageRenseigne.class)
@EnableConfigurationProperties(StorageProperties.class)
public class StorageAutoConfiguration {

    /** Établir la connexion au serveur de fichiers. */
    static final long DELAI_CONNEXION_MS = 5_000;
    /** Envoyer ou recevoir un fichier : assez pour une pièce de 25 Mo sur une liaison lente. */
    static final long DELAI_TRANSFERT_MS = 60_000;

    /**
     * Le client du serveur de fichiers, aux délais bornés : sans eux, ceux d'OkHttp (cinq minutes)
     * gardaient la requête — et sa connexion à la base, le dépôt se faisant en transaction — tant
     * qu'un serveur de fichiers lent ne répondait pas.
     */
    @Bean
    @ConditionalOnMissingBean
    public MinioClient minioClient(StorageProperties properties) {
        MinioClient client = MinioClient.builder()
                .endpoint(properties.getUrl())
                .credentials(properties.getAccessKey(), properties.getSecretKey())
                .build();
        client.setTimeout(DELAI_CONNEXION_MS, DELAI_TRANSFERT_MS, DELAI_TRANSFERT_MS);
        return client;
    }

    @Bean
    @ConditionalOnMissingBean
    public StorageService storageService(MinioClient minioClient, StorageProperties properties) {
        return new StorageService(minioClient, properties);
    }
}
