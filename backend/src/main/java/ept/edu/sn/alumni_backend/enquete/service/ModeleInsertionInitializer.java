package ept.edu.sn.alumni_backend.enquete.service;

import java.util.List;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import ept.edu.sn.alumni_backend.enquete.TypeQuestion;
import ept.edu.sn.alumni_backend.enquete.entity.OptionQuestion;
import ept.edu.sn.alumni_backend.enquete.entity.QuestionEnquete;
import ept.edu.sn.alumni_backend.enquete.entity.Questionnaire;
import ept.edu.sn.alumni_backend.enquete.entity.SectionQuestionnaire;
import ept.edu.sn.alumni_backend.enquete.repository.QuestionnaireRepository;
import lombok.RequiredArgsConstructor;

/**
 * Fournit le questionnaire modèle « Insertion professionnelle » s'il n'existe pas encore (idempotent).
 * Le modèle ne se modifie pas : l'administration le duplique pour chaque campagne d'insertion.
 */
@Component
@RequiredArgsConstructor
public class ModeleInsertionInitializer implements ApplicationRunner {
    public static final String CODE = "INSERTION";

    private final QuestionnaireRepository questionnaireRepository;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (questionnaireRepository.existsByCode(CODE)) {
            return;
        }
        Questionnaire modele = new Questionnaire();
        modele.setCode(CODE);
        modele.setModele(true);
        modele.setTitre("Insertion professionnelle des diplômés");
        modele.setDescription("Questionnaire type du suivi de l'insertion. Dupliquez-le pour l'adapter à une campagne.");

        modele.ajouterSection(section("Situation actuelle", null,
            question("Quelle est votre situation principale aujourd'hui ?", null, TypeQuestion.CHOIX_UNIQUE, true,
                "En emploi", "En recherche d'emploi", "En poursuite d'études", "Création ou reprise d'entreprise", "Autre"),
            question("Depuis quand êtes-vous dans cette situation ?", null, TypeQuestion.DATE, false)));

        modele.ajouterSection(section("Votre emploi", "À remplir si vous êtes en emploi ou à votre compte.",
            question("Type de contrat", null, TypeQuestion.CHOIX_UNIQUE, false,
                "CDI", "CDD", "Stage", "Freelance / indépendant", "Fonction publique"),
            question("Secteur d'activité", "Par exemple : télécoms, énergie, banque, BTP…", TypeQuestion.TEXTE_COURT, false),
            question("Pays d'exercice", null, TypeQuestion.TEXTE_COURT, false),
            question("Combien de mois après le diplôme avez-vous obtenu votre premier emploi ?", null,
                TypeQuestion.NOMBRE, false),
            question("Salaire mensuel net (FCFA)", "Facultatif, utilisé seulement pour des moyennes.", TypeQuestion.NOMBRE, false)));

        modele.ajouterSection(section("Votre formation", null,
            question("Votre formation à l'EPT correspond-elle à votre emploi actuel ?", "1 : pas du tout · 5 : parfaitement",
                TypeQuestion.ECHELLE, false),
            question("Quelles compétences auriez-vous aimé acquérir davantage ?", null, TypeQuestion.TEXTE_LONG, false)));

        questionnaireRepository.save(modele);
    }

    private static SectionQuestionnaire section(String titre, String description, QuestionEnquete... questions) {
        SectionQuestionnaire section = new SectionQuestionnaire();
        section.setTitre(titre);
        section.setDescription(description);
        List.of(questions).forEach(section::ajouterQuestion);
        return section;
    }

    private static QuestionEnquete question(String libelle, String aide, TypeQuestion type, boolean obligatoire,
                                            String... options) {
        QuestionEnquete question = new QuestionEnquete();
        question.setLibelle(libelle);
        question.setAide(aide);
        question.setType(type);
        question.setObligatoire(obligatoire);
        for (String libelleOption : options) {
            OptionQuestion option = new OptionQuestion();
            option.setLibelle(libelleOption);
            question.ajouterOption(option);
        }
        return question;
    }
}
