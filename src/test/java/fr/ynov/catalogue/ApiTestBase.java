package fr.ynov.catalogue;

import fr.ynov.catalogue.repository.ProduitRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Base commune des tests d'API. Chaque test tourne dans une transaction annulee a la fin,
 * sur les 5 produits de depart (CLAVIER-01, SOURIS-02, ECRAN-03, ECRAN-04, CASQUE-05).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
abstract class ApiTestBase {

    static final String PRODUIT_JSON = """
            {"nomProduit":"Webcam","reference":"WEBCAM-06","prixUnitaire":39.9,"prixAchat":15.0,
             "stock":10,"categorie":"video","statut":"EN_VENTE"}
            """;

    static final String INCONNU = "/api/v1/produits/00000000-0000-0000-0000-000000000000";

    @Autowired
    MockMvc mvc;

    @Autowired
    ProduitRepository repo;

    /** Identifiant (UUID) d'un produit de depart, retrouve par sa reference. */
    UUID id(String reference) {
        return repo.findByReference(reference).orElseThrow().getId();
    }

    /** URI d'un produit de depart. */
    String uri(String reference) {
        return "/api/v1/produits/" + id(reference);
    }

    int stock(String reference) {
        return repo.findByReference(reference).orElseThrow().getStock();
    }
}
