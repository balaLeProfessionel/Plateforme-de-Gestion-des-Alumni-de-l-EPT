package ept.edu.sn.alumni_backend.statistiques.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

import ept.edu.sn.alumni_backend.statistiques.dto.StatistiquesInsertionResponse.Compte;
import ept.edu.sn.alumni_backend.statistiques.dto.StatistiquesInsertionResponse.Nationalites;

class NationalitesStatistiquesTests {

    @Test
    void compteLesNationalitesConnuesEtMetLesAbsentesAPart() {
        Nationalites n = StatistiquesInsertionService.nationalites(Arrays.asList("SN", "SN", "SN", "ML", "Mali", null, "ZZ"));

        assertEquals(7, n.total());
        assertEquals(5, n.renseignees());
        assertEquals(2, n.nombre());
        assertEquals(3, n.senegal());
        assertEquals(0.4, n.partEtrangers());
        assertEquals(List.of(new Compte("SN", "Sénégal", 3), new Compte("ML", "Mali", 2)), n.repartition());
    }

    @Test
    void regroupeAuDelaDesDixPremieresEnAutres() {
        List<String> codes = new ArrayList<>();
        for (String code : List.of("SN", "ML", "GN", "BF", "NE", "BJ", "TG", "CI", "CM", "MR", "GA", "TD")) {
            codes.add(code);
        }
        codes.add("SN");

        Nationalites n = StatistiquesInsertionService.nationalites(codes);

        assertEquals(12, n.nombre());
        assertEquals(11, n.repartition().size());
        assertEquals(new Compte("SN", "Sénégal", 2), n.repartition().get(0));
        assertEquals(new Compte("AUTRES", "Autres nationalités", 2), n.repartition().get(10));
    }

    @Test
    void sansNationaliteRenseigneeLaPartEstInconnue() {
        Nationalites n = StatistiquesInsertionService.nationalites(Arrays.asList(null, ""));

        assertEquals(2, n.total());
        assertEquals(0, n.renseignees());
        assertNull(n.partEtrangers());
        assertEquals(List.of(), n.repartition());
    }
}
