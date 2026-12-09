package fr.ynov.catalogue.model;

/**
 * Statut commercial d'un produit.
 * EN_VENTE et EPUISE sont deduits du stock ; RETIRE est un choix explicite qui prime sur le stock.
 */
public enum StatutProduit {
    EN_VENTE,
    EPUISE,
    RETIRE;

    /** Statut effectif : un produit non retire est epuise si son stock est nul, en vente sinon. */
    public static StatutProduit effectif(StatutProduit demande, int stock) {
        if (demande == RETIRE) {
            return RETIRE;
        }
        return stock == 0 ? EPUISE : EN_VENTE;
    }
}
