package com.qualiapproche.amelioration.service;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class RetraitDuLegacyRisqueTest {
    @Test
    void migration_creeLesRemontees_etSupprimeLeLegacySansFausseReprise() throws Exception {
        String migration = Files.readString(Path.of(
                "src/main/resources/db/migration/V12__remontees_nc_et_retrait_du_legacy_risque.sql"));

        assertThat(migration).contains("CREATE TABLE public.declaration_remontee");
        assertThat(migration).contains("ADD COLUMN aucun_risque_identifie boolean");
        assertThat(migration).contains("DROP TABLE public.action_risque");
        assertThat(migration).contains("DROP TABLE public.risque");
        assertThat(migration).contains("Aucune reprise de données");
        assertThat(migration).doesNotContain("INSERT INTO public.risque");
    }

    @Test
    void ancienRegistre_retire_etPlusAucunLienVersLesRisques() {
        assertThat(Path.of("src/main/java/com/qualiapproche/amelioration/entities/Risque.java")).doesNotExist();
        assertThat(Path.of("src/main/java/com/qualiapproche/amelioration/controller/RisqueController.java")).doesNotExist();
        assertThat(Path.of("src/main/java/com/qualiapproche/amelioration/service/RisqueService.java")).doesNotExist();
        assertThat(Path.of("src/main/java/com/qualiapproche/amelioration/repository/RisqueRepository.java")).doesNotExist();
        assertThat(Path.of("src/main/java/com/qualiapproche/amelioration/entities/ActionRisque.java")).doesNotExist();
        assertThat(Path.of("src/main/java/com/qualiapproche/amelioration/client/RisquesClient.java")).doesNotExist();
    }
}
