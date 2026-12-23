package com.qualiapproche.planification.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.planification.Connexion;
import com.qualiapproche.planification.client.ReferentielClient;
import com.qualiapproche.planification.dto.ExportDto;
import com.qualiapproche.planification.dto.ExportSaisie;
import com.qualiapproche.planification.entities.ExportRapport;
import com.qualiapproche.planification.enumeration.ModeleRapport;
import com.qualiapproche.planification.enumeration.StatutExport;
import com.qualiapproche.planification.repository.ExportRapportRepository;
import com.qualiapproche.storage.RenduDocument;
import com.qualiapproche.storage.StorageService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** L'export (UC-07) : archivé et prêt, ou en échec avec sa raison, et relançable. */
class ExportServiceTest {

    private static final UUID DIRECTION = UUID.randomUUID();

    private final ExportRapportRepository depot = mock(ExportRapportRepository.class);
    private final TableauDeBordService tableaux = mock(TableauDeBordService.class);
    private final MaitriseDuProcessusService maitrises = mock(MaitriseDuProcessusService.class);
    private final ProcessusService processus = mock(ProcessusService.class);
    private final ReferentielClient referentiel = mock(ReferentielClient.class);
    private final RenduDocument rendu = mock(RenduDocument.class);
    private final StorageService stockage = mock(StorageService.class);
    private final ExportService service = new ExportService(depot, tableaux, maitrises, processus, referentiel, rendu, stockage);

    @BeforeEach
    void preparer() {
        Connexion.en(DIRECTION, TableauxDeTest.PROCESSUS);
        when(tableaux.tableauDeBord(eq(TableauxDeTest.PROCESSUS), any(), any())).thenReturn(TableauxDeTest.tableau(new BigDecimal("80")));
        when(depot.save(any(ExportRapport.class))).thenAnswer(i -> {
            ExportRapport e = i.getArgument(0);
            if (e.getId() == null) {
                e.setId(UUID.randomUUID());
                e.setDirectionId(DIRECTION);
            }
            return e;
        });
        when(rendu.rendre(any(), any())).thenReturn(new byte[]{1, 2, 3});
    }

    @AfterEach
    void deconnecter() {
        Connexion.fermer();
    }

    @Test
    @DisplayName("Un export réussi est archivé, nommé sans accents, et prêt")
    void export_pret() throws Exception {
        when(stockage.uploadContent(any(), anyString(), anyString(), any(String[].class))).thenReturn("pilotage/exports/cle.pdf");

        ExportDto export = service.exporter(TableauxDeTest.PROCESSUS,
                new ExportSaisie(null, null, ModeleRapport.SYNTHESE, RenduDocument.Format.PDF));

        assertThat(export.statut()).isEqualTo(StatutExport.PRET);
        assertThat(export.nomFichier()).isEqualTo("Tableau-de-bord_GSI_Oct-2026.pdf");
        assertThat(export.tailleOctets()).isEqualTo(3L);
        verify(maitrises, never()).lire(any());
    }

    @Test
    @DisplayName("Un serveur de fichiers en panne laisse l'export en échec, avec sa raison, puis il se relance")
    void echec_puis_relance() throws Exception {
        when(stockage.uploadContent(any(), anyString(), anyString(), any(String[].class)))
                .thenThrow(new IllegalStateException("MinIO injoignable"))
                .thenReturn("pilotage/exports/cle.docx");

        ExportDto echec = service.exporter(TableauxDeTest.PROCESSUS,
                new ExportSaisie(null, null, ModeleRapport.COMPLET, RenduDocument.Format.WORD));
        assertThat(echec.statut()).isEqualTo(StatutExport.ECHEC);
        assertThat(echec.erreur()).contains("MinIO injoignable");

        ExportRapport enregistre = ExportRapport.builder().structureId(TableauxDeTest.PROCESSUS).exerciceId(UUID.randomUUID())
                .fenetre("MOIS:2026-10-01").modele(ModeleRapport.COMPLET).format(RenduDocument.Format.WORD)
                .statut(StatutExport.ECHEC).build();
        enregistre.setId(echec.id());
        enregistre.setDirectionId(DIRECTION);
        when(depot.findById(echec.id())).thenReturn(Optional.of(enregistre));

        assertThat(service.relancer(echec.id()).statut()).isEqualTo(StatutExport.PRET);
        assertThatThrownBy(() -> service.relancer(echec.id())).isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("Sans contenu ni format, rien n'est demandé")
    void saisie_incomplete() {
        assertThatThrownBy(() -> service.exporter(TableauxDeTest.PROCESSUS, new ExportSaisie(null, null, null, null)))
                .isInstanceOf(BusinessException.class);
        verify(depot, never()).save(any());
    }
}
