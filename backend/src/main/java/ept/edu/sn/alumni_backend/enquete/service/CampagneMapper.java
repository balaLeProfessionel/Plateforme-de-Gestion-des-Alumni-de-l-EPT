package ept.edu.sn.alumni_backend.enquete.service;

import java.util.Comparator;

import org.springframework.stereotype.Component;

import ept.edu.sn.alumni_backend.enquete.StatutReponse;
import ept.edu.sn.alumni_backend.enquete.dto.CampagneResponse;
import ept.edu.sn.alumni_backend.enquete.dto.ResumeCampagneResponse;
import ept.edu.sn.alumni_backend.enquete.entity.CampagneEnquete;
import ept.edu.sn.alumni_backend.enquete.entity.Questionnaire;
import ept.edu.sn.alumni_backend.enquete.repository.RelanceEnqueteRepository;
import ept.edu.sn.alumni_backend.enquete.repository.ReponseEnqueteRepository;
import ept.edu.sn.alumni_backend.filiere.entity.Filiere;
import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class CampagneMapper {
    private final ReponseEnqueteRepository reponseRepository;
    private final RelanceEnqueteRepository relanceRepository;

    public CampagneResponse versResponse(CampagneEnquete campagne) {
        Questionnaire questionnaire = campagne.getQuestionnaire();
        int nombreQuestions = questionnaire.getSections().stream().mapToInt(s -> s.getQuestions().size()).sum();
        return new CampagneResponse(campagne.getId(), campagne.getTitre(), campagne.getDescription(),
            new CampagneResponse.QuestionnaireLie(questionnaire.getId(), questionnaire.getTitre(), nombreQuestions),
            campagne.getDateOuverture(), campagne.getDateCloture(), campagne.isAnonyme(), campagne.getStatut(),
            new CampagneResponse.Ciblage(
                campagne.getRoles().stream().sorted().toList(),
                campagne.getFilieres().stream().sorted(Comparator.comparing(Filiere::getNom))
                    .map(f -> new CampagneResponse.FiliereCiblee(f.getId(), f.getNom())).toList(),
                campagne.getPromotions().stream().sorted().toList(),
                campagne.getClasses().stream().sorted().toList()),
            campagne.getNombreInvites(),
            reponseRepository.countByInvitationCampagneIdAndStatut(campagne.getId(), StatutReponse.SOUMISE),
            reponseRepository.countByInvitationCampagneIdAndStatut(campagne.getId(), StatutReponse.EN_COURS),
            relanceRepository.findByCampagneIdOrderByEnvoyeeLeDesc(campagne.getId()).stream()
                .map(r -> new CampagneResponse.Envoi(r.getType(), r.getNombreDestinataires(), r.getEnvoyeeLe())).toList(),
            campagne.getVersion(), campagne.getCreeLe(), campagne.getModifieLe(), campagne.getOuverteLe(),
            campagne.getClotureeLe(), campagne.getArchiveeLe());
    }

    public ResumeCampagneResponse versResume(CampagneEnquete campagne, long nombreSoumises) {
        return new ResumeCampagneResponse(campagne.getId(), campagne.getTitre(), campagne.getQuestionnaire().getTitre(),
            campagne.getStatut(), campagne.getDateOuverture(), campagne.getDateCloture(), campagne.isAnonyme(),
            campagne.getNombreInvites(), nombreSoumises);
    }
}
