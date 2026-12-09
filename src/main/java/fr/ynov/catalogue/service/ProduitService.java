package fr.ynov.catalogue.service;

import fr.ynov.catalogue.dto.ProduitRequest;
import fr.ynov.catalogue.dto.ProduitResponse;
import fr.ynov.catalogue.dto.StatistiquesResponse;
import fr.ynov.catalogue.model.Produit;
import fr.ynov.catalogue.model.StatutProduit;
import fr.ynov.catalogue.repository.ProduitRepository;
import fr.ynov.catalogue.repository.ProduitSpecifications;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

@Service
public class ProduitService {

    private final ProduitRepository repo;

    public ProduitService(ProduitRepository repo) {
        this.repo = repo;
    }

    @Transactional(readOnly = true)
    public Page<ProduitResponse> chercher(String categorie, String motCle, Pageable pageable) {
        return repo.findAll(ProduitSpecifications.filtrer(categorie, motCle), pageable).map(ProduitResponse::from);
    }

    @Transactional(readOnly = true)
    public ProduitResponse trouver(UUID id) {
        return ProduitResponse.from(charger(id));
    }

    @Transactional
    public ProduitResponse creer(ProduitRequest requete) {
        if (repo.existsByReference(requete.reference())) {
            throw referenceDejaUtilisee();
        }
        Produit p = new Produit();
        appliquer(p, requete);
        p.setDateCreation(Instant.now().truncatedTo(ChronoUnit.SECONDS));
        return ProduitResponse.from(repo.saveAndFlush(p));
    }

    /**
     * Remplace un produit si sa version courante correspond a celle attendue par le client (If-Match).
     */
    @Transactional
    public ProduitResponse remplacer(UUID id, String ifMatch, ProduitRequest requete) {
        Produit p = charger(id);
        if (ifMatch == null) {
            throw new ResponseStatusException(HttpStatus.PRECONDITION_REQUIRED,
                    "En-tete If-Match obligatoire : renvoyer l'ETag obtenu par GET");
        }
        if (!versionCorrespond(ifMatch, p.getVersion())) {
            throw new ResponseStatusException(HttpStatus.PRECONDITION_FAILED,
                    "Le produit a ete modifie depuis votre lecture");
        }
        if (repo.existsByReferenceAndIdNot(requete.reference(), id)) {
            throw referenceDejaUtilisee();
        }
        appliquer(p, requete);
        return ProduitResponse.from(repo.saveAndFlush(p));
    }

    @Transactional
    public void supprimer(UUID id) {
        if (!repo.existsById(id)) {
            throw introuvable();
        }
        repo.deleteById(id);
    }

    @Transactional
    public ProduitResponse sortirDuStock(UUID id, int quantite) {
        if (repo.decrementerStock(id, quantite, StatutProduit.EN_VENTE, StatutProduit.EPUISE) == 0) {
            if (!repo.existsById(id)) {
                throw introuvable();
            }
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "Stock insuffisant");
        }
        return ProduitResponse.from(charger(id));
    }

    @Transactional(readOnly = true)
    public StatistiquesResponse statistiques() {
        return new StatistiquesResponse((int) repo.compter(), repo.valeurStockAuPrixAchat());
    }

    private Produit charger(UUID id) {
        return repo.findById(id).orElseThrow(ProduitService::introuvable);
    }

    /** Accepte "*", "3", "\"3\"" et "W/\"3\"". */
    private static boolean versionCorrespond(String ifMatch, Long version) {
        String valeur = ifMatch.trim();
        if (valeur.equals("*")) {
            return true;
        }
        if (valeur.startsWith("W/")) {
            valeur = valeur.substring(2);
        }
        valeur = valeur.replace("\"", "");
        return valeur.equals(String.valueOf(version));
    }

    private static ResponseStatusException introuvable() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Produit introuvable");
    }

    private static ResponseStatusException referenceDejaUtilisee() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "Cette reference est deja utilisee");
    }

    private static void appliquer(Produit p, ProduitRequest requete) {
        p.setNomProduit(requete.nomProduit());
        p.setReference(requete.reference());
        p.setPrixUnitaire(requete.prixUnitaire());
        p.setPrixAchat(requete.prixAchat());
        p.setStock(requete.stock());
        p.setCategorie(requete.categorie());
        p.setStatut(StatutProduit.effectif(requete.statut(), requete.stock()));
    }
}
