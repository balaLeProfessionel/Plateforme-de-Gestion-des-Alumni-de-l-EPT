package ept.edu.sn.alumni_backend.enquete.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ept.edu.sn.alumni_backend.enquete.StatutCampagne;
import ept.edu.sn.alumni_backend.enquete.StatutReponse;
import ept.edu.sn.alumni_backend.enquete.TypeQuestion;
import ept.edu.sn.alumni_backend.enquete.dto.ResultatsCampagneResponse;
import ept.edu.sn.alumni_backend.enquete.dto.ResultatsCampagneResponse.QuestionResultat;
import ept.edu.sn.alumni_backend.enquete.dto.ResultatsCampagneResponse.Repartition;
import ept.edu.sn.alumni_backend.enquete.dto.ResultatsCampagneResponse.SectionResultat;
import ept.edu.sn.alumni_backend.enquete.entity.CampagneEnquete;
import ept.edu.sn.alumni_backend.enquete.entity.OptionQuestion;
import ept.edu.sn.alumni_backend.enquete.entity.QuestionEnquete;
import ept.edu.sn.alumni_backend.enquete.entity.ReponseEnquete;
import ept.edu.sn.alumni_backend.enquete.entity.ReponseQuestion;
import ept.edu.sn.alumni_backend.enquete.exception.CampagneIntrouvableException;
import ept.edu.sn.alumni_backend.enquete.exception.ConflitCampagneException;
import ept.edu.sn.alumni_backend.enquete.repository.CampagneEnqueteRepository;
import ept.edu.sn.alumni_backend.enquete.repository.ReponseEnqueteRepository;
import ept.edu.sn.alumni_backend.utilisateur.Utilisateur;
import lombok.RequiredArgsConstructor;

/**
 * Résultats d'une campagne (#55, GAEPT-120) : taux de réponse, synthèse par question et export CSV.
 * Seules les réponses soumises comptent ; les brouillons restent privés. Pour une campagne anonyme, l'export ne contient
 * ni identité ni date de soumission, et ses lignes sont mélangées (ordre des identifiants aléatoires) pour qu'on ne
 * puisse pas les rapprocher de l'ordre d'arrivée.
 */
@Service
@RequiredArgsConstructor
public class ResultatsEnqueteService {
    static final int LIMITE_TEXTES = 200;
    private static final ZoneId FUSEAU = ZoneId.of("Africa/Dakar");
    private static final DateTimeFormatter HORODATAGE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final CampagneEnqueteRepository campagneRepository;
    private final ReponseEnqueteRepository reponseRepository;

    @Transactional(readOnly = true)
    public ResultatsCampagneResponse resultats(UUID campagneId) {
        CampagneEnquete campagne = chargerOuverte(campagneId);
        List<ReponseEnquete> soumises = soumises(campagne);
        Map<UUID, List<ReponseQuestion>> parQuestion = new HashMap<>();
        // Du plus récent au plus ancien : les textes affichés en premier sont les derniers reçus.
        for (int i = soumises.size() - 1; i >= 0; i--) {
            for (ReponseQuestion rq : soumises.get(i).getReponses()) {
                parQuestion.computeIfAbsent(rq.getQuestion().getId(), k -> new ArrayList<>()).add(rq);
            }
        }
        List<SectionResultat> sections = campagne.getQuestionnaire().getSections().stream()
            .map(section -> new SectionResultat(section.getTitre(), section.getQuestions().stream()
                .map(q -> synthese(q, parQuestion.getOrDefault(q.getId(), List.of()))).toList()))
            .toList();
        return new ResultatsCampagneResponse(campagne.getId(), campagne.getTitre(), campagne.getStatut(), campagne.isAnonyme(),
            campagne.getNombreInvites(), soumises.size(), sections);
    }

