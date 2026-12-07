package fr.ynov.catalogue;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Corrections P3 de l'audit : validation, Problem Details, pagination, concurrence.
 */
class RobustesseP3Test extends ApiTestBase {

    // D2 : validation des entrees

    @Test
    @WithMockUser(roles = "ADMIN")
    void creation_invalide_renvoie400AvecLesChamps() throws Exception {
        String corps = """
                {"nomProduit":"","reference":"X-1","prixUnitaire":-5,"prixAchat":1,
                 "stock":-1,"categorie":"video"}
                """;
        mvc.perform(post("/api/v1/produits").contentType(MediaType.APPLICATION_JSON).content(corps))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.erreurs", hasSize(4)))
                .andExpect(jsonPath("$.erreurs[*].champ", hasItem("nomProduit")))
                .andExpect(jsonPath("$.erreurs[*].champ", hasItem("prixUnitaire")))
                .andExpect(jsonPath("$.erreurs[*].champ", hasItem("stock")))
                .andExpect(jsonPath("$.erreurs[*].champ", hasItem("statut")));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void creation_champManquant_renvoie400() throws Exception {
        mvc.perform(post("/api/v1/produits").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nomProduit\":\"Webcam\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void creation_referenceEnDouble_renvoie409() throws Exception {
        String corps = PRODUIT_JSON.replace("WEBCAM-06", "CLAVIER-01");
        mvc.perform(post("/api/v1/produits").contentType(MediaType.APPLICATION_JSON).content(corps))
                .andExpect(status().isConflict());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void remplacement_referenceDUnAutreProduit_renvoie409() throws Exception {
        String corps = PRODUIT_JSON.replace("WEBCAM-06", "SOURIS-02");
        mvc.perform(put(uri("CLAVIER-01")).header("If-Match", "\"0\"")
                        .contentType(MediaType.APPLICATION_JSON).content(corps))
                .andExpect(status().isConflict());
    }

    @Test
    @WithMockUser(roles = "USER")
    void sortieDeStock_sansQuantite_renvoie400() throws Exception {
        mvc.perform(post(uri("CLAVIER-01") + "/sorties-stock").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    // E1 : Problem Details

    @Test
    void erreur_auFormatProblemDetails() throws Exception {
        mvc.perform(get(INCONNU))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title", is("Not Found")))
                .andExpect(jsonPath("$.status", is(404)))
                .andExpect(jsonPath("$.detail", is("Produit introuvable")))
                .andExpect(jsonPath("$.instance", is(INCONNU)));
    }

    // G1 : pagination bornee

    @Test
    void liste_estPaginee() throws Exception {
        // Tri par defaut sur la reference : CASQUE-05, CLAVIER-01, ECRAN-03, ECRAN-04, SOURIS-02
        mvc.perform(get("/api/v1/produits").param("size", "2").param("page", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].reference", is("ECRAN-03")))
                .andExpect(jsonPath("$.page.size", is(2)))
                .andExpect(jsonPath("$.page.number", is(1)))
                .andExpect(jsonPath("$.page.totalElements", is(5)))
                .andExpect(jsonPath("$.page.totalPages", is(3)));
    }

    @Test
    void liste_tailleParDefautDe20() throws Exception {
        mvc.perform(get("/api/v1/produits")).andExpect(jsonPath("$.page.size", is(20)));
    }

    @Test
    void liste_tailleBorneeA100() throws Exception {
        mvc.perform(get("/api/v1/produits").param("size", "100000"))
                .andExpect(jsonPath("$.page.size", is(100)));
    }

    // G2 : filtrage en base

    @Test
    void recherche_combineCategorieEtMotCle() throws Exception {
        mvc.perform(get("/api/v1/produits").param("categorie", "ecrans").param("q", "incurve"))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].reference", is("ECRAN-04")));
    }

    @Test
    void recherche_lesJokersSqlSontEchappes() throws Exception {
        mvc.perform(get("/api/v1/produits").param("q", "%"))
                .andExpect(jsonPath("$.content", hasSize(0)));
    }

    // H1 : verrou optimiste avec ETag / If-Match

    @Test
    void lecture_renvoieUnETag() throws Exception {
        mvc.perform(get(uri("CLAVIER-01")))
                .andExpect(header().string("ETag", "\"0\""));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void remplacement_sansIfMatch_renvoie428() throws Exception {
        mvc.perform(put(uri("CLAVIER-01")).contentType(MediaType.APPLICATION_JSON).content(PRODUIT_JSON))
                .andExpect(status().isPreconditionRequired());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void remplacement_avecETagPerime_renvoie412() throws Exception {
        String clavier = uri("CLAVIER-01");
        mvc.perform(put(clavier).header("If-Match", "\"0\"")
                        .contentType(MediaType.APPLICATION_JSON).content(PRODUIT_JSON))
                .andExpect(status().isOk())
                .andExpect(header().string("ETag", "\"1\""));
        // Un second client qui a lu la version 0 ne peut plus ecraser la modification
        mvc.perform(put(clavier).header("If-Match", "\"0\"")
                        .contentType(MediaType.APPLICATION_JSON).content(PRODUIT_JSON))
                .andExpect(status().isPreconditionFailed());
    }

    @Test
    @WithMockUser(roles = "USER")
    void sortieDeStock_incrementeLaVersion() throws Exception {
        mvc.perform(post(uri("CLAVIER-01") + "/sorties-stock")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"quantite\":1}"))
                .andExpect(status().isOk())
                .andExpect(header().string("ETag", "\"1\""));
    }

    @Test
    @WithMockUser(roles = "USER")
    void sortieDeStock_jusquAZero_puisRefusee() throws Exception {
        mvc.perform(post(uri("ECRAN-04") + "/sorties-stock")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"quantite\":4}"))
                .andExpect(jsonPath("$.stock", is(0)));
        mvc.perform(post(uri("ECRAN-04") + "/sorties-stock")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"quantite\":1}"))
                .andExpect(status().isUnprocessableEntity());
        assertThat(stock("ECRAN-04")).isZero();
    }
}
