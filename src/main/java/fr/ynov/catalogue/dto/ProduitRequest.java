package fr.ynov.catalogue.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Donnees acceptees en entree pour creer un produit.
 * Pas d'id ni de dateCreation : ils sont fixes par le serveur (protection contre le mass assignment).
 */
public record ProduitRequest(
        String nomProduit,
        String reference,
        @JsonProperty("prix_unitaire") double prixUnitaire,
        double prixAchat,
        int stock,
        String categorie,
        int statutCode
) {
}
