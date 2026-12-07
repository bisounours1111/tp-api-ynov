package fr.ynov.catalogue.service;

import fr.ynov.catalogue.dto.ProduitRequest;
import fr.ynov.catalogue.dto.ProduitResponse;
import fr.ynov.catalogue.dto.StatistiquesResponse;
import fr.ynov.catalogue.model.Produit;
import fr.ynov.catalogue.repository.ProduitRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

@Service
public class ProduitService {

    @Autowired
    ProduitRepository repo;

    public List<ProduitResponse> chercher(String categorie, String motCle) {
        List<ProduitResponse> resultat = new ArrayList<>();
        for (Produit p : repo.findAll()) {
            boolean ok = true;
            if (categorie != null && !categorie.equals(p.getCategorie())) {
                ok = false;
            }
            if (motCle != null && !p.getNomProduit().toLowerCase().contains(motCle.toLowerCase())) {
                ok = false;
            }
            if (ok) {
                resultat.add(ProduitResponse.from(p));
            }
        }
        return resultat;
    }

    public ProduitResponse trouver(Long id) {
        return ProduitResponse.from(charger(id));
    }

    public ProduitResponse creer(ProduitRequest requete) {
        Produit p = new Produit();
        appliquer(p, requete);
        p.setDateCreation(LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH'h'mm")));
        return ProduitResponse.from(repo.save(p));
    }

    public ProduitResponse remplacer(Long id, ProduitRequest requete) {
        Produit p = charger(id);
        appliquer(p, requete);
        return ProduitResponse.from(repo.save(p));
    }

    public void supprimer(Long id) {
        if (!repo.existsById(id)) {
            throw introuvable();
        }
        repo.deleteById(id);
    }

    @Transactional
    public ProduitResponse sortirDuStock(Long id, int quantite) {
        Produit p = charger(id);
        if (quantite <= 0) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "La quantite doit etre positive");
        }
        if (quantite > p.getStock()) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "Stock insuffisant");
        }
        p.setStock(p.getStock() - quantite);
        return ProduitResponse.from(repo.save(p));
    }

    public StatistiquesResponse statistiques() {
        List<Produit> produits = repo.findAll();
        double valeurStock = 0;
        for (Produit p : produits) {
            valeurStock = valeurStock + p.getPrixAchat() * p.getStock();
        }
        return new StatistiquesResponse(produits.size(), valeurStock);
    }

    private Produit charger(Long id) {
        return repo.findById(id).orElseThrow(ProduitService::introuvable);
    }

    private static ResponseStatusException introuvable() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Produit introuvable");
    }

    private static void appliquer(Produit p, ProduitRequest requete) {
        p.setNomProduit(requete.nomProduit());
        p.setReference(requete.reference());
        p.setPrix_unitaire(requete.prixUnitaire());
        p.setPrixAchat(requete.prixAchat());
        p.setStock(requete.stock());
        p.setCategorie(requete.categorie());
        p.setStatutCode(requete.statutCode());
    }
}
