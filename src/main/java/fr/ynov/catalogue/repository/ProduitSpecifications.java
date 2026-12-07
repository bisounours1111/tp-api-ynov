package fr.ynov.catalogue.repository;

import fr.ynov.catalogue.model.Produit;
import org.springframework.data.jpa.domain.Specification;

/**
 * Filtres de recherche executes en base, et non plus en memoire.
 */
public final class ProduitSpecifications {

    private ProduitSpecifications() {
    }

    public static Specification<Produit> filtrer(String categorie, String motCle) {
        return (root, query, cb) -> {
            var conditions = cb.conjunction();
            if (categorie != null && !categorie.isBlank()) {
                conditions = cb.and(conditions, cb.equal(root.get("categorie"), categorie));
            }
            if (motCle != null && !motCle.isBlank()) {
                String motif = "%" + echapper(motCle.toLowerCase()) + "%";
                conditions = cb.and(conditions, cb.like(cb.lower(root.get("nomProduit")), motif, '\\'));
            }
            return conditions;
        };
    }

    /** Les caracteres % et _ saisis par le client sont cherches tels quels, pas comme jokers. */
    private static String echapper(String texte) {
        return texte.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
