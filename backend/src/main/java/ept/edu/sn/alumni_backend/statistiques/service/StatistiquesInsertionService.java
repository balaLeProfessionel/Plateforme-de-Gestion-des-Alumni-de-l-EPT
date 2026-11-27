package ept.edu.sn.alumni_backend.statistiques.service;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ept.edu.sn.alumni_backend.enums.TypeDiplome;
import ept.edu.sn.alumni_backend.filiere.entity.ChefDepartement;
import ept.edu.sn.alumni_backend.filiere.repository.ChefDepartementRepository;
import ept.edu.sn.alumni_backend.organisme.SecteurActivite;
import ept.edu.sn.alumni_backend.statistiques.dto.StatistiquesInsertionResponse;
import ept.edu.sn.alumni_backend.statistiques.dto.StatistiquesInsertionResponse.Compte;
import ept.edu.sn.alumni_backend.statistiques.dto.StatistiquesInsertionResponse.Delai;
import ept.edu.sn.alumni_backend.statistiques.dto.StatistiquesInsertionResponse.Flux;
import ept.edu.sn.alumni_backend.statistiques.dto.StatistiquesInsertionResponse.Perimetre;
import ept.edu.sn.alumni_backend.statistiques.dto.StatistiquesInsertionResponse.Repartition;
import ept.edu.sn.alumni_backend.statistiques.dto.StatistiquesInsertionResponse.Synthese;
import ept.edu.sn.alumni_backend.statistiques.dto.StatistiquesInsertionResponse.Zones;
import ept.edu.sn.alumni_backend.statistiques.repository.LigneDiplome;
import ept.edu.sn.alumni_backend.statistiques.repository.LigneEmploi;
import ept.edu.sn.alumni_backend.statistiques.repository.StatistiquesInsertionRepository;
import ept.edu.sn.alumni_backend.utilisateur.Utilisateur;

/**
 * Indicateurs d'insertion (ALU-43 à ALU-48), calculés à la demande puis gardés quelques minutes en mémoire.
 * - Diplômé : compte ALUMNI non suspendu. En poste = salarié ou entrepreneur. Sans situation déclarée, un poste en
 *   cours hors stage dans le parcours vaut « en poste » (compté dans deduits).
 * - Taux d'insertion = en poste / (en poste + en recherche) : les études et « autre » n'y entrent pas.
 * - Premier emploi = la plus ancienne expérience hors stage ; diplomation = 31 juillet de l'année de sortie.
 * - Périmètre : un administrateur voit tout ; un chef de département, son génie seul ; les autres enseignants,
 *   toute l'école. Les enseignants ne voient ni les employeurs ni l'export.
 */
@Service
public class StatistiquesInsertionService {
    static final int SEUIL_MASQUAGE = 5;
    private static final int MOIS_DIPLOMATION = 7;
    private static final int JOUR_DIPLOMATION = 31;
    private static final int NOMBRE_EMPLOYEURS = 10;
    private static final ZoneId THIES = ZoneId.of("Africa/Dakar");

    private static final Map<TypeDiplome, String> LIBELLES_DIPLOME = Map.of(
        TypeDiplome.INGENIEUR, "Ingénieur", TypeDiplome.LICENCE, "Licence", TypeDiplome.MASTER, "Master",
        TypeDiplome.MASTERE, "Mastère", TypeDiplome.DOCTORAT, "Doctorat");

    enum Categorie { EN_POSTE, EN_RECHERCHE, EN_ETUDES, AUTRE, NON_RENSEIGNE }

    enum Tranche {
        AVANT_DIPLOME("Avant ou au diplôme"), MOINS_DE_3("Moins de 3 mois"), DE_3_A_6("3 à 6 mois"),
        DE_6_A_12("6 à 12 mois"), PLUS_DE_12("Plus de 12 mois");

        final String libelle;

        Tranche(String libelle) {
            this.libelle = libelle;
        }
    }

    /** Un diplômé évalué : sa catégorie, son poste en cours et son premier emploi (null si absents). */
    record Diplome(LigneDiplome ligne, Categorie categorie, boolean deduit, LigneEmploi posteEnCours, LigneEmploi premierEmploi) {
    }

    private record Cle(UUID filiere, Integer promotion, TypeDiplome diplome, UUID filiereImposee, boolean employeursVisibles) {
    }

    private record Entree(Instant calculeLe, StatistiquesInsertionResponse reponse) {
    }

    private final StatistiquesInsertionRepository repository;
    private final ChefDepartementRepository chefsRepository;
    private final Duration dureeCache;
    private final Map<Cle, Entree> cache = new ConcurrentHashMap<>();

    public StatistiquesInsertionService(StatistiquesInsertionRepository repository, ChefDepartementRepository chefsRepository,
            @Value("${app.statistiques.cache-secondes:600}") long secondesCache) {
        this.repository = repository;
        this.chefsRepository = chefsRepository;
        this.dureeCache = Duration.ofSeconds(secondesCache);
    }

