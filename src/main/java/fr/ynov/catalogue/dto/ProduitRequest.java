package fr.ynov.catalogue.dto;

import fr.ynov.catalogue.model.StatutProduit;
import io.swagger.v3.oas.annotations.media.Schema;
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
        @NotBlank @Size(max = 100) @Schema(example = "Webcam HD") String nomProduit,
        @NotBlank @Size(max = 50) @Schema(example = "WEBCAM-06") String reference,
        @NotNull @Positive @Schema(example = "39.90") Double prixUnitaire,
        @NotNull @PositiveOrZero @Schema(description = "Prix fournisseur, jamais renvoye par l'API", example = "15.00")
        Double prixAchat,
        @NotNull @PositiveOrZero @Schema(example = "10") Integer stock,
        @NotBlank @Size(max = 50) @Schema(example = "video") String categorie,
        @NotNull @Schema(description = "EN_VENTE ou RETIRE. EN_VENTE devient EPUISE si le stock est nul.")
        StatutProduit statut
) {
}
