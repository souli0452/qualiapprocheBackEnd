package com.qualiapproche.referentiel.service.impl;
import com.qualiapproche.common.dto.CategorieFichierDto;
import com.qualiapproche.common.spec.Filtres;
import com.qualiapproche.referentiel.entities.CategorieFichier;
import com.qualiapproche.referentiel.entities.mappers.CategorieFichierMapper;
import com.qualiapproche.referentiel.repository.CategorieFichierRepository;
import com.qualiapproche.referentiel.repository.CategorieFichierSpecification;
import com.qualiapproche.referentiel.service.CategorieFichierService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CategorieFichierServiceImpl implements CategorieFichierService {

    /** Le tri ne survit que sur ces champs ; les autres se replient sur la date de création descendante. */
    private static final Set<String> CHAMPS_TRIABLES = Set.of(
            "libelleCategorie", "descriptionCategorie", "necessiteDemandeCreationFichier",
            "createdAt", "updateAt");

    private final CategorieFichierMapper categorieFichierMapper;
    private final CategorieFichierRepository categorieFichierRepository;


    @Override
    public CategorieFichierDto create(CategorieFichierDto categorieFichierDto) {
        CategorieFichier categorieFichier = categorieFichierMapper.toEntity(categorieFichierDto);
        return categorieFichierMapper.toDto(categorieFichierRepository.save(categorieFichier));
    }

    @Override
    public CategorieFichierDto update(CategorieFichierDto categorieFichierDto) {
        return categorieFichierRepository.findById(categorieFichierDto.getId()).map(categorieFichierExisted -> {
            categorieFichierMapper.updateEntityFromDto(categorieFichierDto, categorieFichierExisted);
            return categorieFichierMapper.toDto(categorieFichierRepository.save(categorieFichierExisted));
        }).orElseThrow(() -> new ResponseStatusException(HttpStatus.OK, "Aucune catégorie trouvée."));
    }

    @Override
    public Page<CategorieFichierDto> allCategorieFichier(String recherche, Pageable pageable) {
        return categorieFichierRepository.findAll(CategorieFichierSpecification.de(recherche),
                Filtres.ordonnee(pageable, Sort.by(Sort.Direction.DESC, "createdAt"), CHAMPS_TRIABLES))
                .map(categorieFichierMapper::toDto);
    }

    @Override
    public CategorieFichierDto getCategorieFichierById(UUID id) {
        if (categorieFichierRepository.existsById(id)) {
            return categorieFichierMapper.toDto(categorieFichierRepository.getReferenceById(id));
        } else {
            throw new ResponseStatusException(HttpStatus.OK, "Cette catégorie n'existe pas.");

        }
    }

}