    @Transactional(readOnly = true)
    public StatistiquesInsertionResponse consulter(Utilisateur lecteur, UUID filiere, Integer promotion, TypeDiplome diplome) {
        Perimetre perimetre = perimetre(lecteur, filiere);
        UUID filtreFiliere = perimetre.filiereImposee() != null ? perimetre.filiereImposee() : filiere;
        Cle cle = new Cle(filtreFiliere, promotion, diplome, perimetre.filiereImposee(), perimetre.employeursVisibles());
        Instant maintenant = Instant.now();
        Entree entree = cache.get(cle);
        if (entree != null && entree.calculeLe().plus(dureeCache).isAfter(maintenant)) {
            return entree.reponse();
        }
        if (cache.size() > 500) {
            cache.clear();
        }
        StatistiquesInsertionResponse reponse = calculer(perimetre, filtreFiliere, promotion, diplome, maintenant);
        cache.put(cle, new Entree(maintenant, reponse));
        return reponse;
    }

    private Perimetre perimetre(Utilisateur lecteur, UUID filiereDemandee) {
        return switch (lecteur.getRole()) {
            case ADMIN -> new Perimetre(null, null, true, true, SEUIL_MASQUAGE);
            case PERSONNEL -> {
                List<ChefDepartement> departements = chefsRepository.findByChef_Id(lecteur.getId());
                if (departements.isEmpty()) {
                    yield new Perimetre(null, null, false, false, SEUIL_MASQUAGE);
                }
                ChefDepartement choisi = departements.stream()
                    .filter(d -> d.getFiliereId().equals(filiereDemandee)).findFirst().orElse(departements.getFirst());
                yield new Perimetre(choisi.getFiliereId(), choisi.getFiliere().getNom(), false, false, SEUIL_MASQUAGE);
            }
            default -> throw new SecurityException("Les statistiques d'insertion sont réservées à l'administration et aux enseignants.");
        };
    }

    StatistiquesInsertionResponse calculer(Perimetre perimetre, UUID filiere, Integer promotion, TypeDiplome diplome, Instant maintenant) {
        LocalDate aujourdHui = LocalDate.ofInstant(maintenant, THIES);
        Map<UUID, List<LigneEmploi>> emplois = repository.emplois().stream()
            .collect(Collectors.groupingBy(LigneEmploi::utilisateurId));
        List<Diplome> population = repository.diplomes(promotion, diplome).stream()
            .map(l -> evaluer(l, emplois.getOrDefault(l.id(), List.of()), aujourdHui)).toList();
        List<Diplome> retenus = filiere == null ? population
            : population.stream().filter(d -> filiere.equals(d.ligne().filiereId())).toList();
        List<Diplome> comparaison = perimetre.filiereImposee() != null ? retenus : population;
        List<Diplome> enPoste = retenus.stream().filter(d -> d.categorie() == Categorie.EN_POSTE).toList();

        return new StatistiquesInsertionResponse(
            maintenant,
            perimetre,
            synthese(retenus),
            repartitions(retenus.stream().filter(d -> d.ligne().anneeSortie() != null).toList(),
                d -> String.valueOf(d.ligne().anneeSortie()), cle -> "Promotion " + cle, Comparator.naturalOrder()),
            repartitionsParFiliere(comparaison),
            repartitions(retenus.stream().filter(d -> d.ligne().diplome() != null).toList(),
                d -> d.ligne().diplome().name(), cle -> LIBELLES_DIPLOME.get(TypeDiplome.valueOf(cle)),
                Comparator.comparing(TypeDiplome::valueOf)),
            delai(retenus),
            secteurs(enPoste),
            pays(enPoste),
            zones(enPoste),
            flux(enPoste),
            perimetre.employeursVisibles() ? employeurs(retenus) : List.of());
    }

    static Diplome evaluer(LigneDiplome ligne, List<LigneEmploi> emplois, LocalDate aujourdHui) {
        LigneEmploi posteEnCours = emplois.stream()
            .filter(e -> e.dateFin() == null || !e.dateFin().isBefore(aujourdHui))
            .max(Comparator.comparing(LigneEmploi::dateDebut, Comparator.nullsFirst(Comparator.naturalOrder())))
            .orElse(null);
        LigneEmploi premierEmploi = emplois.stream().filter(e -> e.dateDebut() != null)
            .min(Comparator.comparing(LigneEmploi::dateDebut)).orElse(null);
        Categorie categorie;
        boolean deduit = false;
        if (ligne.situation() == null) {
            deduit = posteEnCours != null;
            categorie = deduit ? Categorie.EN_POSTE : Categorie.NON_RENSEIGNE;
        } else {
            categorie = switch (ligne.situation()) {
                case EN_POSTE, ENTREPRENEUR -> Categorie.EN_POSTE;
                case EN_RECHERCHE -> Categorie.EN_RECHERCHE;
                case EN_ETUDES -> Categorie.EN_ETUDES;
                case AUTRE -> Categorie.AUTRE;
            };
        }
        return new Diplome(ligne, categorie, deduit, posteEnCours, premierEmploi);
    }

