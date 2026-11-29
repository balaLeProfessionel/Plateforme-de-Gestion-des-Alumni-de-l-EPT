package ept.edu.sn.alumni_backend.cv.service;

import static ept.edu.sn.alumni_backend.cv.service.ApplicationProfilExtrait.cle;
import static ept.edu.sn.alumni_backend.cv.service.ApplicationProfilExtrait.date;
import static ept.edu.sn.alumni_backend.cv.service.ApplicationProfilExtrait.debut;
import static ept.edu.sn.alumni_backend.cv.service.ApplicationProfilExtrait.enregistrable;
import static ept.edu.sn.alumni_backend.cv.service.ApplicationProfilExtrait.fin;
import static ept.edu.sn.alumni_backend.cv.service.ApplicationProfilExtrait.liste;
import static ept.edu.sn.alumni_backend.cv.service.ApplicationProfilExtrait.periode;
import static ept.edu.sn.alumni_backend.cv.service.ApplicationProfilExtrait.posteEnCours;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import ept.edu.sn.alumni_backend.competence.NiveauLangue;
import ept.edu.sn.alumni_backend.competence.dto.CompetencesLanguesRequest;
import ept.edu.sn.alumni_backend.competence.dto.CompetencesLanguesResponse;
import ept.edu.sn.alumni_backend.competence.dto.LangueRequest;
import ept.edu.sn.alumni_backend.competence.service.CompetencesLanguesService;
import ept.edu.sn.alumni_backend.cv.dto.DifferencesCvResponse;
import ept.edu.sn.alumni_backend.cv.dto.DifferencesCvResponse.Changement;
import ept.edu.sn.alumni_backend.cv.dto.DifferencesCvResponse.ChampIdentite;
import ept.edu.sn.alumni_backend.cv.dto.DifferencesCvResponse.CompetenceNouvelle;
import ept.edu.sn.alumni_backend.cv.dto.DifferencesCvResponse.ElementExperience;
import ept.edu.sn.alumni_backend.cv.dto.DifferencesCvResponse.ElementFormation;
import ept.edu.sn.alumni_backend.cv.dto.DifferencesCvResponse.LangueProposee;
import ept.edu.sn.alumni_backend.cv.dto.DifferencesCvResponse.Nature;
import ept.edu.sn.alumni_backend.cv.extraction.ProfilExtrait;
import ept.edu.sn.alumni_backend.cv.extraction.ProfilExtrait.ExperienceExtraite;
import ept.edu.sn.alumni_backend.cv.extraction.ProfilExtrait.FormationExtraite;
import ept.edu.sn.alumni_backend.cv.extraction.ProfilExtrait.Identite;
import ept.edu.sn.alumni_backend.cv.extraction.ProfilExtrait.LangueExtraite;
import ept.edu.sn.alumni_backend.enums.TypeContrat;
import ept.edu.sn.alumni_backend.enums.TypeFormation;
import ept.edu.sn.alumni_backend.parcours.dto.ExperienceRequest;
import ept.edu.sn.alumni_backend.parcours.dto.ExperienceResponse;
import ept.edu.sn.alumni_backend.parcours.dto.FormationRequest;
import ept.edu.sn.alumni_backend.parcours.dto.FormationResponse;
import ept.edu.sn.alumni_backend.parcours.service.ExperienceService;
import ept.edu.sn.alumni_backend.parcours.service.FormationService;
import ept.edu.sn.alumni_backend.utilisateur.Utilisateur;
import ept.edu.sn.alumni_backend.utilisateur.UtilisateurProfilService;
import ept.edu.sn.alumni_backend.utilisateur.UtilisateurRepository;
import ept.edu.sn.alumni_backend.utilisateur.dto.ProfilRequest;
import lombok.RequiredArgsConstructor;

/**
 * Mise à jour du profil à partir d'un nouveau CV, sous le contrôle du membre : on calcule ce que le CV apporte
 * (éléments nouveaux, éléments déjà présents mais différents), puis on n'écrit que ce qu'il a accepté.
 *
 * <p>Un élément du CV correspond à un élément du profil selon la règle de {@link ApplicationProfilExtrait} :
 * même intitulé et même organisme, ou même période. Réimporter le même CV ne crée donc aucun doublon, et ce qui
 * est identique n'est pas proposé. Les dates sont comparées à la précision du CV : « 2017 » ne contredit pas
 * septembre 2017. L'organisme d'un élément existant n'est jamais changé.
 */
