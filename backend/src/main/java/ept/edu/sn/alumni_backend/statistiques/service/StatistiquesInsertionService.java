package ept.edu.sn.alumni_backend.statistiques.service;

import ept.edu.sn.alumni_backend.statistiques.repository.LigneNationalite;
import ept.edu.sn.alumni_backend.statistiques.dto.StatistiquesInsertionResponse.Nationalites;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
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

import ept.edu.sn.alumni_backend.enums.TypeContrat;
import ept.edu.sn.alumni_backend.enums.TypeDiplome;
import ept.edu.sn.alumni_backend.enums.TypeOrganisme;
import ept.edu.sn.alumni_backend.filiere.repository.ChefDepartementRepository;
import ept.edu.sn.alumni_backend.organisme.SecteurActivite;
import ept.edu.sn.alumni_backend.statistiques.dto.StatistiquesInsertionResponse;
import ept.edu.sn.alumni_backend.statistiques.dto.StatistiquesInsertionResponse.Compte;
import ept.edu.sn.alumni_backend.statistiques.dto.StatistiquesInsertionResponse.ContratsDuSecteur;
import ept.edu.sn.alumni_backend.statistiques.dto.StatistiquesInsertionResponse.Delai;
import ept.edu.sn.alumni_backend.statistiques.dto.StatistiquesInsertionResponse.Parite;
import ept.edu.sn.alumni_backend.statistiques.dto.StatistiquesInsertionResponse.Perimetre;
import ept.edu.sn.alumni_backend.statistiques.dto.StatistiquesInsertionResponse.Repartition;
import ept.edu.sn.alumni_backend.statistiques.dto.StatistiquesInsertionResponse.Synthese;
import ept.edu.sn.alumni_backend.statistiques.dto.StatistiquesInsertionResponse.Zones;
import ept.edu.sn.alumni_backend.statistiques.repository.LigneDiplome;
import ept.edu.sn.alumni_backend.statistiques.repository.LigneEmploi;
import ept.edu.sn.alumni_backend.statistiques.repository.StatistiquesInsertionRepository;
import ept.edu.sn.alumni_backend.utilisateur.Genre;
import ept.edu.sn.alumni_backend.utilisateur.SituationActuelle;
import ept.edu.sn.alumni_backend.utilisateur.Utilisateur;

/**
 * Indicateurs d'insertion (ALU-43 à ALU-48), calculés à la demande puis gardés quelques minutes en mémoire.
 * - Diplômé : compte ALUMNI non suspendu. En poste = salarié ou entrepreneur. Sans situation déclarée, un poste en
 *   cours hors stage dans le parcours vaut « en poste » (compté dans deduits).
 * - Taux d'insertion = en poste / (en poste + en recherche) : les études et « autre » n'y entrent pas.
 * - Premier emploi = la plus ancienne expérience hors stage ; diplomation = 31 juillet de l'année de sortie.
 * - Périmètre : administration et enseignants voient l'école et chaque génie. Les employeurs sont réservés à
 *   l'administration et aux chefs de département ; l'export, à l'administration.
 */
@Service
public class StatistiquesInsertionService {
    private static final int MOIS_DIPLOMATION = 7;
    private static final int JOUR_DIPLOMATION = 31;
    private static final int NOMBRE_EMPLOYEURS = 10;
    private static final int NATIONALITES_AFFICHEES = 10;
    private static final ZoneId THIES = ZoneId.of("Africa/Dakar");

    private static final Map<TypeDiplome, String> LIBELLES_DIPLOME = Map.of(
        TypeDiplome.INGENIEUR, "Ingénieur", TypeDiplome.LICENCE, "Licence", TypeDiplome.MASTER, "Master",
        TypeDiplome.MASTERE, "Mastère", TypeDiplome.DOCTORAT, "Doctorat");

    private static final int NOMBRE_SECTEURS_CONTRATS = 8;
    private static final List<String> ORDRE_CONTRATS = List.of(
        "CDI", "CDD", "FONCTION_PUBLIQUE", "FREELANCE", "ENTREPRENEUR", "STAGE", "NON_RENSEIGNE");
    private static final Map<String, String> LIBELLES_CONTRAT = Map.of(
        "CDI", "CDI", "CDD", "CDD", "FREELANCE", "Indépendant", "FONCTION_PUBLIQUE", "Fonction publique",
        "STAGE", "Stage", "ENTREPRENEUR", "Entrepreneur", "NON_RENSEIGNE", "Non renseigné");
    private static final Map<String, String> LIBELLES_TYPE_ORGANISME = Map.of(
        "ENTREPRISE", "Entreprise", "ETABLISSEMENT_ENSEIGNEMENT", "Enseignement et recherche",
        "INSTITUTION_PUBLIQUE", "Institution publique", "ONG", "ONG", "AUTRE", "Autre", "NON_RENSEIGNE", "Non renseigné");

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

