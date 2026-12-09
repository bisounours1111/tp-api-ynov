package fr.ynov.catalogue;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Corrections P4 de l'audit : identifiants, tri, cache conditionnel, nommage, enum, dates, OpenAPI.
 */
class QualiteP4Test extends ApiTestBase {

    // F3 : identifiants non devinables

    @Test
    void identifiants_sontDesUuid() throws Exception {
        mvc.perform(get("/api/v1/produits"))
                .andExpect(jsonPath("$.content[0].id",
                        matchesPattern("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")));
    }

    @Test
    void anciensIdentifiantsSequentiels_renvoient400() throws Exception {
        mvc.perform(get("/api/v1/produits/1")).andExpect(status().isBadRequest());
    }

    // G3 : tri sur les champs publics uniquement

    @Test
    void tri_surUnChampPublic() throws Exception {
        mvc.perform(get("/api/v1/produits").param("sort", "stock,desc"))
                .andExpect(jsonPath("$.content[0].reference", is("SOURIS-02")));
        mvc.perform(get("/api/v1/produits").param("sort", "prixUnitaire,asc"))
                .andExpect(jsonPath("$.content[0].reference", is("SOURIS-02")));
    }

    @Test
    void tri_surUnChampCache_renvoie400() throws Exception {
        mvc.perform(get("/api/v1/produits").param("sort", "prixAchat,desc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("prixAchat")));
    }

    @Test
    void tri_surUnChampInconnu_renvoie400() throws Exception {
        mvc.perform(get("/api/v1/produits").param("sort", "inexistant"))
                .andExpect(status().isBadRequest());
    }

    // H2 : cache conditionnel

    @Test
    void lecture_avecETagAJour_renvoie304() throws Exception {
        mvc.perform(get(uri("CLAVIER-01")).header("If-None-Match", "\"0\""))
                .andExpect(status().isNotModified())
                .andExpect(header().string("ETag", "\"0\""))
                .andExpect(content().string(""));
    }

    @Test
    void lecture_avecETagPerime_renvoie200() throws Exception {
        mvc.perform(get(uri("CLAVIER-01")).header("If-None-Match", "\"7\""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reference", is("CLAVIER-01")));
    }

    @Test
    void lecture_autoriseLaRevalidation() throws Exception {
        mvc.perform(get(uri("CLAVIER-01")))
                .andExpect(header().string("Cache-Control", "no-cache"));
    }

    // J1 : nommage JSON homogene (camelCase)

    @Test
    void json_enCamelCase() throws Exception {
        mvc.perform(get(uri("CLAVIER-01")))
                .andExpect(jsonPath("$.prixUnitaire", is(49.9)))
                .andExpect(jsonPath("$.prix_unitaire").doesNotExist());
    }

    // J2 : statut en enum, synchronise avec le stock

    @Test
    void statut_enTexte() throws Exception {
        mvc.perform(get(uri("CLAVIER-01"))).andExpect(jsonPath("$.statut", is("EN_VENTE")));
        mvc.perform(get(uri("CASQUE-05"))).andExpect(jsonPath("$.statut", is("RETIRE")));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void statut_inconnu_renvoie400() throws Exception {
        String corps = PRODUIT_JSON.replace("EN_VENTE", "EN_PROMO");
        mvc.perform(post("/api/v1/produits").contentType(MediaType.APPLICATION_JSON).content(corps))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(roles = "USER")
    void statut_passeEpuiseQuandLeStockTombeAZero() throws Exception {
        mvc.perform(post(uri("ECRAN-04") + "/sorties-stock")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"quantite\":3}"))
                .andExpect(jsonPath("$.statut", is("EN_VENTE")));
        mvc.perform(post(uri("ECRAN-04") + "/sorties-stock")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"quantite\":1}"))
                .andExpect(jsonPath("$.stock", is(0)))
                .andExpect(jsonPath("$.statut", is("EPUISE")));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void statut_creationAvecStockNul_estEpuise() throws Exception {
        String corps = PRODUIT_JSON.replace("\"stock\":10", "\"stock\":0");
        mvc.perform(post("/api/v1/produits").contentType(MediaType.APPLICATION_JSON).content(corps))
                .andExpect(jsonPath("$.statut", is("EPUISE")));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void statut_reapprovisionnement_repasseEnVente() throws Exception {
        String corps = PRODUIT_JSON.replace("\"statut\":\"EN_VENTE\"", "\"statut\":\"EPUISE\"");
        mvc.perform(put(uri("CLAVIER-01")).header("If-Match", "\"0\"")
                        .contentType(MediaType.APPLICATION_JSON).content(corps))
                .andExpect(jsonPath("$.statut", is("EN_VENTE")));
    }

    @Test
    @WithMockUser(roles = "USER")
    void statut_retireResteRetire() throws Exception {
        mvc.perform(post(uri("CASQUE-05") + "/sorties-stock")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"quantite\":30}"))
                .andExpect(jsonPath("$.stock", is(0)))
                .andExpect(jsonPath("$.statut", is("RETIRE")));
    }

    // J3 : dates ISO 8601 en UTC

    @Test
    void date_auFormatIso8601() throws Exception {
        mvc.perform(get(uri("CLAVIER-01")))
                .andExpect(jsonPath("$.dateCreation", is("2026-09-01T07:00:00Z")));
    }

    @Test
    void tri_parDateDeCreation() throws Exception {
        mvc.perform(get("/api/v1/produits").param("sort", "dateCreation,desc"))
                .andExpect(jsonPath("$.content[0].reference", is("CASQUE-05")));
    }

    // I2 : contrat OpenAPI

    @Test
    void contratOpenApi_estPublic() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title", is("Catalogue API")))
                .andExpect(jsonPath("$.paths['/api/v1/produits/{id}'].put.responses['412']").exists())
                .andExpect(jsonPath("$.components.securitySchemes.basicAuth.scheme", is("basic")));
    }

    @Test
    void contratOpenApi_nExposePasLePrixAchatEnSortie() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.components.schemas.ProduitResponse.properties.prixAchat").doesNotExist())
                .andExpect(jsonPath("$.components.schemas.ProduitResponse.properties.version").doesNotExist());
    }
}