@Component
@RequiredArgsConstructor
class DifferencesProfilCv {
    private final UtilisateurRepository utilisateurs;
    private final UtilisateurProfilService profils;
    private final FormationService formations;
    private final ExperienceService experiences;
    private final CompetencesLanguesService competencesLangues;
    private final ApplicationProfilExtrait application;

    /** Ce qu'il faut pour écrire une proposition acceptée. */
    private record Propositions(
        DifferencesCvResponse reponse,
        Map<String, FormationResponse> formationsExistantes,
        Map<String, ExperienceResponse> experiencesExistantes,
        CompetencesLanguesResponse competencesActuelles) {}

    @Transactional(readOnly = true)
    DifferencesCvResponse calculer(Utilisateur utilisateur, UUID importId, ProfilExtrait profil) {
        return propositions(charger(utilisateur), importId, profil).reponse();
    }

    /** Écrit les propositions dont la clé est sélectionnée ; une clé inconnue (profil changé entre-temps) est ignorée. */
    @Transactional
    int appliquer(Utilisateur utilisateur, UUID importId, ProfilExtrait profil, Set<String> selection) {
        Utilisateur membre = charger(utilisateur);
        Propositions p = propositions(membre, importId, profil);
        DifferencesCvResponse d = p.reponse();
        int appliquees = 0;

        List<ChampIdentite> champs = d.identite().stream().filter(c -> selection.contains(c.cle())).toList();
        if (!champs.isEmpty()) {
            profils.mettreAJour(membre, profilRequest(champs));
            appliquees += champs.size();
        }

        for (ElementFormation f : d.formations()) {
            if (!selection.contains(f.cle())) continue;
            if (f.nature() == Nature.NOUVEAU) {
                application.creerFormation(membre, f.propose());
            } else {
                FormationResponse actuelle = p.formationsExistantes().get(f.cle());
                Map<String, String> v = valeurs(f.changements());
                formations.modifier(membre, actuelle.id(), new FormationRequest(
                    v.getOrDefault("libelle", actuelle.libelle()),
                    v.getOrDefault("description", actuelle.description()),
                    v.containsKey("typeFormation") ? TypeFormation.valueOf(v.get("typeFormation")) : actuelle.typeFormation(),
                    v.containsKey("dateDebut") ? date(v.get("dateDebut")) : actuelle.dateDebut(),
                    v.containsKey("dateFin") ? date(v.get("dateFin")) : actuelle.dateFin(),
                    actuelle.estStage(),
                    actuelle.organismeId(),
                    null));
            }
            appliquees++;
        }

        for (ElementExperience e : d.experiences()) {
            if (!selection.contains(e.cle())) continue;
            if (e.nature() == Nature.NOUVEAU) {
                application.creerExperience(membre, e.propose());
            } else {
                ExperienceResponse actuelle = p.experiencesExistantes().get(e.cle());
                Map<String, String> v = valeurs(e.changements());
                TypeContrat contrat = v.containsKey("typeContrat") ? TypeContrat.valueOf(v.get("typeContrat")) : actuelle.typeContrat();
                experiences.modifier(membre, actuelle.id(), new ExperienceRequest(
                    v.getOrDefault("poste", actuelle.poste()),
                    v.getOrDefault("description", actuelle.description()),
                    contrat,
                    v.containsKey("dateDebut") ? date(v.get("dateDebut")) : actuelle.dateDebut(),
                    v.containsKey("dateFin") ? date(v.get("dateFin")) : actuelle.dateFin(),
                    v.containsKey("typeContrat") ? contrat == TypeContrat.STAGE : actuelle.estStage(),
                    actuelle.organismeId(),
                    null));
            }
            appliquees++;
        }

        List<CompetenceNouvelle> competences = d.competences().stream().filter(c -> selection.contains(c.cle())).toList();
        List<LangueProposee> langues = d.langues().stream().filter(l -> selection.contains(l.cle())).toList();
        if (!competences.isEmpty() || !langues.isEmpty()) {
            CompetencesLanguesResponse actuelles = p.competencesActuelles();
            List<String> libelles = new ArrayList<>(actuelles.competences());
            competences.forEach(c -> libelles.add(c.libelle()));
            Map<String, LangueRequest> parCode = new LinkedHashMap<>();
            actuelles.langues().forEach(l -> parCode.put(l.code(), new LangueRequest(l.code(), NiveauLangue.valueOf(l.niveau()))));
            langues.forEach(l -> parCode.put(l.code(), new LangueRequest(l.code(), NiveauLangue.valueOf(l.niveauPropose()))));
            competencesLangues.remplacer(membre, new CompetencesLanguesRequest(libelles, new ArrayList<>(parCode.values())));
            appliquees += competences.size() + langues.size();
        }
        return appliquees;
    }