    private static Synthese synthese(List<Diplome> diplomes) {
        Map<Categorie, Integer> n = compterCategories(diplomes);
        int deduits = (int) diplomes.stream().filter(Diplome::deduit).count();
        int declares = (int) diplomes.stream().filter(d -> d.ligne().situation() != null).count();
        return new Synthese(masquer(diplomes.size()), masquer(declares), masquer(deduits),
            masquer(n.get(Categorie.EN_POSTE)), masquer(n.get(Categorie.EN_RECHERCHE)), masquer(n.get(Categorie.EN_ETUDES)),
            masquer(n.get(Categorie.AUTRE)), masquer(n.get(Categorie.NON_RENSEIGNE)),
            taux(n.get(Categorie.EN_POSTE), n.get(Categorie.EN_POSTE) + n.get(Categorie.EN_RECHERCHE)),
            taux(declares + deduits, diplomes.size()));
    }

    private static List<Repartition> repartitions(List<Diplome> diplomes, Function<Diplome, String> cle,
            Function<String, String> libelle, Comparator<String> ordre) {
        Map<String, List<Diplome>> groupes = diplomes.stream().collect(Collectors.groupingBy(cle));
        return groupes.keySet().stream().sorted(ordre)
            .map(c -> repartition(c, libelle.apply(c), groupes.get(c))).toList();
    }

    private static List<Repartition> repartitionsParFiliere(List<Diplome> diplomes) {
        Map<UUID, List<Diplome>> groupes = diplomes.stream().filter(d -> d.ligne().filiereId() != null)
            .collect(Collectors.groupingBy(d -> d.ligne().filiereId()));
        return groupes.values().stream()
            .map(g -> repartition(g.getFirst().ligne().filiereId().toString(), g.getFirst().ligne().nomFiliere(), g))
            .sorted(Comparator.comparing(Repartition::libelle)).toList();
    }

    private static Repartition repartition(String cle, String libelle, List<Diplome> groupe) {
        Map<Categorie, Integer> n = compterCategories(groupe);
        return new Repartition(cle, libelle, masquer(n.get(Categorie.EN_POSTE)), masquer(n.get(Categorie.EN_RECHERCHE)),
            masquer(n.get(Categorie.EN_ETUDES)), masquer(n.get(Categorie.AUTRE)), masquer(n.get(Categorie.NON_RENSEIGNE)),
            masquer(groupe.size()), taux(n.get(Categorie.EN_POSTE), n.get(Categorie.EN_POSTE) + n.get(Categorie.EN_RECHERCHE)));
    }

    private static Map<Categorie, Integer> compterCategories(List<Diplome> diplomes) {
        Map<Categorie, Integer> n = new EnumMap<>(Categorie.class);
        for (Categorie c : Categorie.values()) {
            n.put(c, 0);
        }
        diplomes.forEach(d -> n.merge(d.categorie(), 1, Integer::sum));
        return n;
    }

    static Delai delai(List<Diplome> diplomes) {
        List<Long> mois = new ArrayList<>();
        Map<Tranche, Integer> tranches = new EnumMap<>(Tranche.class);
        for (Tranche t : Tranche.values()) {
            tranches.put(t, 0);
        }
        int avant = 0;
        for (Diplome d : diplomes) {
            if (d.ligne().anneeSortie() == null || d.premierEmploi() == null) {
                continue;
            }
            LocalDate diplomation = LocalDate.of(d.ligne().anneeSortie(), MOIS_DIPLOMATION, JOUR_DIPLOMATION);
            LocalDate debut = d.premierEmploi().dateDebut();
            long m;
            Tranche tranche;
            if (!debut.isAfter(diplomation)) {
                m = 0;
                avant++;
                tranche = Tranche.AVANT_DIPLOME;
            } else {
                m = ChronoUnit.MONTHS.between(diplomation, debut);
                tranche = m < 3 ? Tranche.MOINS_DE_3 : m < 6 ? Tranche.DE_3_A_6 : m < 12 ? Tranche.DE_6_A_12 : Tranche.PLUS_DE_12;
            }
            mois.add(m);
            tranches.merge(tranche, 1, Integer::sum);
        }
        int base = mois.size();
        List<Compte> parTranche = tranches.entrySet().stream()
            .map(e -> new Compte(e.getKey().name(), e.getKey().libelle, masquer(e.getValue()))).toList();
        if (base < SEUIL_MASQUAGE) {
            return new Delai(masquer(base), null, null, null, parTranche);
        }
        List<Long> tries = mois.stream().sorted().toList();
        double mediane = base % 2 == 1 ? tries.get(base / 2) : (tries.get(base / 2 - 1) + tries.get(base / 2)) / 2.0;
        double moyenne = mois.stream().mapToLong(Long::longValue).average().orElse(0);
        return new Delai(base, arrondir(mediane, 1), arrondir(moyenne, 1), taux(avant, base), parTranche);
    }

