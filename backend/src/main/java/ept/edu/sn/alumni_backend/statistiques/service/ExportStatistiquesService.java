package ept.edu.sn.alumni_backend.statistiques.service;

import ept.edu.sn.alumni_backend.statistiques.dto.StatistiquesInsertionResponse.Nationalites;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import ept.edu.sn.alumni_backend.enums.TypeDiplome;
import ept.edu.sn.alumni_backend.statistiques.dto.ExportPdfRequest;
import ept.edu.sn.alumni_backend.statistiques.dto.StatistiquesInsertionResponse;
import ept.edu.sn.alumni_backend.statistiques.dto.StatistiquesInsertionResponse.Compte;
import ept.edu.sn.alumni_backend.statistiques.dto.StatistiquesInsertionResponse.Parite;
import ept.edu.sn.alumni_backend.statistiques.dto.StatistiquesInsertionResponse.Repartition;
import ept.edu.sn.alumni_backend.utilisateur.Utilisateur;
import lombok.RequiredArgsConstructor;

/**
 * Exports des statistiques d'insertion (ALU-49), réservés à l'administration : un classeur Excel (un onglet par
 * tableau) et un rapport PDF (chiffres clés puis les graphiques dessinés par le navigateur). Les deux reprennent
 * exactement les chiffres de la page pour les mêmes filtres.
 */
@Service
@RequiredArgsConstructor
public class ExportStatistiquesService {
    private static final ZoneId THIES = ZoneId.of("Africa/Dakar");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMMM yyyy 'à' HH:mm", Locale.FRENCH);
    private static final Map<TypeDiplome, String> CYCLES = Map.of(TypeDiplome.INGENIEUR, "Ingénieur", TypeDiplome.MASTER, "Master",
        TypeDiplome.DOCTORAT, "Doctorat", TypeDiplome.LICENCE, "Licence", TypeDiplome.MASTERE, "Mastère");

    private final StatistiquesInsertionService statistiques;

    /** Fichier produit : nom proposé au téléchargement et contenu. */
    public record Fichier(String nom, byte[] contenu) {
    }

    record Perimetre(String libelle, String suffixe) {
    }

