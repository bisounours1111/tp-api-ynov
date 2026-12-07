package fr.ynov.catalogue.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import fr.ynov.catalogue.model.Produit;
import fr.ynov.catalogue.model.StatutProduit;

import java.time.Instant;
import java.util.UUID;

/**
 * Representation publique d'un produit.
 * prixAchat (prix fournisseur) n'est volontairement pas expose.
 * La version n'est pas dans le corps : elle est exposee dans l'en-tete ETag.
 */
public record ProduitResponse(
        UUID id,
        String nomProduit,
        String reference,
        double prixUnitaire,
        int stock,
        String categorie,
        Instant dateCreation,
        StatutProduit statut,
        @JsonIgnore Long version
) {

    public static ProduitResponse from(Produit p) {
        return new ProduitResponse(
                p.getId(),
                p.getNomProduit(),
                p.getReference(),
                p.getPrixUnitaire(),
                p.getStock(),
                p.getCategorie(),
                p.getDateCreation(),
                p.getStatut(),
                p.getVersion()
        );
    }

    /** Valeur de l'en-tete ETag, derivee de la version JPA. */
    public String etag() {
        return "\"" + version + "\"";
    }
}