    private static List<Compte> secteurs(List<Diplome> enPoste) {
        return compterPar(enPoste, d -> {
            SecteurActivite s = d.posteEnCours() == null ? null : d.posteEnCours().secteur();
            return s == null ? "NON_RENSEIGNE" : s.name();
        }, cle -> cle.equals("NON_RENSEIGNE") ? "Non renseigné" : SecteurActivite.valueOf(cle).libelle());
    }

    private static String paysDe(Diplome d) {
        String pays = d.posteEnCours() == null ? null : CodesPays.normaliser(d.posteEnCours().pays());
        return pays != null ? pays : CodesPays.normaliser(d.ligne().paysResidence());
    }

    private static List<Compte> pays(List<Diplome> enPoste) {
        return compterPar(enPoste.stream().filter(d -> paysDe(d) != null).toList(), StatistiquesInsertionService::paysDe,
            code -> Locale.of("", code).getDisplayCountry(Locale.FRENCH));
    }

    private static Zones zones(List<Diplome> enPoste) {
        int senegal = 0;
        int afrique = 0;
        int ailleurs = 0;
        int inconnu = 0;
        for (Diplome d : enPoste) {
            String code = paysDe(d);
            if (code == null) inconnu++;
            else if (code.equals(CodesPays.SENEGAL)) senegal++;
            else if (CodesPays.africain(code)) afrique++;
            else ailleurs++;
        }
        return new Zones(masquer(senegal), masquer(afrique), masquer(ailleurs), masquer(inconnu));
    }

    private static List<Flux> flux(List<Diplome> enPoste) {
        Map<String, Map<String, Integer>> n = new LinkedHashMap<>();
        for (Diplome d : enPoste) {
            if (d.ligne().nomFiliere() == null) {
                continue;
            }
            SecteurActivite s = d.posteEnCours() == null ? null : d.posteEnCours().secteur();
            String secteur = s == null ? "Non renseigné" : s.libelle();
            n.computeIfAbsent(d.ligne().nomFiliere(), k -> new LinkedHashMap<>()).merge(secteur, 1, Integer::sum);
        }
        List<Flux> resultat = new ArrayList<>();
        n.forEach((filiere, parSecteur) -> parSecteur.forEach((secteur, nombre) -> resultat.add(new Flux(filiere, secteur, masquer(nombre)))));
        resultat.sort(Comparator.comparing(Flux::filiere).thenComparing(Flux::secteur));
        return resultat;
    }

    private static List<Compte> employeurs(List<Diplome> diplomes) {
        List<Diplome> avecEmploi = diplomes.stream().filter(d -> d.premierEmploi() != null).toList();
        Map<UUID, String> noms = avecEmploi.stream().collect(Collectors.toMap(
            d -> d.premierEmploi().organismeId(), d -> Objects.toString(d.premierEmploi().nomOrganisme(), ""), (a, b) -> a));
        return compterPar(avecEmploi, d -> d.premierEmploi().organismeId().toString(), cle -> noms.get(UUID.fromString(cle)))
            .stream().limit(NOMBRE_EMPLOYEURS).toList();
    }

    /** Comptage par clé, du plus fréquent au moins fréquent (ordre alphabétique des libellés à égalité). */
    private static List<Compte> compterPar(List<Diplome> diplomes, Function<Diplome, String> cle, Function<String, String> libelle) {
        Map<String, Long> n = diplomes.stream().collect(Collectors.groupingBy(cle, Collectors.counting()));
        return n.entrySet().stream()
            .sorted(Map.Entry.<String, Long>comparingByValue().reversed()
                .thenComparing(e -> libelle.apply(e.getKey())))
            .map(e -> new Compte(e.getKey(), libelle.apply(e.getKey()), masquer(e.getValue().intValue()))).toList();
    }

    static Integer masquer(int nombre) {
        return nombre > 0 && nombre < SEUIL_MASQUAGE ? null : nombre;
    }

    static Double taux(int numerateur, int base) {
        return base < SEUIL_MASQUAGE ? null : arrondir((double) numerateur / base, 3);
    }

    private static double arrondir(double valeur, int decimales) {
        double facteur = Math.pow(10, decimales);
        return Math.round(valeur * facteur) / facteur;
    }
}