    private record Cle(UUID filiere, Integer promotion, TypeDiplome diplome, boolean employeursVisibles) {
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
        Perimetre perimetre = perimetre(lecteur);
        Cle cle = new Cle(filiere, promotion, diplome, perimetre.employeursVisibles());
        Instant maintenant = Instant.now();
        Entree entree = cache.get(cle);
        if (entree != null && entree.calculeLe().plus(dureeCache).isAfter(maintenant)) {
            return entree.reponse();
        }
        if (cache.size() > 500) {
            cache.clear();
        }
        StatistiquesInsertionResponse reponse = calculer(perimetre, filiere, promotion, diplome, maintenant);
        cache.put(cle, new Entree(maintenant, reponse));
        return reponse;
    }

    private Perimetre perimetre(Utilisateur lecteur) {
        return switch (lecteur.getRole()) {
            case ADMIN -> new Perimetre(List.of(), true, true);
            case PERSONNEL -> {
                List<UUID> dirigees = chefsRepository.findByChef_Id(lecteur.getId()).stream()
                    .map(c -> c.getFiliereId()).sorted().toList();
                yield new Perimetre(dirigees, !dirigees.isEmpty(), false);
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
        List<Diplome> comparaison = population;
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
            perimetre.employeursVisibles() ? employeurs(retenus) : List.of(),
            pariteParPromotion(retenus),
            contrats(enPoste),
            typesOrganisme(enPoste),
            contratsParSecteur(enPoste),
            nationalites(nationalitesMembres(retenus, promotion, diplome, filiere)));
    }

    /** Diplômés retenus, plus les étudiants quand ni promotion ni diplôme ne filtrent : ces filtres ne les concernent pas. */
    private List<String> nationalitesMembres(List<Diplome> retenus, Integer promotion, TypeDiplome diplome, UUID filiere) {
        List<String> codes = new ArrayList<>(retenus.stream().map(d -> d.ligne().nationalite()).toList());
        if (promotion == null && diplome == null) {
            repository.etudiants().stream().filter(e -> filiere == null || filiere.equals(e.filiereId()))
                .map(LigneNationalite::nationalite).forEach(codes::add);
        }
        return codes;
    }

    /** Répartition des nationalités : les codes inconnus ou absents comptent comme « non renseignée ». */
    static Nationalites nationalites(List<String> codes) {
        Map<String, Long> n = codes.stream().map(CodesPays::normaliser).filter(Objects::nonNull)
            .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));
        int renseignees = n.values().stream().mapToInt(Long::intValue).sum();
        List<Compte> tri = n.entrySet().stream()
            .sorted(Map.Entry.<String, Long>comparingByValue().reversed().thenComparing(e -> libellePays(e.getKey())))
            .map(e -> new Compte(e.getKey(), libellePays(e.getKey()), e.getValue().intValue())).toList();
        List<Compte> repartition = tri;
        if (tri.size() > NATIONALITES_AFFICHEES) {
            int autres = tri.subList(NATIONALITES_AFFICHEES, tri.size()).stream().mapToInt(Compte::nombre).sum();
            repartition = new ArrayList<>(tri.subList(0, NATIONALITES_AFFICHEES));
            repartition.add(new Compte("AUTRES", "Autres nationalités", autres));
        }
        int senegal = n.getOrDefault(CodesPays.SENEGAL, 0L).intValue();
        return new Nationalites(codes.size(), renseignees, n.size(), senegal, taux(renseignees - senegal, renseignees),
            List.copyOf(repartition));
    }

    private static String libellePays(String code) {
        return Locale.of("", code).getDisplayCountry(Locale.FRENCH);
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
        return new Synthese(diplomes.size(), declares, deduits,
            n.get(Categorie.EN_POSTE), n.get(Categorie.EN_RECHERCHE), n.get(Categorie.EN_ETUDES),
            n.get(Categorie.AUTRE), n.get(Categorie.NON_RENSEIGNE),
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
        return new Repartition(cle, libelle, n.get(Categorie.EN_POSTE), n.get(Categorie.EN_RECHERCHE),
            n.get(Categorie.EN_ETUDES), n.get(Categorie.AUTRE), n.get(Categorie.NON_RENSEIGNE),
            groupe.size(), taux(n.get(Categorie.EN_POSTE), n.get(Categorie.EN_POSTE) + n.get(Categorie.EN_RECHERCHE)));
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
            .map(e -> new Compte(e.getKey().name(), e.getKey().libelle, e.getValue())).toList();
        if (base == 0) {
            return new Delai(base, null, null, null, parTranche);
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
        return new Zones(senegal, afrique, ailleurs, inconnu);
    }

    private static List<Parite> pariteParPromotion(List<Diplome> diplomes) {
        Map<Integer, List<Diplome>> groupes = diplomes.stream().filter(d -> d.ligne().anneeSortie() != null)
            .collect(Collectors.groupingBy(d -> d.ligne().anneeSortie()));
        return groupes.keySet().stream().sorted()
            .map(annee -> parite(String.valueOf(annee), "Promotion " + annee, groupes.get(annee))).toList();
    }

    static Parite parite(String cle, String libelle, List<Diplome> groupe) {
        int femmes = (int) groupe.stream().filter(d -> d.ligne().genre() == Genre.FEMME).count();
        int hommes = (int) groupe.stream().filter(d -> d.ligne().genre() == Genre.HOMME).count();
        return new Parite(cle, libelle, femmes, hommes, groupe.size() - femmes - hommes,
            taux(femmes, femmes + hommes));
    }

    private static String contratDe(Diplome d) {
        if (d.ligne().situation() == SituationActuelle.ENTREPRENEUR) return "ENTREPRENEUR";
        TypeContrat contrat = d.posteEnCours() == null ? null : d.posteEnCours().typeContrat();
        return contrat == null ? "NON_RENSEIGNE" : contrat.name();
    }

    private static String secteurDe(Diplome d) {
        SecteurActivite s = d.posteEnCours() == null ? null : d.posteEnCours().secteur();
        return s == null ? "NON_RENSEIGNE" : s.name();
    }

    private static List<Compte> contrats(List<Diplome> enPoste) {
        return compterPar(enPoste, StatistiquesInsertionService::contratDe, cle -> LIBELLES_CONTRAT.getOrDefault(cle, cle));
    }

    /** Les secteurs les plus fréquents (hors non renseigné), chacun avec ses contrats dans un ordre fixe. */
    static List<ContratsDuSecteur> contratsParSecteur(List<Diplome> enPoste) {
        Map<String, List<Diplome>> parSecteur = enPoste.stream().filter(d -> !secteurDe(d).equals("NON_RENSEIGNE"))
            .collect(Collectors.groupingBy(StatistiquesInsertionService::secteurDe));
        return parSecteur.entrySet().stream()
            .sorted(Comparator.<Map.Entry<String, List<Diplome>>>comparingInt(e -> e.getValue().size()).reversed()
                .thenComparing(Map.Entry::getKey))
            .limit(NOMBRE_SECTEURS_CONTRATS)
            .map(e -> {
                Map<String, Long> n = e.getValue().stream().collect(Collectors.groupingBy(StatistiquesInsertionService::contratDe, Collectors.counting()));
                List<Compte> contrats = ORDRE_CONTRATS.stream().filter(n::containsKey)
                    .map(c -> new Compte(c, LIBELLES_CONTRAT.get(c), n.get(c).intValue())).toList();
                return new ContratsDuSecteur(e.getKey(), SecteurActivite.valueOf(e.getKey()).libelle(), e.getValue().size(), contrats);
            }).toList();
    }

    private static List<Compte> typesOrganisme(List<Diplome> enPoste) {
        return compterPar(enPoste, d -> {
            TypeOrganisme type = d.posteEnCours() == null ? null : d.posteEnCours().typeOrganisme();
            return type == null ? "NON_RENSEIGNE" : type.name();
        }, cle -> LIBELLES_TYPE_ORGANISME.getOrDefault(cle, cle));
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
            .map(e -> new Compte(e.getKey(), libelle.apply(e.getKey()), e.getValue().intValue())).toList();
    }

    static Double taux(int numerateur, int base) {
        return base == 0 ? null : arrondir((double) numerateur / base, 3);
    }

    private static double arrondir(double valeur, int decimales) {
        double facteur = Math.pow(10, decimales);
        return Math.round(valeur * facteur) / facteur;
    }
}
