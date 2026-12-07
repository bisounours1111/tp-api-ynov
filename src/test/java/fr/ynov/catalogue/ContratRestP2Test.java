package fr.ynov.catalogue;

import fr.ynov.catalogue.repository.ProduitRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import static fr.ynov.catalogue.SecuriteP1Test.PRODUIT_JSON;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Corrections P2 de l'audit : contrat REST (ressources, verbes, codes, versioning).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ContratRestP2Test {

    @Autowired
    MockMvc mvc;

    @Autowired
    ProduitRepository repo;

    // A1, A2, I1 : ressource au pluriel, id dans le chemin, version dans l'URI

    @Test
    void lister_renvoieTousLesProduits() throws Exception {
        mvc.perform(get("/api/v1/produits"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(5)));
    }

    @Test
    void trouver_parIdDansLeChemin() throws Exception {
        mvc.perform(get("/api/v1/produits/3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reference", is("ECRAN-03")));
    }

    @Test
    void anciennesRoutes_nExistentPlus() throws Exception {
        mvc.perform(get("/api/getAllProduits")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/getProduitById").param("id", "1")).andExpect(status().isUnauthorized());
    }

    // B4 : la recherche est un GET avec des filtres en query params

    @Test
    void recherche_parCategorie() throws Exception {
        mvc.perform(get("/api/v1/produits").param("categorie", "ecrans"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[*].categorie", everyItem(is("ecrans"))));
    }

    @Test
    void recherche_parMotCle() throws Exception {
        mvc.perform(get("/api/v1/produits").param("q", "SOURIS"))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].reference", is("SOURIS-02")));
    }

    // C2 : creation en 201 + Location

    @Test
    @WithMockUser(roles = "ADMIN")
    void creation_renvoie201EtLocation() throws Exception {
        MvcResult resultat = mvc.perform(post("/api/v1/produits")
                        .contentType(MediaType.APPLICATION_JSON).content(PRODUIT_JSON))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.reference", is("WEBCAM-06")))
                .andReturn();
        String location = resultat.getResponse().getHeader("Location");
        assertThat(location).matches(".*/api/v1/produits/\\d+$");
        mvc.perform(get(location)).andExpect(status().isOk())
                .andExpect(jsonPath("$.reference", is("WEBCAM-06")));
    }

    // B3 : modification en PUT, 404 sans creation si la ressource n'existe pas

    @Test
    @WithMockUser(roles = "ADMIN")
    void remplacement_enPut() throws Exception {
        mvc.perform(put("/api/v1/produits/1").header("If-Match", "\"0\"").contentType(MediaType.APPLICATION_JSON).content(PRODUIT_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nomProduit", is("Webcam")));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void remplacement_produitInconnu_renvoie404SansCreer() throws Exception {
        long avant = repo.count();
        mvc.perform(put("/api/v1/produits/999").contentType(MediaType.APPLICATION_JSON).content(PRODUIT_JSON))
                .andExpect(status().isNotFound());
        assertThat(repo.count()).isEqualTo(avant);
    }

    // C3 : suppression en 204, 404 si inconnu

    @Test
    @WithMockUser(roles = "ADMIN")
    void suppression_renvoie204() throws Exception {
        mvc.perform(delete("/api/v1/produits/1")).andExpect(status().isNoContent());
        assertThat(repo.existsById(1L)).isFalse();
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void suppression_produitInconnu_renvoie404() throws Exception {
        mvc.perform(delete("/api/v1/produits/999")).andExpect(status().isNotFound());
    }

    // A4, C4, C5 : action metier en sous-ressource, 404 et 422

    @Test
    @WithMockUser(roles = "USER")
    void sortieDeStock_enSousRessource() throws Exception {
        mvc.perform(post("/api/v1/produits/1/sorties-stock")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"quantite\":5}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stock", is(45)));
    }

    @Test
    @WithMockUser(roles = "USER")
    void sortieDeStock_produitInconnu_renvoie404() throws Exception {
        mvc.perform(post("/api/v1/produits/999/sorties-stock")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"quantite\":1}"))
                .andExpect(status().isNotFound());
    }

    // C1 : erreurs avec le bon code, pas de 200

    @Test
    void produitInconnu_renvoie404() throws Exception {
        mvc.perform(get("/api/v1/produits/999")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)));
    }

    @Test
    void idInvalide_renvoie400() throws Exception {
        mvc.perform(get("/api/v1/produits/abc")).andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void jsonMalForme_renvoie400() throws Exception {
        mvc.perform(post("/api/v1/produits").contentType(MediaType.APPLICATION_JSON).content("{pas du json"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void mauvaisContentType_renvoie415() throws Exception {
        mvc.perform(post("/api/v1/produits").contentType(MediaType.TEXT_PLAIN).content("x"))
                .andExpect(status().isUnsupportedMediaType());
    }

    // A5 : statistiques en ressource nommee

    @Test
    @WithMockUser(roles = "ADMIN")
    void statistiques() throws Exception {
        mvc.perform(get("/api/v1/produits/statistiques"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombreProduits", is(5)));
    }
}