    /** CSV (séparateur « ; », BOM UTF-8 pour Excel) : une ligne par réponse soumise, une colonne par question. */
    @Transactional(readOnly = true)
    public byte[] exporterCsv(UUID campagneId) {
        CampagneEnquete campagne = chargerOuverte(campagneId);
        List<QuestionEnquete> questions = campagne.getQuestionnaire().getSections().stream()
            .flatMap(s -> s.getQuestions().stream()).toList();
        List<ReponseEnquete> soumises = new ArrayList<>(soumises(campagne));
        boolean anonyme = campagne.isAnonyme();
        if (anonyme) soumises.sort(Comparator.comparing(ReponseEnquete::getId));

        StringBuilder csv = new StringBuilder("﻿");
        List<String> entete = new ArrayList<>();
        if (!anonyme) entete.addAll(List.of("Prénom", "Nom", "E-mail", "Rôle", "Filière", "Promotion", "Classe", "Soumise le"));
        questions.forEach(q -> entete.add(q.getLibelle()));
        ligne(csv, entete);
        for (ReponseEnquete reponse : soumises) {
            List<String> cellules = new ArrayList<>();
            if (!anonyme) {
                Utilisateur u = reponse.getInvitation().getUtilisateur();
                cellules.addAll(List.of(texte(u.getPrenom()), texte(u.getNom()), texte(u.getEmail()), u.getRole().name(),
                    u.getFiliere() == null ? "" : u.getFiliere().getNom(),
                    u.getAnneeSortie() == null ? "" : u.getAnneeSortie().toString(),
                    u.getClasse() == null ? "" : u.getClasse().name(),
                    HORODATAGE.format(reponse.getSoumiseLe().atZone(FUSEAU))));
            }
            Map<UUID, ReponseQuestion> valeurs = reponse.getReponses().stream()
                .collect(Collectors.toMap(rq -> rq.getQuestion().getId(), rq -> rq));
            for (QuestionEnquete question : questions) {
                cellules.add(valeurCsv(valeurs.get(question.getId())));
            }
            ligne(csv, cellules);
        }
        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static QuestionResultat synthese(QuestionEnquete question, List<ReponseQuestion> reponses) {
        List<Repartition> repartition = List.of();
        BigDecimal moyenne = null, minimum = null, maximum = null;
        java.time.LocalDate plusAncienne = null, plusRecente = null;
        List<String> textes = List.of();
        boolean tronques = false;
        switch (question.getType()) {
            case CHOIX_UNIQUE, CHOIX_MULTIPLE -> {
                Map<UUID, Long> compte = reponses.stream().flatMap(r -> r.getOptions().stream())
                    .collect(Collectors.groupingBy(OptionQuestion::getId, Collectors.counting()));
                repartition = question.getOptions().stream()
                    .map(o -> new Repartition(o.getLibelle(), compte.getOrDefault(o.getId(), 0L))).toList();
            }
            case ECHELLE, NOMBRE -> {
                List<BigDecimal> nombres = reponses.stream().map(ReponseQuestion::getNombre).filter(Objects::nonNull).toList();
                if (!nombres.isEmpty()) {
                    moyenne = nombres.stream().reduce(BigDecimal.ZERO, BigDecimal::add)
                        .divide(BigDecimal.valueOf(nombres.size()), 2, RoundingMode.HALF_UP);
                    minimum = nombres.stream().min(Comparator.naturalOrder()).orElseThrow();
                    maximum = nombres.stream().max(Comparator.naturalOrder()).orElseThrow();
                }
                if (question.getType() == TypeQuestion.ECHELLE) {
                    List<Repartition> notes = new ArrayList<>();
                    for (int note = 1; note <= 5; note++) {
                        BigDecimal valeur = BigDecimal.valueOf(note);
                        notes.add(new Repartition(String.valueOf(note),
                            nombres.stream().filter(n -> n.compareTo(valeur) == 0).count()));
                    }
                    repartition = notes;
                }
            }
            case DATE -> {
                List<java.time.LocalDate> dates = reponses.stream().map(ReponseQuestion::getDate).filter(Objects::nonNull).toList();
                plusAncienne = dates.stream().min(Comparator.naturalOrder()).orElse(null);
                plusRecente = dates.stream().max(Comparator.naturalOrder()).orElse(null);
            }
            case TEXTE_COURT, TEXTE_LONG -> {
                List<String> tous = reponses.stream().map(ReponseQuestion::getTexte).filter(Objects::nonNull).toList();
                tronques = tous.size() > LIMITE_TEXTES;
                textes = tous.stream().limit(LIMITE_TEXTES).toList();
            }
        }
        return new QuestionResultat(question.getId(), question.getLibelle(), question.getType(), question.isObligatoire(),
            reponses.size(), repartition, moyenne, minimum, maximum, plusAncienne, plusRecente, textes, tronques);
    }

    private static String valeurCsv(ReponseQuestion reponse) {
        if (reponse == null) return "";
        if (reponse.getTexte() != null) return reponse.getTexte();
        if (reponse.getNombre() != null) return reponse.getNombre().stripTrailingZeros().toPlainString();
        if (reponse.getDate() != null) return reponse.getDate().toString();
        return reponse.getOptions().stream().sorted(Comparator.comparingInt(OptionQuestion::getOrdre))
            .map(OptionQuestion::getLibelle).collect(Collectors.joining(" | "));
    }

    /**
     * Échappement CSV, et neutralisation des formules : une cellule qui commence par = + - @ est préfixée d'une
     * apostrophe, pour qu'un tableur ne l'exécute pas (injection de formule).
     */
    private static void ligne(StringBuilder csv, List<String> cellules) {
        csv.append(cellules.stream().map(ResultatsEnqueteService::cellule).collect(Collectors.joining(";"))).append("\r\n");
    }

    static String cellule(String valeur) {
        String v = valeur == null ? "" : valeur;
        if (!v.isEmpty() && "=+-@\t\r".indexOf(v.charAt(0)) >= 0 && !v.matches("-?\\d+(\\.\\d+)?")) {
            v = "'" + v;
        }
        if (v.contains(";") || v.contains("\"") || v.contains("\n") || v.contains("\r")) {
            v = "\"" + v.replace("\"", "\"\"") + "\"";
        }
        return v;
    }

    private static String texte(String valeur) {
        return valeur == null ? "" : valeur;
    }

    private List<ReponseEnquete> soumises(CampagneEnquete campagne) {
        return reponseRepository.findByInvitationCampagneIdAndStatutOrderBySoumiseLe(campagne.getId(), StatutReponse.SOUMISE);
    }

    private CampagneEnquete chargerOuverte(UUID id) {
        CampagneEnquete campagne = campagneRepository.findById(id)
            .orElseThrow(() -> new CampagneIntrouvableException("Cette campagne est introuvable."));
        if (campagne.getStatut() == StatutCampagne.BROUILLON || campagne.getStatut() == StatutCampagne.PROGRAMMEE) {
            throw new ConflitCampagneException("Les résultats seront disponibles à l'ouverture de la campagne.");
        }
        return campagne;
    }
}
