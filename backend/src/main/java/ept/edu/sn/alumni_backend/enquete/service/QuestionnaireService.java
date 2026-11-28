package ept.edu.sn.alumni_backend.enquete.service;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ept.edu.sn.alumni_backend.annuaire.dto.PageResponse;
import ept.edu.sn.alumni_backend.enquete.dto.QuestionnaireRequest;
import ept.edu.sn.alumni_backend.enquete.dto.QuestionnaireRequest.OptionRequest;
import ept.edu.sn.alumni_backend.enquete.dto.QuestionnaireRequest.QuestionRequest;
import ept.edu.sn.alumni_backend.enquete.dto.QuestionnaireRequest.SectionRequest;
import ept.edu.sn.alumni_backend.enquete.dto.QuestionnaireResponse;
import ept.edu.sn.alumni_backend.enquete.dto.ResumeQuestionnaireResponse;
import ept.edu.sn.alumni_backend.enquete.entity.OptionQuestion;
import ept.edu.sn.alumni_backend.enquete.entity.QuestionEnquete;
import ept.edu.sn.alumni_backend.enquete.entity.Questionnaire;
import ept.edu.sn.alumni_backend.enquete.entity.SectionQuestionnaire;
import ept.edu.sn.alumni_backend.enquete.exception.ConflitQuestionnaireException;
import ept.edu.sn.alumni_backend.enquete.exception.QuestionnaireIntrouvableException;
import ept.edu.sn.alumni_backend.enquete.repository.QuestionnaireRepository;
import ept.edu.sn.alumni_backend.enquete.TypeQuestion;
import ept.edu.sn.alumni_backend.security.UtilisateurPrincipal;
import lombok.RequiredArgsConstructor;

