package fr.ynov.catalogue.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * Donnees acceptees en entree pour creer ou remplacer un produit.
 * Pas d'id ni de dateCreation : ils sont fixes par le serveur (protection contre le mass assignment).
 */
public record ProduitRequest(
        @NotBlank @Size(max = 100) String nomProduit,
        @NotBlank @Size(max = 50) String reference,
        @JsonProperty("prix_unitaire") @NotNull @Positive Double prixUnitaire,
        @NotNull @PositiveOrZero Double prixAchat,
        @NotNull @PositiveOrZero Integer stock,
        @NotBlank @Size(max = 50) String categorie,
        @NotNull @Min(1) @Max(3) Integer statutCode
) {
}
