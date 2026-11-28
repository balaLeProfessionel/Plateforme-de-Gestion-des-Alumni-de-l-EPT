package ept.edu.sn.alumni_backend.enquete.service;

import org.springframework.stereotype.Component;

import ept.edu.sn.alumni_backend.enquete.dto.QuestionnaireResponse;
import ept.edu.sn.alumni_backend.enquete.dto.QuestionnaireResponse.OptionResponse;
import ept.edu.sn.alumni_backend.enquete.dto.QuestionnaireResponse.QuestionResponse;
import ept.edu.sn.alumni_backend.enquete.dto.QuestionnaireResponse.SectionResponse;
import ept.edu.sn.alumni_backend.enquete.dto.ResumeQuestionnaireResponse;
import ept.edu.sn.alumni_backend.enquete.entity.QuestionEnquete;
import ept.edu.sn.alumni_backend.enquete.entity.Questionnaire;
import ept.edu.sn.alumni_backend.enquete.entity.SectionQuestionnaire;

@Component
public class QuestionnaireMapper {

    public QuestionnaireResponse versResponse(Questionnaire questionnaire) {
        return new QuestionnaireResponse(questionnaire.getId(), questionnaire.getTitre(), questionnaire.getDescription(),
            questionnaire.isModele(), questionnaire.isVerrouille(), questionnaire.getVersion(),
            questionnaire.getCreeLe(), questionnaire.getModifieLe(),
            questionnaire.getSections().stream().map(this::versResponse).toList());
    }

    public ResumeQuestionnaireResponse versResume(Questionnaire questionnaire) {
        int nombreQuestions = questionnaire.getSections().stream().mapToInt(section -> section.getQuestions().size()).sum();
        return new ResumeQuestionnaireResponse(questionnaire.getId(), questionnaire.getTitre(), questionnaire.getDescription(),
            questionnaire.isModele(), questionnaire.isVerrouille(), questionnaire.getSections().size(), nombreQuestions,
            questionnaire.getModifieLe());
    }

    public java.util.List<SectionResponse> sections(Questionnaire questionnaire) {
        return questionnaire.getSections().stream().map(this::versResponse).toList();
    }

    private SectionResponse versResponse(SectionQuestionnaire section) {
        return new SectionResponse(section.getId(), section.getTitre(), section.getDescription(),
            section.getQuestions().stream().map(this::versResponse).toList());
    }

    private QuestionResponse versResponse(QuestionEnquete question) {
        return new QuestionResponse(question.getId(), question.getLibelle(), question.getAide(), question.getType(),
            question.isObligatoire(),
            question.getOptions().stream().map(option -> new OptionResponse(option.getId(), option.getLibelle())).toList());
    }
}