    private Utilisateur charger(Utilisateur utilisateur) {
        return utilisateurs.findById(utilisateur.getId())
            .orElseThrow(() -> new IllegalStateException("Utilisateur introuvable"));
    }

    private Propositions propositions(Utilisateur membre, UUID importId, ProfilExtrait profil) {
        Map<String, FormationResponse> formationsTrouvees = new LinkedHashMap<>();
        Map<String, ExperienceResponse> experiencesTrouvees = new LinkedHashMap<>();
        CompetencesLanguesResponse actuelles = competencesLangues.lire(membre);
        DifferencesCvResponse reponse = new DifferencesCvResponse(
            importId,
            identite(membre, profil.identite(), posteEnCours(profil.experiences())),
            formations(membre, liste(profil.formations()), formationsTrouvees),
            experiences(membre, liste(profil.experiences()), experiencesTrouvees),
            competences(actuelles, liste(profil.competences())),
            langues(actuelles, liste(profil.langues())));
        return new Propositions(reponse, formationsTrouvees, experiencesTrouvees, actuelles);
    }

    // --- identité ---

    private static List<ChampIdentite> identite(Utilisateur membre, Identite i, String posteEnCours) {
        List<ChampIdentite> champs = new ArrayList<>();
        if (i == null) return champs;
        champIdentite(champs, "bio", membre.getBio(), i.bio());
        champIdentite(champs, "posteActuel", membre.getPosteActuel(), i.posteActuel() != null ? i.posteActuel() : posteEnCours);
        champIdentite(champs, "villeResidence", membre.getVilleResidence(), i.villeResidence());
        champIdentite(champs, "paysResidence", membre.getPaysResidence(), i.paysResidence());
        champIdentite(champs, "telephone", membre.getTelephone(), i.telephone());
        champIdentite(champs, "lienLinkedin", membre.getLienLinkedin(), i.lienLinkedin());
        champIdentite(champs, "lienPortfolio", membre.getLienPortfolio(), i.lienPortfolio());
        return champs;
    }

    private static void champIdentite(List<ChampIdentite> champs, String champ, String actuel, String lu) {
        if (!rempli(lu) || memeTexte(actuel, lu)) return;
        champs.add(new ChampIdentite("identite." + champ, champ, rempli(actuel) ? actuel : null, lu.trim()));
    }

    private static ProfilRequest profilRequest(List<ChampIdentite> champs) {
        Map<String, String> v = new LinkedHashMap<>();
        champs.forEach(c -> v.put(c.champ(), c.propose()));
        return new ProfilRequest(null, null, v.get("bio"), v.get("villeResidence"), v.get("posteActuel"),
            v.get("lienLinkedin"), v.get("lienPortfolio"), v.get("telephone"), null, null, null, v.get("paysResidence"), null, null);
    }

    // --- formations et expériences ---

    private List<ElementFormation> formations(Utilisateur membre, List<FormationExtraite> lues,
            Map<String, FormationResponse> trouvees) {
        List<FormationResponse> existantes = formations.listerPour(membre);
        Set<UUID> prises = new HashSet<>();
        Set<String> nouvelles = new HashSet<>();
        List<ElementFormation> elements = new ArrayList<>();
        for (int i = 0; i < lues.size(); i++) {
            FormationExtraite f = lues.get(i);
            if (!enregistrable(f)) continue;
            String cle = "formation." + i;
            LocalDate debut = debut(f.dateDebut(), f.dateFin());
            LocalDate finLue = Boolean.TRUE.equals(f.enCours()) ? null : fin(f.dateFin(), debut);
            Optional<FormationResponse> correspondante = correspondance(existantes, prises,
                cle(f.libelle(), f.etablissement()), periode(debut, finLue, true),
                e -> cle(e.libelle(), e.nomOrganisme()), e -> periode(e.dateDebut(), e.dateFin(), true), FormationResponse::id);
            if (correspondante.isEmpty()) {
                // Deux lignes du CV pour la même formation : une seule proposition
                if (nouvelles.add(cle(f.libelle(), f.etablissement())) & nouvelles.add(periode(debut, finLue, true))) {
                    elements.add(new ElementFormation(cle, Nature.NOUVEAU, null, null, f, List.of()));
                }
                continue;
            }
            FormationResponse actuelle = correspondante.get();
            List<Changement> changements = new ArrayList<>();
            if (rempli(f.libelle()) && !cle(f.libelle(), "").equals(cle(actuelle.libelle(), ""))) {
                changements.add(new Changement("libelle", actuelle.libelle(), f.libelle()));
            }
            if (f.typeFormation() != null && !f.typeFormation().equals(actuelle.typeFormation().name())) {
                changements.add(new Changement("typeFormation", actuelle.typeFormation().name(), f.typeFormation()));
            }
            dates(changements, actuelle.dateDebut(), actuelle.dateFin(), f.dateDebut(), f.dateFin(), f.enCours());
            description(changements, actuelle.description(), f.description());
            if (!changements.isEmpty()) {
                trouvees.put(cle, actuelle);
                elements.add(new ElementFormation(cle, Nature.MODIFIE, actuelle.id(), actuelle.nomOrganisme(), f, changements));
            }
        }
        return elements;
    }

