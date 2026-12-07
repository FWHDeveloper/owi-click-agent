package com.orange.wholesale.agent;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class OwiClickAgentApplicationTests {


    private ClickPortalTools clickPortalTools;

    @BeforeEach
    void setUp() {


    }

    @Test
    @DisplayName("TMF620 - Doit retourner un devis valide et le câble Hannibal entre Bizerte et Marseille")
    void testVerifierPrixClick() {
        String resultat = clickPortalTools.checkClickPrice("Bizerte", "Marseille");

        assertNotNull(resultat);
        assertTrue(resultat.contains("Bizerte"), "La ville de départ doit apparaître");
        assertTrue(resultat.contains("Marseille"), "La ville d'arrivée doit apparaître");
        assertTrue(resultat.contains("Hannibal"), "Le câble sous-marin Hannibal doit être mentionné");
        assertTrue(resultat.contains("4 500"), "Le tarif mensuel doit être présent");
    }

    @Test
    @DisplayName("TMF621 - Doit retourner les informations de maintenance pour Bizerte")
    void testVerifierTicketsPanne() {
        String resultat = clickPortalTools.checkOutageTickets("Bizerte");

        assertNotNull(resultat);
        assertTrue(resultat.contains("Bizerte"));
        assertTrue(resultat.contains("Hannibal"));
    }

    @Test
    @DisplayName("TMF622 - Doit valider et provisionner une commande Click en 1 minute")
    void testPasserCommandeClick() {
        String resultat = clickPortalTools.placeClickOrder("Bizerte", "Marseille", 10000);

        assertNotNull(resultat);
        assertTrue(resultat.contains("TMF622"));
        assertTrue(resultat.contains("10000 Mbps"));
        assertTrue(resultat.contains("1 minute"));
    }

}
