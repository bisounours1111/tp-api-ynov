package fr.ynov.catalogue.dto;

/**
 * Statistiques du catalogue, reservees aux administrateurs.
 */
public record StatistiquesResponse(int nombreProduits, double valeurStockAuPrixAchat) {
}
