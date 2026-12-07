package fr.ynov.catalogue;

import fr.ynov.catalogue.repository.ProduitRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Corrections P1 de l'audit : securite et integrite des donnees.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SecuriteP1Test {

    static final String PRODUIT_JSON = """
            {"nomProduit":"Webcam","reference":"WEBCAM-06","prix_unitaire":39.9,"prixAchat":15.0,
             "stock":10,"categorie":"video","statutCode":1}
            """;

    @Autowired
    MockMvc mvc;

    @Autowired
    ProduitRepository repo;

    // B1, B2 : un GET ne modifie rien

    @Test
    @WithMockUser(roles = "ADMIN")
    void get_neSupprimeNiNeModifieRien() throws Exception {
        mvc.perform(get("/api/v1/produits/1")).andExpect(status().isOk());
        assertThat(repo.existsById(1L)).isTrue();
        assertThat(repo.findById(1L).orElseThrow().getStock()).isEqualTo(50);
    }

    @Test
    @WithMockUser(roles = "USER")
    void sortieDeStockViaGet_estRefusee() throws Exception {
        mvc.perform(get("/api/v1/produits/1/sorties-stock"))
                .andExpect(status().is4xxClientError());
        assertThat(repo.findById(1L).orElseThrow().getStock()).isEqualTo(50);
    }

    @Test
    @WithMockUser(roles = "USER")
    void sortieDeStock_quantiteNegative_renvoie400() throws Exception {
        mvc.perform(post("/api/v1/produits/1/sorties-stock")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"quantite\":-10}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(roles = "USER")
    void sortieDeStock_auDelaDuStock_estRefusee() throws Exception {
        mvc.perform(post("/api/v1/produits/1/sorties-stock")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"quantite\":51}"))
                .andExpect(status().isUnprocessableEntity());
    }

    // D1 : mass assignment et fuite de prixAchat

    @Test
    @WithMockUser(roles = "ADMIN")
    void creation_avecIdExistant_nEcrasePasLeProduit() throws Exception {
        String corps = PRODUIT_JSON.replace("{", "{\"id\":1,\"dateCreation\":\"01/01/1970 00h00\",");
        mvc.perform(post("/api/v1/produits").contentType(MediaType.APPLICATION_JSON).content(corps))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", not(1)))
                .andExpect(jsonPath("$.dateCreation", not("01/01/1970 00h00")));
        assertThat(repo.findById(1L).orElseThrow().getNomProduit()).isEqualTo("Clavier mecanique");
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void remplacement_neChangeNiLIdNiLaDateDeCreation() throws Exception {
        String corps = PRODUIT_JSON.replace("{", "{\"id\":2,\"dateCreation\":\"01/01/1970 00h00\",");
        mvc.perform(put("/api/v1/produits/1").header("If-Match", "\"0\"").contentType(MediaType.APPLICATION_JSON).content(corps))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(1)))
                .andExpect(jsonPath("$.dateCreation", is("01/09/2026 09h00")));
        assertThat(repo.findById(2L).orElseThrow().getNomProduit()).isEqualTo("Souris sans fil");
    }

    @Test
    void lecture_nExposePasLePrixAchat() throws Exception {
        mvc.perform(get("/api/v1/produits"))
                .andExpect(jsonPath("$.content[0].prixAchat").doesNotExist())
                .andExpect(jsonPath("$.content[0].prix_unitaire").exists());
        mvc.perform(get("/api/v1/produits/1"))
                .andExpect(jsonPath("$.prixAchat").doesNotExist());
    }

    // E2 : pas de stack trace ni de nom de classe interne

    @Test
    void erreur_sansDetailInterne() throws Exception {
        mvc.perform(get("/api/v1/produits/999"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.trace").doesNotExist())
                .andExpect(jsonPath("$.exception").doesNotExist())
                .andExpect(content().string(not(containsString("java."))));
    }

    // F1 : plus de fuite de configuration

    @Test
    @WithMockUser(roles = "ADMIN")
    void statistiques_nExposentPasLaConfiguration() throws Exception {
        mvc.perform(get("/api/v1/produits/statistiques"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.configuration").doesNotExist())
                .andExpect(content().string(not(containsString("jdbc:"))));
    }

    // F2 : authentification et roles

    @Test
    void anonyme_nePeutPasCreer() throws Exception {
        mvc.perform(post("/api/v1/produits").contentType(MediaType.APPLICATION_JSON).content(PRODUIT_JSON))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void anonyme_neVoitPasLesStatistiques() throws Exception {
        mvc.perform(get("/api/v1/produits/statistiques")).andExpect(status().isUnauthorized());
    }

    @Test
    void anonyme_neSortPasDeStock() throws Exception {
        mvc.perform(post("/api/v1/produits/1/sorties-stock")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"quantite\":1}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(roles = "USER")
    void user_nePeutPasSupprimer() throws Exception {
        mvc.perform(delete("/api/v1/produits/1")).andExpect(status().isForbidden());
        assertThat(repo.existsById(1L)).isTrue();
    }

    @Test
    @WithMockUser(roles = "USER")
    void user_nePeutPasModifier() throws Exception {
        mvc.perform(put("/api/v1/produits/1").contentType(MediaType.APPLICATION_JSON).content(PRODUIT_JSON))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "USER")
    void user_neVoitPasLesStatistiques() throws Exception {
        mvc.perform(get("/api/v1/produits/statistiques")).andExpect(status().isForbidden());
    }

    @Test
    void routeInconnue_estRefuseeParDefaut() throws Exception {
        mvc.perform(get("/api/inconnue")).andExpect(status().isUnauthorized());
    }
}
