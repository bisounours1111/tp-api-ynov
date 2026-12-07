package fr.ynov.catalogue.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import fr.ynov.catalogue.model.Produit;

/**
 * Representation publique d'un produit.
 * prixAchat (prix fournisseur) n'est volontairement pas expose.
 */
public record ProduitResponse(
        Long id,
        String nomProduit,
        String reference,
        @JsonProperty("prix_unitaire") double prixUnitaire,
        int stock,
        String categorie,
        String dateCreation,
        int statutCode
) {

    public static ProduitResponse from(Produit p) {
        return new ProduitResponse(
                p.getId(),
                p.getNomProduit(),
                p.getReference(),
                p.getPrix_unitaire(),
                p.getStock(),
                p.getCategorie(),
                p.getDateCreation(),
                p.getStatutCode()
        );
    }
}
