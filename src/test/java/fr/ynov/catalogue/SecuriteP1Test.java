package fr.ynov.catalogue;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;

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
class SecuriteP1Test extends ApiTestBase {

    // B1, B2 : un GET ne modifie rien

    @Test
    @WithMockUser(roles = "ADMIN")
    void get_neSupprimeNiNeModifieRien() throws Exception {
        mvc.perform(get(uri("CLAVIER-01"))).andExpect(status().isOk());
        assertThat(repo.existsById(id("CLAVIER-01"))).isTrue();
        assertThat(stock("CLAVIER-01")).isEqualTo(50);
    }

    @Test
    @WithMockUser(roles = "USER")
    void sortieDeStockViaGet_estRefusee() throws Exception {
        mvc.perform(get(uri("CLAVIER-01") + "/sorties-stock"))
                .andExpect(status().is4xxClientError());
        assertThat(stock("CLAVIER-01")).isEqualTo(50);
    }

    @Test
    @WithMockUser(roles = "USER")
    void sortieDeStock_quantiteNegative_renvoie400() throws Exception {
        mvc.perform(post(uri("CLAVIER-01") + "/sorties-stock")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"quantite\":-10}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(roles = "USER")
    void sortieDeStock_auDelaDuStock_estRefusee() throws Exception {
        mvc.perform(post(uri("CLAVIER-01") + "/sorties-stock")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"quantite\":51}"))
                .andExpect(status().isUnprocessableEntity());
    }

    // D1 : mass assignment et fuite de prixAchat

    @Test
    @WithMockUser(roles = "ADMIN")
    void creation_avecIdExistant_nEcrasePasLeProduit() throws Exception {
        String idClavier = id("CLAVIER-01").toString();
        String corps = PRODUIT_JSON.replace("{",
                "{\"id\":\"" + idClavier + "\",\"dateCreation\":\"1970-01-01T00:00:00Z\",");
        mvc.perform(post("/api/v1/produits").contentType(MediaType.APPLICATION_JSON).content(corps))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", not(idClavier)))
                .andExpect(jsonPath("$.dateCreation", not("1970-01-01T00:00:00Z")));
        assertThat(repo.findByReference("CLAVIER-01").orElseThrow().getNomProduit()).isEqualTo("Clavier mecanique");
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void remplacement_neChangeNiLIdNiLaDateDeCreation() throws Exception {
        String idClavier = id("CLAVIER-01").toString();
        String corps = PRODUIT_JSON.replace("{",
                "{\"id\":\"" + id("SOURIS-02") + "\",\"dateCreation\":\"1970-01-01T00:00:00Z\",");
        mvc.perform(put(uri("CLAVIER-01")).header("If-Match", "\"0\"")
                        .contentType(MediaType.APPLICATION_JSON).content(corps))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(idClavier)))
                .andExpect(jsonPath("$.dateCreation", is("2026-09-01T07:00:00Z")));
        assertThat(repo.findByReference("SOURIS-02").orElseThrow().getNomProduit()).isEqualTo("Souris sans fil");
    }

    @Test
    void lecture_nExposePasLePrixAchat() throws Exception {
        mvc.perform(get("/api/v1/produits"))
                .andExpect(jsonPath("$.content[0].prixAchat").doesNotExist())
                .andExpect(jsonPath("$.content[0].prixUnitaire").exists());
        mvc.perform(get(uri("CLAVIER-01")))
                .andExpect(jsonPath("$.prixAchat").doesNotExist());
    }

    // E2 : pas de stack trace ni de nom de classe interne

    @Test
    void erreur_sansDetailInterne() throws Exception {
        mvc.perform(get(INCONNU))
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
        mvc.perform(post(uri("CLAVIER-01") + "/sorties-stock")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"quantite\":1}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(roles = "USER")
    void user_nePeutPasSupprimer() throws Exception {
        mvc.perform(delete(uri("CLAVIER-01"))).andExpect(status().isForbidden());
        assertThat(repo.existsById(id("CLAVIER-01"))).isTrue();
    }

    @Test
    @WithMockUser(roles = "USER")
    void user_nePeutPasModifier() throws Exception {
        mvc.perform(put(uri("CLAVIER-01")).contentType(MediaType.APPLICATION_JSON).content(PRODUIT_JSON))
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