/**
 * Bibliothèque des questionnaires d'enquête (#52, GAEPT-117). La permission GERER_ENQUETES est exigée par SecurityConfig.
 * <ul>
 *   <li>Un questionnaire libre se modifie entièrement : sa structure est remplacée d'un bloc.</li>
 *   <li>Un questionnaire verrouillé (utilisé par une campagne lancée) ne change plus que ses textes.</li>
 *   <li>Un modèle fourni d'office ne se modifie ni ne se supprime : il se duplique.</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class QuestionnaireService {
    static final int MAX_QUESTIONS = 200;
    private static final int LONGUEUR_TITRE = 160;

    private final QuestionnaireRepository questionnaireRepository;
    private final ept.edu.sn.alumni_backend.enquete.repository.CampagneEnqueteRepository campagneRepository;
    private final QuestionnaireMapper mapper;

    @Transactional(readOnly = true)
    public PageResponse<ResumeQuestionnaireResponse> lister(int page, int taille) {
        Sort tri = Sort.by(Sort.Order.desc("modele"), Sort.Order.desc("modifieLe"));
        return PageResponse.depuis(questionnaireRepository.findAll(PageRequest.of(page, taille, tri)).map(mapper::versResume));
    }

    @Transactional(readOnly = true)
    public QuestionnaireResponse obtenir(UUID id) {
        return mapper.versResponse(charger(id));
    }

    @Transactional
    public QuestionnaireResponse creer(QuestionnaireRequest request, UtilisateurPrincipal principal) {
        verifierStructure(request);
        Questionnaire questionnaire = new Questionnaire();
        questionnaire.setCreePar(principal.getUtilisateur());
        appliquerTextes(questionnaire, request);
        construireSections(questionnaire, request.sections());
        return mapper.versResponse(questionnaireRepository.save(questionnaire));
    }

    @Transactional
    public QuestionnaireResponse modifier(UUID id, QuestionnaireRequest request) {
        Questionnaire questionnaire = charger(id);
        if (questionnaire.isModele()) {
            throw new ConflitQuestionnaireException("Ce modèle fourni par la plateforme ne se modifie pas : dupliquez-le.");
        }
        if (request.version() != null && request.version() != questionnaire.getVersion()) {
            throw new ConflitQuestionnaireException(
                "Ce questionnaire vient d'être modifié par un autre administrateur. Rechargez-le avant d'enregistrer.");
        }
        verifierStructure(request);
        appliquerTextes(questionnaire, request);
        if (questionnaire.isVerrouille()) {
            corrigerTextes(questionnaire, request.sections());
        } else {
            questionnaire.getSections().clear();
            construireSections(questionnaire, request.sections());
        }
        questionnaireRepository.flush();   // version et date de modification à jour dans la réponse
        return mapper.versResponse(questionnaire);
    }

    @Transactional
    public QuestionnaireResponse dupliquer(UUID id, UtilisateurPrincipal principal) {
        Questionnaire source = charger(id);
        Questionnaire copie = new Questionnaire();
        copie.setCreePar(principal.getUtilisateur());
        copie.setTitre(tronquer("Copie de " + source.getTitre(), LONGUEUR_TITRE));
        copie.setDescription(source.getDescription());
        for (SectionQuestionnaire sectionSource : source.getSections()) {
            SectionQuestionnaire section = new SectionQuestionnaire();
            section.setTitre(sectionSource.getTitre());
            section.setDescription(sectionSource.getDescription());
            for (QuestionEnquete questionSource : sectionSource.getQuestions()) {
                QuestionEnquete question = nouvelleQuestion(questionSource.getLibelle(), questionSource.getAide(),
                    questionSource.getType(), questionSource.isObligatoire());
                questionSource.getOptions().forEach(option -> question.ajouterOption(nouvelleOption(option.getLibelle())));
                section.ajouterQuestion(question);
            }
            copie.ajouterSection(section);
        }
        return mapper.versResponse(questionnaireRepository.save(copie));
    }

    @Transactional
    public void supprimer(UUID id) {
        Questionnaire questionnaire = charger(id);
        if (questionnaire.isModele()) {
            throw new ConflitQuestionnaireException("Ce modèle fourni par la plateforme ne se supprime pas.");
        }
        if (questionnaire.isVerrouille()) {
            throw new ConflitQuestionnaireException(
                "Ce questionnaire est utilisé par une campagne lancée : il ne se supprime plus.");
        }
        if (campagneRepository.existsByQuestionnaireId(id)) {
            throw new ConflitQuestionnaireException(
                "Ce questionnaire est choisi par une campagne en brouillon : changez-en d'abord le questionnaire.");
        }
        questionnaireRepository.delete(questionnaire);
    }

    private Questionnaire charger(UUID id) {
        return questionnaireRepository.findById(id)
            .orElseThrow(() -> new QuestionnaireIntrouvableException("Ce questionnaire est introuvable."));
    }

    /** Règles que Bean Validation ne sait pas exprimer : options selon le type, choix distincts, taille totale. */
    private static void verifierStructure(QuestionnaireRequest request) {
        int total = request.sections().stream().mapToInt(section -> section.questions().size()).sum();
        if (total > MAX_QUESTIONS) {
            throw new IllegalArgumentException("Un questionnaire compte au plus " + MAX_QUESTIONS + " questions.");
        }
        for (SectionRequest section : request.sections()) {
            for (QuestionRequest question : section.questions()) {
                if (question.type().aDesOptions()) {
                    if (question.options().size() < 2) {
                        throw new IllegalArgumentException(
                            "La question « " + question.libelle().trim() + " » doit proposer au moins deux choix.");
                    }
                    Set<String> vus = new HashSet<>();
                    for (OptionRequest option : question.options()) {
                        if (!vus.add(option.libelle().trim().toLowerCase(Locale.ROOT))) {
                            throw new IllegalArgumentException(
                                "La question « " + question.libelle().trim() + " » propose deux fois le même choix.");
                        }
                    }
                } else if (!question.options().isEmpty()) {
                    throw new IllegalArgumentException(
                        "Seules les questions à choix proposent des options (« " + question.libelle().trim() + " »).");
                }
            }
        }
    }

    private static void appliquerTextes(Questionnaire questionnaire, QuestionnaireRequest request) {
        questionnaire.setTitre(request.titre().trim());
        questionnaire.setDescription(nettoyer(request.description()));
    }

    private static void construireSections(Questionnaire questionnaire, List<SectionRequest> sections) {
        for (SectionRequest sectionRequest : sections) {
            SectionQuestionnaire section = new SectionQuestionnaire();
            section.setTitre(sectionRequest.titre().trim());
            section.setDescription(nettoyer(sectionRequest.description()));
            for (QuestionRequest questionRequest : sectionRequest.questions()) {
                QuestionEnquete question = nouvelleQuestion(questionRequest.libelle().trim(), nettoyer(questionRequest.aide()),
                    questionRequest.type(), questionRequest.obligatoire());
                questionRequest.options().forEach(option -> question.ajouterOption(nouvelleOption(option.libelle().trim())));
                section.ajouterQuestion(question);
            }
            questionnaire.ajouterSection(section);
        }
    }

    /**
     * Questionnaire verrouillé : des réponses peuvent déjà pointer vers ses questions et options. La structure envoyée
     * doit être identique (mêmes éléments, même ordre, mêmes types, même caractère obligatoire) ; seuls les textes changent.
     */
    private static void corrigerTextes(Questionnaire questionnaire, List<SectionRequest> sections) {
        List<SectionQuestionnaire> existantes = questionnaire.getSections();
        exigerMemeStructure(existantes.size() == sections.size());
        for (int s = 0; s < sections.size(); s++) {
            SectionQuestionnaire section = existantes.get(s);
            SectionRequest sectionRequest = sections.get(s);
            exigerMemeStructure(section.getId().equals(sectionRequest.id())
                && section.getQuestions().size() == sectionRequest.questions().size());
            section.setTitre(sectionRequest.titre().trim());
            section.setDescription(nettoyer(sectionRequest.description()));
            for (int q = 0; q < sectionRequest.questions().size(); q++) {
                QuestionEnquete question = section.getQuestions().get(q);
                QuestionRequest questionRequest = sectionRequest.questions().get(q);
                exigerMemeStructure(question.getId().equals(questionRequest.id())
                    && question.getType() == questionRequest.type()
                    && question.isObligatoire() == questionRequest.obligatoire()
                    && question.getOptions().size() == questionRequest.options().size());
                question.setLibelle(questionRequest.libelle().trim());
                question.setAide(nettoyer(questionRequest.aide()));
                for (int o = 0; o < questionRequest.options().size(); o++) {
                    OptionQuestion option = question.getOptions().get(o);
                    OptionRequest optionRequest = questionRequest.options().get(o);
                    exigerMemeStructure(Objects.equals(option.getId(), optionRequest.id()));
                    option.setLibelle(optionRequest.libelle().trim());
                }
            }
        }
    }

    private static void exigerMemeStructure(boolean identique) {
        if (!identique) {
            throw new ConflitQuestionnaireException("Ce questionnaire est utilisé par une campagne lancée : seuls les textes "
                + "peuvent encore être corrigés. Dupliquez-le pour ajouter, retirer ou changer des questions.");
        }
    }

    private static QuestionEnquete nouvelleQuestion(String libelle, String aide, TypeQuestion type,
                                                    boolean obligatoire) {
        QuestionEnquete question = new QuestionEnquete();
        question.setLibelle(libelle);
        question.setAide(aide);
        question.setType(type);
        question.setObligatoire(obligatoire);
        return question;
    }

    private static OptionQuestion nouvelleOption(String libelle) {
        OptionQuestion option = new OptionQuestion();
        option.setLibelle(libelle);
        return option;
    }

    private static String nettoyer(String texte) {
        if (texte == null || texte.isBlank()) {
            return null;
        }
        return texte.trim();
    }

    private static String tronquer(String texte, int longueur) {
        return texte.length() <= longueur ? texte : texte.substring(0, longueur);
    }
}
