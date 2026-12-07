package fr.ynov.catalogue.service;

import fr.ynov.catalogue.dto.ProduitRequest;
import fr.ynov.catalogue.dto.ProduitResponse;
import fr.ynov.catalogue.dto.ProduitUpdateRequest;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class ProduitService {

    @Autowired
    ProduitRepository repo;

    public List<ProduitResponse> tous() {
        return repo.findAll().stream().map(ProduitResponse::from).toList();
    }

    public ProduitResponse trouver(Long id) {
        return ProduitResponse.from(charger(id));
    }

    public Map<String, Object> creer(ProduitRequest requete) {
        Produit p = new Produit();
        appliquer(p, requete.nomProduit(), requete.reference(), requete.prixUnitaire(), requete.prixAchat(),
                requete.stock(), requete.categorie(), requete.statutCode());
        p.setDateCreation(LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH'h'mm")));
        repo.save(p);
        Map<String, Object> resultat = new HashMap<>();
        resultat.put("status", "ok");
        resultat.put("message", "Produit cree");
        resultat.put("data", ProduitResponse.from(p));
        return resultat;
    }

    public ProduitResponse modifier(ProduitUpdateRequest requete) {
        if (requete.id() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "L'id du produit est obligatoire");
        }
        Produit p = charger(requete.id());
        appliquer(p, requete.nomProduit(), requete.reference(), requete.prixUnitaire(), requete.prixAchat(),
                requete.stock(), requete.categorie(), requete.statutCode());
        return ProduitResponse.from(repo.save(p));
    }

    @Transactional
    public int decrementerStock(Long id, int qte) {
        Produit p = charger(id);
        if (qte <= 0) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "La quantite doit etre positive");
        }
        if (qte > p.getStock()) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "Stock insuffisant");
        }
        p.setStock(p.getStock() - qte);
        repo.save(p);
        return p.getStock();
    }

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

    private Produit charger(Long id) {
        return repo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Produit introuvable"));
    }

    private static void appliquer(Produit p, String nomProduit, String reference, double prixUnitaire,
                                  double prixAchat, int stock, String categorie, int statutCode) {
        p.setNomProduit(nomProduit);
        p.setReference(reference);
        p.setPrix_unitaire(prixUnitaire);
        p.setPrixAchat(prixAchat);
        p.setStock(stock);
        p.setCategorie(categorie);
        p.setStatutCode(statutCode);
    }
}
