package fr.ynov.catalogue.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * Corps d'une sortie de stock : la quantite a retirer.
 */
public record SortieStockRequest(@NotNull @Positive Integer quantite) {
}
