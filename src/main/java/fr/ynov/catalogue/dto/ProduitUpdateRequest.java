package fr.ynov.catalogue.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Donnees acceptees en entree pour modifier un produit existant.
 * L'id designe le produit cible ; dateCreation n'est pas modifiable.
 */
public record ProduitUpdateRequest(
        Long id,
        String nomProduit,
        String reference,
        @JsonProperty("prix_unitaire") double prixUnitaire,
        double prixAchat,
        int stock,
        String categorie,
        int statutCode
) {
}