    private List<ElementExperience> experiences(Utilisateur membre, List<ExperienceExtraite> lues,
            Map<String, ExperienceResponse> trouvees) {
        List<ExperienceResponse> existantes = experiences.listerPour(membre);
        Set<UUID> prises = new HashSet<>();
        Set<String> nouvelles = new HashSet<>();
        List<ElementExperience> elements = new ArrayList<>();
        for (int i = 0; i < lues.size(); i++) {
            ExperienceExtraite e = lues.get(i);
            if (!enregistrable(e)) continue;
            String cle = "experience." + i;
            LocalDate debut = debut(e.dateDebut(), e.dateFin());
            LocalDate finLue = Boolean.TRUE.equals(e.enCours()) ? null : fin(e.dateFin(), debut);
            Optional<ExperienceResponse> correspondante = correspondance(existantes, prises,
                cle(e.poste(), e.organisme()), periode(debut, finLue, false),
                x -> cle(x.poste(), x.nomOrganisme()), x -> periode(x.dateDebut(), x.dateFin(), false), ExperienceResponse::id);
            if (correspondante.isEmpty()) {
                if (nouvelles.add(cle(e.poste(), e.organisme())) & nouvelles.add(periode(debut, finLue, false))) {
                    elements.add(new ElementExperience(cle, Nature.NOUVEAU, null, null, e, List.of()));
                }
                continue;
            }
            ExperienceResponse actuelle = correspondante.get();
            List<Changement> changements = new ArrayList<>();
            if (rempli(e.poste()) && !cle(e.poste(), "").equals(cle(actuelle.poste(), ""))) {
                changements.add(new Changement("poste", actuelle.poste(), e.poste()));
            }
            if (e.typeContrat() != null && !e.typeContrat().equals(actuelle.typeContrat().name())) {
                changements.add(new Changement("typeContrat", actuelle.typeContrat().name(), e.typeContrat()));
            }
            dates(changements, actuelle.dateDebut(), actuelle.dateFin(), e.dateDebut(), e.dateFin(), e.enCours());
            description(changements, actuelle.description(), e.description());
            if (!changements.isEmpty()) {
                trouvees.put(cle, actuelle);
                elements.add(new ElementExperience(cle, Nature.MODIFIE, actuelle.id(), actuelle.nomOrganisme(), e, changements));
            }
        }
        return elements;
    }

    /** Même intitulé et même organisme d'abord, sinon même période ; un élément du profil ne sert qu'une fois. */
    private static <E> Optional<E> correspondance(List<E> existantes, Set<UUID> prises, String cleLue, String periodeLue,
            Function<E, String> cle, Function<E, String> periode, Function<E, UUID> id) {
        Optional<E> trouvee = existantes.stream()
            .filter(e -> !prises.contains(id.apply(e)) && cle.apply(e).equals(cleLue))
            .findFirst()
            .or(() -> existantes.stream()
                .filter(e -> !prises.contains(id.apply(e)) && periode.apply(e).equals(periodeLue))
                .findFirst());
        trouvee.ifPresent(e -> prises.add(id.apply(e)));
        return trouvee;
    }

