package fr.ynov.catalogue.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import fr.ynov.catalogue.model.Produit;

/**
 * Representation publique d'un produit.
 * prixAchat (prix fournisseur) n'est volontairement pas expose.
 * La version n'est pas dans le corps : elle est exposee dans l'en-tete ETag.
 */
public record ProduitResponse(
        Long id,
        String nomProduit,
        String reference,
        @JsonProperty("prix_unitaire") double prixUnitaire,
        int stock,
        String categorie,
        String dateCreation,
        int statutCode,
        @JsonIgnore Long version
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
                p.getStatutCode(),
                p.getVersion()
        );
    }

    /** Valeur de l'en-tete ETag, derivee de la version JPA. */
    public String etag() {
        return "\"" + version + "\"";
    }
}
