package ept.edu.sn.alumni_backend.statistiques.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Indicateurs d'insertion des diplômés (épic A9). Tous les effectifs sont exacts ; un taux vaut null quand sa base est
 * vide. Les taux sont des fractions entre 0 et 1.
 */
public record StatistiquesInsertionResponse(
    Instant calculeLe,
    Perimetre perimetre,
    Synthese synthese,
    /** Une ligne par année de sortie, de la plus ancienne à la plus récente. */
    List<Repartition> parPromotion,
    /** Une ligne par génie ; ignore le filtre de génie pour comparer les génies entre eux. */
    List<Repartition> parFiliere,
    /** Une ligne par diplôme (ingénieur, master…). */
    List<Repartition> parNiveau,
    Delai delai,
    /** Secteur du poste en cours des diplômés en poste, du plus fréquent au moins fréquent. */
    List<Compte> secteurs,
    /** Pays du poste en cours (code ISO), à défaut pays de résidence, des diplômés en poste. */
    List<Compte> pays,
    Zones zones,
    /** Organismes du premier emploi les plus fréquents ; vide si le périmètre ne les montre pas. */
    List<Compte> employeurs,
    /** Part de femmes par année de sortie, de la plus ancienne à la plus récente. */
    List<Parite> pariteParPromotion,
    /** Contrat du poste en cours des diplômés en poste ; les entrepreneurs forment leur propre catégorie. */
    List<Compte> contrats,
    /** Type de l'organisme du poste en cours des diplômés en poste. */
    List<Compte> typesOrganisme,
    /** Contrats des diplômés en poste dans chacun des secteurs les plus fréquents. */
    List<ContratsDuSecteur> contratsParSecteur,
    /** Nationalités des diplômés retenus par les filtres. */
    Nationalites nationalitesDiplomes,
    /** Nationalités des étudiants actuels, filtrées par génie seulement. */
    Nationalites nationalitesEtudiants) {

    /** filieresDirigees : génies dont le lecteur est chef de département (il voit alors les employeurs). */
    public record Perimetre(List<UUID> filieresDirigees, boolean employeursVisibles, boolean exportAutorise) {
    }

    /** total = diplômés en poste dans le secteur ; contrats dans l'ordre de LIBELLES_CONTRAT. */
    public record ContratsDuSecteur(String cle, String libelle, Integer total, List<Compte> contrats) {
    }

    /**
     * enPoste regroupe les salariés et les entrepreneurs ; deduits = situation non déclarée mais poste en cours dans le
     * parcours. tauxInsertion = enPoste / (enPoste + enRecherche) ; tauxReponse = (déclarés + déduits) / diplômés.
     */
    public record Synthese(Integer diplomes, Integer declares, Integer deduits, Integer enPoste, Integer enRecherche,
        Integer enEtudes, Integer autre, Integer nonRenseigne, Double tauxInsertion, Double tauxReponse) {
    }

    public record Repartition(String cle, String libelle, Integer enPoste, Integer enRecherche, Integer enEtudes, Integer autre,
        Integer nonRenseigne, Integer total, Double tauxInsertion) {
    }

    /**
     * Délai entre la diplomation (31 juillet de l'année de sortie) et le premier emploi hors stage, en mois. base = nombre
     * de diplômés ayant un premier emploi ; avantDiplome = part embauchée avant ou au diplôme.
     */
    public record Delai(Integer base, Double medianeMois, Double moyenneMois, Double partAvantDiplome, List<Compte> tranches) {
    }

    public record Compte(String cle, String libelle, Integer nombre) {
    }

    public record Zones(Integer senegal, Integer afrique, Integer horsAfrique, Integer inconnu) {
    }

    /**
     * total : population ; renseignees : nationalité connue ; nombre : nationalités distinctes ;
     * partEtrangers = (renseignees - senegal) / renseignees ; repartition : les dix premières, puis « Autres ».
     */
    public record Nationalites(Integer total, Integer renseignees, Integer nombre, Integer senegal, Double partEtrangers,
        List<Compte> repartition) {
    }

    /** partFemmes = femmes / (femmes + hommes) ; les genres non renseignés n'y entrent pas. */
    public record Parite(String cle, String libelle, Integer femmes, Integer hommes, Integer nonRenseigne, Double partFemmes) {
    }
}