    /**
     * Début et fin comparés à la précision du CV. Une fin absente du CV sans mention « en cours » n'apprend rien.
     * Si le résultat finissait avant de commencer, les dates ne sont pas proposées.
     */
    private static void dates(List<Changement> changements, LocalDate debutActuel, LocalDate finActuelle,
            String debutLu, String finLue, Boolean enCours) {
        String precisionDebut = debutLu != null ? debutLu : finLue;
        LocalDate debut = debut(debutLu, finLue);
        boolean changeDebut = !memeDate(debutActuel, precisionDebut);

        boolean enCoursLu = Boolean.TRUE.equals(enCours);
        LocalDate fin = enCoursLu ? null : fin(finLue, debut);
        boolean changeFin;
        if (enCoursLu) {
            changeFin = finActuelle != null;
        } else if (fin == null) {
            changeFin = false;
        } else {
            changeFin = finActuelle == null || !memeDate(finActuelle, finLue);
        }

        LocalDate nouveauDebut = changeDebut ? debut : debutActuel;
        LocalDate nouvelleFin = changeFin ? fin : finActuelle;
        if (nouvelleFin != null && nouvelleFin.isBefore(nouveauDebut)) return;
        if (changeDebut) {
            changements.add(new Changement("dateDebut", aLaPrecision(debutActuel, precisionDebut), precisionDebut));
        }
        if (changeFin) {
            String precisionFin = enCoursLu ? null : finLue;
            changements.add(new Changement("dateFin", aLaPrecision(finActuelle, precisionFin), enCoursLu ? null : finLue));
        }
    }

    private static void description(List<Changement> changements, String actuelle, String lue) {
        if (rempli(lue) && !memeTexte(actuelle, lue)) {
            changements.add(new Changement("description", rempli(actuelle) ? actuelle : null, lue.trim()));
        }
    }

    // --- compétences et langues ---

    private static List<CompetenceNouvelle> competences(CompetencesLanguesResponse actuelles, List<String> lues) {
        Set<String> connues = new HashSet<>();
        actuelles.competences().forEach(c -> connues.add(CompetencesLanguesService.cle(c)));
        int place = ApplicationProfilExtrait.COMPETENCES_MAX - actuelles.competences().size();
        List<CompetenceNouvelle> nouvelles = new ArrayList<>();
        for (String libelle : lues) {
            String cle = CompetencesLanguesService.cle(libelle);
            if (nouvelles.size() >= place) break;
            if (cle.isEmpty() || !connues.add(cle)) continue;
            nouvelles.add(new CompetenceNouvelle("competence." + cle, libelle.trim()));
        }
        return nouvelles;
    }

    private static List<LangueProposee> langues(CompetencesLanguesResponse actuelles, List<LangueExtraite> lues) {
        Map<String, String> niveaux = new LinkedHashMap<>();
        actuelles.langues().forEach(l -> niveaux.put(l.code(), l.niveau()));
        int place = ApplicationProfilExtrait.LANGUES_MAX - actuelles.langues().size();
        Set<String> vues = new HashSet<>();
        List<LangueProposee> proposees = new ArrayList<>();
        for (LangueExtraite l : lues) {
            if (!vues.add(l.code())) continue;
            String actuel = niveaux.get(l.code());
            if (actuel == null) {
                if (place-- <= 0) continue;
                String niveau = l.niveau() == null ? NiveauLangue.INTERMEDIAIRE.name() : l.niveau();
                proposees.add(new LangueProposee("langue." + l.code(), Nature.NOUVEAU, l.code(), null, niveau));
            } else if (l.niveau() != null && !l.niveau().equals(actuel)) {
                proposees.add(new LangueProposee("langue." + l.code(), Nature.MODIFIE, l.code(), actuel, l.niveau()));
            }
        }
        return proposees;
    }

    // --- outils ---

    private static Map<String, String> valeurs(List<Changement> changements) {
        Map<String, String> v = new LinkedHashMap<>();
        changements.forEach(c -> v.put(c.champ(), c.propose()));
        return v;
    }

    /** « 2017 » se compare à l'année, « 2017-09 » au mois. */
    static boolean memeDate(LocalDate actuelle, String lue) {
        return actuelle != null && lue != null && aLaPrecision(actuelle, lue).equals(lue);
    }

    static String aLaPrecision(LocalDate date, String modele) {
        if (date == null) return null;
        return modele != null && modele.length() == 4 ? String.valueOf(date.getYear()) : date.toString().substring(0, 7);
    }

    private static boolean rempli(String texte) {
        return texte != null && !texte.isBlank();
    }

    private static boolean memeTexte(String a, String b) {
        return normaliser(a).equals(normaliser(b));
    }

    private static String normaliser(String texte) {
        return texte == null ? "" : texte.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }
}
