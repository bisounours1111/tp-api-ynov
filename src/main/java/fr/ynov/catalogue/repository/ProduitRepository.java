package fr.ynov.catalogue.repository;

import fr.ynov.catalogue.model.Produit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProduitRepository extends JpaRepository<Produit, Long>, JpaSpecificationExecutor<Produit> {

    boolean existsByReference(String reference);

    boolean existsByReferenceAndIdNot(String reference, Long id);

    /**
     * Sortie de stock atomique : la verification et la mise a jour se font dans une seule requete,
     * donc deux sorties simultanees ne peuvent pas faire passer le stock sous zero.
     *
     * @return 1 si le stock a ete decremente, 0 si le produit est inconnu ou le stock insuffisant
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Produit p set p.stock = p.stock - :quantite, p.version = p.version + 1 "
            + "where p.id = :id and p.stock >= :quantite")
    int decrementerStock(@Param("id") Long id, @Param("quantite") int quantite);

    @Query("select count(p) from Produit p")
    long compter();

    @Query("select coalesce(sum(p.prixAchat * p.stock), 0) from Produit p")
    double valeurStockAuPrixAchat();
}
