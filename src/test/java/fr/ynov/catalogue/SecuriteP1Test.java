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
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SecuriteP1Test {

    private static final String PRODUIT_JSON = """
            {"nomProduit":"Webcam","reference":"WEBCAM-06","prix_unitaire":39.9,"prixAchat":15.0,
             "stock":10,"categorie":"video","statutCode":1}
            """;

    @Autowired
    MockMvc mvc;

    @Autowired
    ProduitRepository repo;

    // B1 : une suppression ne passe plus par GET

    @Test
    @WithMockUser(roles = "ADMIN")
    void suppressionViaGet_estRefusee() throws Exception {
        mvc.perform(get("/api/deleteProduit").param("id", "1"))
                .andExpect(status().isMethodNotAllowed());
        assertThat(repo.existsById(1L)).isTrue();
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void suppressionViaDelete_parAdmin_fonctionne() throws Exception {
        mvc.perform(delete("/api/deleteProduit").param("id", "1"))
                .andExpect(status().isOk());
        assertThat(repo.existsById(1L)).isFalse();
    }

    // B2 : une sortie de stock ne passe plus par GET et respecte le stock

    @Test
    @WithMockUser(roles = "USER")
    void decrementerStockViaGet_estRefuse() throws Exception {
        mvc.perform(get("/api/Produit/decrementerStock").param("id", "1").param("qte", "1"))
                .andExpect(status().isMethodNotAllowed());
        assertThat(repo.findById(1L).orElseThrow().getStock()).isEqualTo(50);
    }

    @Test
    @WithMockUser(roles = "USER")
    void decrementerStock_parUser_fonctionne() throws Exception {
        mvc.perform(post("/api/Produit/decrementerStock").param("id", "1").param("qte", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stock_restant", is(45)));
    }

    @Test
    @WithMockUser(roles = "USER")
    void decrementerStock_quantiteNegative_estRefusee() throws Exception {
        mvc.perform(post("/api/Produit/decrementerStock").param("id", "1").param("qte", "-10"))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    @WithMockUser(roles = "USER")
    void decrementerStock_auDelaDuStock_estRefuse() throws Exception {
        mvc.perform(post("/api/Produit/decrementerStock").param("id", "1").param("qte", "51"))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    @WithMockUser(roles = "USER")
    void decrementerStock_produitInconnu_renvoie404() throws Exception {
        mvc.perform(post("/api/Produit/decrementerStock").param("id", "999").param("qte", "1"))
                .andExpect(status().isNotFound());
    }

    // D1 : mass assignment et fuite de prixAchat

    @Test
    @WithMockUser(roles = "ADMIN")
    void creation_avecIdExistant_nEcrasePasLeProduit() throws Exception {
        String corps = PRODUIT_JSON.replace("{", "{\"id\":1,\"dateCreation\":\"01/01/1970 00h00\",");
        mvc.perform(post("/api/createProduit").contentType(MediaType.APPLICATION_JSON).content(corps))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id", not(1)))
                .andExpect(jsonPath("$.data.dateCreation", not("01/01/1970 00h00")));
        assertThat(repo.findById(1L).orElseThrow().getNomProduit()).isEqualTo("Clavier mecanique");
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void modification_produitInconnu_renvoie404_sansCreer() throws Exception {
        long avant = repo.count();
        String corps = PRODUIT_JSON.replace("{", "{\"id\":999,");
        mvc.perform(post("/api/updateProduit").contentType(MediaType.APPLICATION_JSON).content(corps))
                .andExpect(status().isNotFound());
        assertThat(repo.count()).isEqualTo(avant);
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void modification_neChangePasLaDateDeCreation() throws Exception {
        String corps = PRODUIT_JSON.replace("{", "{\"id\":1,\"dateCreation\":\"01/01/1970 00h00\",");
        mvc.perform(post("/api/updateProduit").contentType(MediaType.APPLICATION_JSON).content(corps))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dateCreation", is("01/09/2026 09h00")));
    }

    @Test
    void lecture_nExposePasLePrixAchat() throws Exception {
        mvc.perform(get("/api/getAllProduits"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].prixAchat").doesNotExist())
                .andExpect(jsonPath("$[0].prix_unitaire").exists());
        mvc.perform(get("/api/getProduitById").param("id", "1"))
                .andExpect(jsonPath("$.prixAchat").doesNotExist());
    }

    // E2 : pas de stack trace ni de nom de classe interne

    @Test
    void produitInconnu_renvoie404_sansDetailInterne() throws Exception {
        mvc.perform(get("/api/getProduitById").param("id", "999"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.trace").doesNotExist())
                .andExpect(jsonPath("$.exception").doesNotExist())
                .andExpect(content().string(not(containsString("java."))));
    }

    // F1 : plus de fuite de configuration

    @Test
    @WithMockUser(roles = "ADMIN")
    void tout_nExposePlusLaConfiguration() throws Exception {
        mvc.perform(get("/api/tout"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.configuration").doesNotExist())
                .andExpect(content().string(not(containsString("jdbc:"))))
                .andExpect(jsonPath("$.produits[0].prixAchat").doesNotExist());
    }

    // F2 : authentification et roles

    @Test
    void anonyme_nePeutPasCreer() throws Exception {
        mvc.perform(post("/api/createProduit").contentType(MediaType.APPLICATION_JSON).content(PRODUIT_JSON))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void anonyme_neVoitPasLesStatistiques() throws Exception {
        mvc.perform(get("/api/tout")).andExpect(status().isUnauthorized());
    }

    @Test
    void anonyme_neDecrementePasLeStock() throws Exception {
        mvc.perform(post("/api/Produit/decrementerStock").param("id", "1").param("qte", "1"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(roles = "USER")
    void user_nePeutPasSupprimer() throws Exception {
        mvc.perform(delete("/api/deleteProduit").param("id", "1"))
                .andExpect(status().isForbidden());
        assertThat(repo.existsById(1L)).isTrue();
    }

    @Test
    @WithMockUser(roles = "USER")
    void user_nePeutPasModifier() throws Exception {
        String corps = PRODUIT_JSON.replace("{", "{\"id\":1,");
        mvc.perform(post("/api/updateProduit").contentType(MediaType.APPLICATION_JSON).content(corps))
                .andExpect(status().isForbidden());
    }

    @Test
    void routeInconnue_estRefuseeParDefaut() throws Exception {
        mvc.perform(get("/api/inconnue")).andExpect(status().isUnauthorized());
    }
}