    public Fichier excel(Utilisateur lecteur, UUID filiere, Integer promotion, TypeDiplome diplome) {
        StatistiquesInsertionResponse s = charger(lecteur, filiere, promotion, diplome);
        Perimetre p = perimetre(s, filiere, promotion, diplome);
        try (XSSFWorkbook classeur = new XSSFWorkbook(); ByteArrayOutputStream sortie = new ByteArrayOutputStream()) {
            Styles styles = new Styles(classeur);
            Sheet synthese = classeur.createSheet("Synthèse");
            int ligne = 0;
            ecrireTexte(synthese.createRow(ligne++), styles.titre, "Statistiques d'insertion des diplômés — " + p.libelle());
            ecrireTexte(synthese.createRow(ligne++), null, "Chiffres au " + DATE.format(s.calculeLe().atZone(THIES)));
            ligne++;
            ecrireTexte(synthese.createRow(ligne++), styles.entete, "Indicateur", "Valeur");
            var sy = s.synthese();
            Object[][] lignes = {
                {"Diplômés", sy.diplomes()}, {"Situation déclarée", sy.declares()}, {"Situation déduite du parcours", sy.deduits()},
                {"En poste (salariés et entrepreneurs)", sy.enPoste()}, {"En recherche d'emploi", sy.enRecherche()},
                {"En études", sy.enEtudes()}, {"Autre", sy.autre()}, {"Non renseigné", sy.nonRenseigne()},
                {"Taux d'insertion", new Taux(sy.tauxInsertion())}, {"Situation connue", new Taux(sy.tauxReponse())},
                {"Délai médian du premier emploi (mois)", s.delai().medianeMois()}, {"Délai moyen du premier emploi (mois)", s.delai().moyenneMois()},
                {"Embauchés avant ou au diplôme", new Taux(s.delai().partAvantDiplome())},
                {"En poste au Sénégal", s.zones().senegal()}, {"En poste ailleurs en Afrique", s.zones().afrique()},
                {"En poste hors d'Afrique", s.zones().horsAfrique()},
            };
            for (Object[] l : lignes) ecrire(synthese.createRow(ligne++), styles, l);
            ajuster(synthese, 2);

            repartition(classeur, styles, "Par promotion", "Promotion", s.parPromotion());
            repartition(classeur, styles, "Par génie", "Génie", s.parFiliere());
            repartition(classeur, styles, "Par cycle", "Cycle", s.parNiveau());
            parite(classeur, styles, s.pariteParPromotion());
            comptes(classeur, styles, "Délai premier emploi", "Délai", s.delai().tranches());
            comptes(classeur, styles, "Secteurs", "Secteur", s.secteurs());
            comptes(classeur, styles, "Pays", "Pays (code ISO)", s.pays());
            comptes(classeur, styles, "Contrats", "Contrat", s.contrats());
            comptes(classeur, styles, "Types d'employeur", "Type", s.typesOrganisme());
            nationalites(classeur, styles, "Nationalités des diplômés", "Diplômés", s.nationalitesDiplomes());
            nationalites(classeur, styles, "Nationalités des étudiants", "Étudiants", s.nationalitesEtudiants());
            Sheet cs = feuille(classeur, styles, "Contrats par secteur", "Secteur", "Contrat", "Diplômés en poste");
            int i = 1;
            for (var secteur : s.contratsParSecteur()) {
                for (Compte c : secteur.contrats()) ecrire(cs.createRow(i++), styles, secteur.libelle(), c.libelle(), c.nombre());
            }
            ajuster(cs, 3);
            if (s.perimetre().employeursVisibles()) comptes(classeur, styles, "Premiers employeurs", "Organisme", s.employeurs());

            classeur.write(sortie);
            return new Fichier("statistiques-insertion_" + p.suffixe() + "_" + LocalDate.now(THIES) + ".xlsx", sortie.toByteArray());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public Fichier pdf(Utilisateur lecteur, ExportPdfRequest demande) {
        StatistiquesInsertionResponse s = charger(lecteur, demande.filiere(), demande.promotion(), demande.diplome());
        Perimetre p = perimetre(s, demande.filiere(), demande.promotion(), demande.diplome());
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream sortie = new ByteArrayOutputStream()) {
            new RapportPdf(document).ecrire(s, p.libelle(), DATE.format(s.calculeLe().atZone(THIES)), logo(document), demande.graphiques());
            document.save(sortie);
            return new Fichier("statistiques-insertion_" + p.suffixe() + "_" + LocalDate.now(THIES) + ".pdf", sortie.toByteArray());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private StatistiquesInsertionResponse charger(Utilisateur lecteur, UUID filiere, Integer promotion, TypeDiplome diplome) {
        StatistiquesInsertionResponse s = statistiques.consulter(lecteur, filiere, promotion, diplome);
        if (!s.perimetre().exportAutorise()) {
            throw new SecurityException("L'export des statistiques est réservé à l'administration.");
        }
        return s;
    }

    /** « Génie Civil · Master · promotion 2020 », et le même en clair pour le nom du fichier. */
    static Perimetre perimetre(StatistiquesInsertionResponse s, UUID filiere, Integer promotion, TypeDiplome diplome) {
        String genie = filiere == null ? "Toute l'école" : s.parFiliere().stream()
            .filter(f -> f.cle().equals(filiere.toString())).map(Repartition::libelle).findFirst().orElse("Génie");
        List<String> parties = new ArrayList<>(List.of(genie, diplome == null ? "tous cycles" : CYCLES.get(diplome)));
        if (promotion != null) parties.add("promotion " + promotion);
        String libelle = String.join(" · ", parties);
        String suffixe = Normalizer.normalize(String.join("_", parties), Normalizer.Form.NFD).replaceAll("\\p{M}", "")
            .toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]+", "-").replaceAll("-+", "-").replaceAll("(^-|-$)", "");
        return new Perimetre(libelle, suffixe);
    }

    private static PDImageXObject logo(PDDocument document) throws IOException {
        try (InputStream flux = ExportStatistiquesService.class.getResourceAsStream("/export/logo-ept.png")) {
            return flux == null ? null : PDImageXObject.createFromByteArray(document, flux.readAllBytes(), "logo-ept.png");
        }
    }

    // ---------- Excel ----------

    /** Un taux à écrire en pourcentage Excel (fraction mise en forme 0 %). */
    record Taux(Double valeur) {
    }

    private static final class Styles {
        final CellStyle titre;
        final CellStyle entete;
        final CellStyle pourcent;

        Styles(XSSFWorkbook classeur) {
            Font gras = classeur.createFont();
            gras.setBold(true);
            Font grand = classeur.createFont();
            grand.setBold(true);
            grand.setFontHeightInPoints((short) 14);
            titre = classeur.createCellStyle();
            titre.setFont(grand);
            entete = classeur.createCellStyle();
            entete.setFont(gras);
            entete.setFillForegroundColor(IndexedColors.PALE_BLUE.getIndex());
            entete.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            entete.setBorderBottom(BorderStyle.THIN);
            pourcent = classeur.createCellStyle();
            pourcent.setDataFormat(classeur.createDataFormat().getFormat("0%"));
        }
    }

    private static Sheet feuille(XSSFWorkbook classeur, Styles styles, String nom, String... entetes) {
        Sheet feuille = classeur.createSheet(nom);
        ecrireTexte(feuille.createRow(0), styles.entete, entetes);
        feuille.createFreezePane(0, 1);
        return feuille;
    }

    private static void repartition(XSSFWorkbook classeur, Styles styles, String nom, String colonne, List<Repartition> lignes) {
        Sheet f = feuille(classeur, styles, nom, colonne,
            "En poste", "En recherche d'emploi", "En études", "Autre", "Non renseigné", "Total", "Taux d'insertion");
        int i = 1;
        for (Repartition r : lignes) {
            ecrire(f.createRow(i++), styles, r.libelle(), r.enPoste(), r.enRecherche(), r.enEtudes(), r.autre(), r.nonRenseigne(),
                r.total(), new Taux(r.tauxInsertion()));
        }
        ajuster(f, 8);
    }

    private static void parite(XSSFWorkbook classeur, Styles styles, List<Parite> lignes) {
        Sheet f = feuille(classeur, styles, "Parité", "Promotion", "Femmes", "Hommes", "Genre non renseigné", "Part de femmes");
        int i = 1;
        for (Parite p : lignes) ecrire(f.createRow(i++), styles, p.libelle(), p.femmes(), p.hommes(), p.nonRenseigne(), new Taux(p.partFemmes()));
        ajuster(f, 5);
    }

    private static void nationalites(XSSFWorkbook classeur, Styles styles, String nom, String colonne, Nationalites n) {
        Sheet f = feuille(classeur, styles, nom, "Nationalité", colonne);
        int i = 1;
        for (Compte c : n.repartition()) ecrire(f.createRow(i++), styles, c.libelle(), c.nombre());
        ecrire(f.createRow(i++), styles, "Non renseignée", n.total() - n.renseignees());
        ecrire(f.createRow(i++), styles, "Nationalités représentées", n.nombre());
        ecrire(f.createRow(i), styles, "Part d'autres nationalités que sénégalaise", new Taux(n.partEtrangers()));
        ajuster(f, 2);
    }

    private static void comptes(XSSFWorkbook classeur, Styles styles, String nom, String colonne, List<Compte> comptes) {
        Sheet f = feuille(classeur, styles, nom, colonne, "Diplômés");
        int i = 1;
        for (Compte c : comptes) ecrire(f.createRow(i++), styles, c.libelle(), c.nombre());
        ajuster(f, 2);
    }

    private static void ecrire(Row ligne, Styles styles, Object... valeurs) {
        for (int i = 0; i < valeurs.length; i++) {
            Cell cellule = ligne.createCell(i);
            switch (valeurs[i]) {
                case null -> cellule.setBlank();
                case Taux t when t.valeur() == null -> cellule.setBlank();
                case Taux t -> { cellule.setCellValue(t.valeur()); cellule.setCellStyle(styles.pourcent); }
                case Number n -> cellule.setCellValue(n.doubleValue());
                default -> cellule.setCellValue(valeurs[i].toString());
            }
        }
    }

    private static void ecrireTexte(Row ligne, CellStyle style, String... valeurs) {
        for (int i = 0; i < valeurs.length; i++) {
            Cell cellule = ligne.createCell(i);
            cellule.setCellValue(valeurs[i]);
            if (style != null) cellule.setCellStyle(style);
        }
    }

    private static void ajuster(Sheet feuille, int colonnes) {
        for (int i = 0; i < colonnes; i++) {
            feuille.setColumnWidth(i, Math.min(60, Math.max(12, largeurMax(feuille, i))) * 256);
        }
    }

    private static int largeurMax(Sheet feuille, int colonne) {
        int max = 0;
        for (Row ligne : feuille) {
            Cell c = ligne.getCell(colonne);
            if (c != null) max = Math.max(max, c.toString().length() + 2);
        }
        return max;
    }

    // ---------- PDF ----------

    /** Mise en page A4 : en-tête, chiffres clés et situation, puis deux graphiques par page. */
    private static final class RapportPdf {
        private static final float MARGE = 40;
        private static final float LARGEUR = PDRectangle.A4.getWidth() - 2 * MARGE;
        private static final float[] PRIMAIRE = {1 / 255f, 67 / 255f, 101 / 255f};
        private static final float[] SECONDAIRE = {83 / 255f, 108 / 255f, 125 / 255f};

        private final PDDocument document;
        private final PDType1Font normal = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
        private final PDType1Font gras = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
        private PDPageContentStream flux;
        private float y;
        private int numero;

        RapportPdf(PDDocument document) {
            this.document = document;
        }

        void ecrire(StatistiquesInsertionResponse s, String perimetre, String date, PDImageXObject logo,
                List<ExportPdfRequest.Graphique> graphiques) throws IOException {
            nouvellePage();
            if (logo != null) flux.drawImage(logo, MARGE, y - 48, 48, 48);
            texte(gras, 18, PRIMAIRE, MARGE + 60, y - 20, "Statistiques d'insertion des diplômés");
            texte(normal, 11, SECONDAIRE, MARGE + 60, y - 38, perimetre);
            texte(normal, 9, SECONDAIRE, MARGE + 60, y - 52, "Chiffres au " + date + " · École Polytechnique de Thiès");
            y -= 80;

            var sy = s.synthese();
            titreSection("Chiffres clés");
            ligneValeur("Taux d'insertion (en poste / en poste ou en recherche)", pourcent(sy.tauxInsertion()));
            ligneValeur("Délai médian du premier emploi", mois(s.delai().medianeMois()));
            ligneValeur("Embauchés avant ou au diplôme", pourcent(s.delai().partAvantDiplome()));
            ligneValeur("Situation connue", pourcent(sy.tauxReponse()));
            ligneValeur("Diplômés", nombre(sy.diplomes()));
            y -= 10;
            titreSection("Situation des diplômés");
            ligneValeur("En poste (salariés et entrepreneurs)", nombre(sy.enPoste()));
            ligneValeur("En recherche d'emploi", nombre(sy.enRecherche()));
            ligneValeur("En études", nombre(sy.enEtudes()));
            ligneValeur("Autre", nombre(sy.autre()));
            ligneValeur("Non renseigné", nombre(sy.nonRenseigne()));
            ligneValeur("dont situations déduites du parcours", nombre(sy.deduits()));
            y -= 10;
            titreSection("Où travaillent-ils ?");
            ligneValeur("Au Sénégal", nombre(s.zones().senegal()));
            ligneValeur("Ailleurs en Afrique", nombre(s.zones().afrique()));
            ligneValeur("Hors d'Afrique", nombre(s.zones().horsAfrique()));
            y -= 10;
            titreSection("Nationalités");
            ligneValeur("Diplômés : nationalités représentées", nombre(s.nationalitesDiplomes().nombre()));
            ligneValeur("Diplômés : autres nationalités que sénégalaise", pourcent(s.nationalitesDiplomes().partEtrangers()));
            ligneValeur("Étudiants : nationalités représentées", nombre(s.nationalitesEtudiants().nombre()));
            ligneValeur("Étudiants : autres nationalités que sénégalaise", pourcent(s.nationalitesEtudiants().partEtrangers()));

            int surLaPage = 0;
            for (ExportPdfRequest.Graphique g : graphiques) {
                PDImageXObject image = image(g.image());
                if (image == null) continue;
                float hauteur = Math.min(300, LARGEUR * image.getHeight() / image.getWidth());
                float largeur = hauteur * image.getWidth() / image.getHeight();
                if (surLaPage == 2 || y - hauteur - 40 < MARGE) {
                    nouvellePage();
                    surLaPage = 0;
                }
                titreSection(g.titre());
                flux.drawImage(image, MARGE + (LARGEUR - largeur) / 2, y - hauteur, largeur, hauteur);
                y -= hauteur + 24;
                surLaPage++;
            }
            flux.close();
        }

        private void nouvellePage() throws IOException {
            if (flux != null) flux.close();
            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);
            flux = new PDPageContentStream(document, page);
            numero++;
            texte(normal, 8, SECONDAIRE, MARGE, 24, "EPT Alumni · Statistiques d'insertion · page " + numero);
            y = PDRectangle.A4.getHeight() - MARGE;
        }

        private void titreSection(String titre) throws IOException {
            texte(gras, 12, PRIMAIRE, MARGE, y - 12, titre);
            y -= 22;
        }

        private void ligneValeur(String libelle, String valeur) throws IOException {
            texte(normal, 10, SECONDAIRE, MARGE + 8, y - 10, libelle);
            float l = gras.getStringWidth(nettoyer(valeur)) / 1000 * 10;
            texte(gras, 10, PRIMAIRE, MARGE + LARGEUR - l, y - 10, valeur);
            y -= 16;
        }

        private void texte(PDType1Font police, float taille, float[] couleur, float x, float yTexte, String texte) throws IOException {
            flux.beginText();
            flux.setFont(police, taille);
            flux.setNonStrokingColor(couleur[0], couleur[1], couleur[2]);
            flux.newLineAtOffset(x, yTexte);
            flux.showText(nettoyer(texte));
            flux.endText();
        }

        private PDImageXObject image(String base64) {
            try {
                return PDImageXObject.createFromByteArray(document, Base64.getDecoder().decode(base64), "graphique.png");
            } catch (IOException | IllegalArgumentException e) {
                return null;
            }
        }

        /** La police standard ne couvre que WinAnsi : espaces fines et caractères hors jeu sont remplacés. */
        private String nettoyer(String texte) {
            StringBuilder sortie = new StringBuilder();
            texte.replace(' ', ' ').replace(' ', ' ').codePoints().forEach(c -> {
                String caractere = new String(Character.toChars(c));
                try {
                    normal.encode(caractere);
                    sortie.append(caractere);
                } catch (IOException | IllegalArgumentException e) {
                    sortie.append('?');
                }
            });
            return sortie.toString();
        }
    }

    private static final Function<Double, String> POURCENT = t -> Math.round(t * 100) + " %";

    private static String pourcent(Double taux) {
        return taux == null ? "-" : POURCENT.apply(taux);
    }

    private static String mois(Double valeur) {
        return valeur == null ? "-" : String.format(Locale.FRENCH, "%.1f mois", valeur).replace(".0 mois", " mois");
    }

    private static String nombre(Integer n) {
        return n == null ? "-" : String.valueOf(n);
    }
}
