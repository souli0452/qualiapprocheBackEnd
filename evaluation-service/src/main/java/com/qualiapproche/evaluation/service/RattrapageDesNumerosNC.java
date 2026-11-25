package com.qualiapproche.evaluation.service;

import com.qualiapproche.common.dto.NonConformiteDAuditDto;
import com.qualiapproche.common.messagerie.AdressesMessagerie;
import com.qualiapproche.common.messagerie.BoiteDEnvoi;
import com.qualiapproche.common.messagerie.EcartDAudit;
import com.qualiapproche.evaluation.messagerie.MessageSortant;
import com.qualiapproche.evaluation.repository.ConstatRepository;
import com.qualiapproche.evaluation.repository.NotationCritereRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Rattrape le numéro de fiche des écarts transmis avant qu'il ne soit retenu (migration V15) :
 * les rapports exportés affichaient « ouverte » au lieu du numéro (recette, obs. 24).
 *
 * <p>Le numéro vit dans la base du module Non-conformités : aucune migration SQL d'ici ne peut le
 * lire. Chaque écart concerné repart donc par le courtier, marqué « rattrapage » — amelioration-service
 * retrouve le dossier par sa clé d'origine, n'en ouvre jamais, et répond par le même chemin qu'une
 * transmission ordinaire ({@link TransmissionVersM05#inscrire}).</p>
 *
 * <p>Peu après le démarrage, puis toutes les six heures, par lots de 500 : une fois les numéros
 * inscrits, la requête ne rend plus rien et le passage est sans effet.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RattrapageDesNumerosNC {

    private final ConstatRepository constats;
    private final NotationCritereRepository notations;
    private final BoiteDEnvoi<MessageSortant> boiteDEnvoi;

    @Scheduled(initialDelayString = "${qualisira.audit.rattrapage-numeros.premier-passage:PT2M}",
            fixedDelayString = "${qualisira.audit.rattrapage-numeros.intervalle:PT6H}")
    @SchedulerLock(name = "evaluation-rattrapage-des-numeros-nc", lockAtMostFor = "PT10M", lockAtLeastFor = "PT1M")
    @Transactional
    public int rattraper() {
        int demandes = 0;
        for (var c : constats.findTop500ByNonConformiteIdIsNotNullAndNumeroNonConformiteIsNull()) {
            demander(TransmissionVersM05.CLE_CONSTAT + c.getId());
            demandes++;
        }
        for (var n : notations.findTop500ByNonConformiteIdIsNotNullAndNumeroNonConformiteIsNull()) {
            demander(TransmissionVersM05.CLE_NOTATION + n.getId());
            demandes++;
        }
        if (demandes > 0) {
            log.info("{} écart(s) transmis sans numéro de fiche : numéro redemandé au module Non-conformités.", demandes);
        }
        return demandes;
    }

    private void demander(String cle) {
        boiteDEnvoi.deposer(AdressesMessagerie.ECARTS_D_AUDIT, AdressesMessagerie.TYPE_ECART_D_AUDIT,
                EcartDAudit.builder().rattrapage(true)
                        .ecart(NonConformiteDAuditDto.builder().cleOrigine(cle).build())
                        .build());
    }
}
