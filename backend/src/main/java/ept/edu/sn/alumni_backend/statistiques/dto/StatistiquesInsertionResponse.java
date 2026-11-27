package ept.edu.sn.alumni_backend.statistiques.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Indicateurs d'insertion des diplômés (épic A9). Tout effectif compris entre 1 et seuilMasquage - 1 vaut null
 * (affiché « < 5 »), et tout taux calculé sur moins de seuilMasquage personnes vaut null : une petite promotion ne
 * permet pas de reconnaître quelqu'un. Les taux sont des fractions entre 0 et 1.
 */
public record StatistiquesInsertionResponse(
    Instant calculeLe,
    Perimetre perimetre,
    Synthese synthese,
    /** Une ligne par année de sortie, de la plus ancienne à la plus récente. */
    List<Repartition> parPromotion,
    /** Une ligne par génie ; ignore le filtre de génie pour comparer les génies entre eux (sauf chef de département). */
    List<Repartition> parFiliere,
    /** Une ligne par diplôme (ingénieur, master…). */
    List<Repartition> parNiveau,
    Delai delai,
    /** Secteur du poste en cours des diplômés en poste, du plus fréquent au moins fréquent. */
    List<Compte> secteurs,
    /** Pays du poste en cours (code ISO), à défaut pays de résidence, des diplômés en poste. */
    List<Compte> pays,
    Zones zones,
    /** Génie → secteur du poste en cours, pour le diagramme de flux. */
    List<Flux> flux,
    /** Organismes du premier emploi les plus fréquents ; vide si le périmètre ne les montre pas. */
    List<Compte> employeurs) {

    public record Perimetre(UUID filiereImposee, String nomFiliereImposee, boolean employeursVisibles, boolean exportAutorise,
        int seuilMasquage) {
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

    public record Flux(String filiere, String secteur, Integer nombre) {
    }
}
