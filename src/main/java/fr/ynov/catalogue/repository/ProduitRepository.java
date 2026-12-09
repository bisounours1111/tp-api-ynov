package fr.ynov.catalogue.repository;

import fr.ynov.catalogue.model.Produit;
import fr.ynov.catalogue.model.StatutProduit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface ProduitRepository extends JpaRepository<Produit, UUID>, JpaSpecificationExecutor<Produit> {

    Optional<Produit> findByReference(String reference);

    boolean existsByReference(String reference);

    boolean existsByReferenceAndIdNot(String reference, UUID id);

    /**
     * Sortie de stock atomique : la verification et la mise a jour se font dans une seule requete,
     * donc deux sorties simultanees ne peuvent pas faire passer le stock sous zero.
     * Un produit en vente dont le stock tombe a zero passe EPUISE (les expressions du SET lisent
     * les valeurs d'avant la mise a jour, d'ou la comparaison p.stock = :quantite).
     *
     * @return 1 si le stock a ete decremente, 0 si le produit est inconnu ou le stock insuffisant
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Produit p set p.stock = p.stock - :quantite, p.version = p.version + 1, "
            + "p.statut = case when p.stock = :quantite and p.statut = :enVente then :epuise else p.statut end "
            + "where p.id = :id and p.stock >= :quantite")
    int decrementerStock(@Param("id") UUID id, @Param("quantite") int quantite,
                         @Param("enVente") StatutProduit enVente, @Param("epuise") StatutProduit epuise);

    @Query("select count(p) from Produit p")
    long compter();

    @Query("select coalesce(sum(p.prixAchat * p.stock), 0) from Produit p")
    double valeurStockAuPrixAchat();
}
