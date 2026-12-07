package fr.ynov.catalogue.controller;

import fr.ynov.catalogue.dto.ProduitRequest;
import fr.ynov.catalogue.dto.ProduitResponse;
import fr.ynov.catalogue.dto.ProduitUpdateRequest;
import fr.ynov.catalogue.model.Produit;
import fr.ynov.catalogue.repository.ProduitRepository;
import fr.ynov.catalogue.service.ProduitService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
public class ProduitController {

    @Autowired
    ProduitService service;

    @Autowired
    ProduitRepository repo;

    @GetMapping("/api/getAllProduits")
    public List<ProduitResponse> getAllProduits() {
        return service.tous();
    }

    @GetMapping("/api/getProduitById")
    public ProduitResponse getProduitById(@RequestParam Long id) {
        return service.trouver(id);
    }

    @PostMapping("/api/createProduit")
    public Map<String, Object> createProduit(@RequestBody ProduitRequest produit) {
        return service.creer(produit);
    }

    @PostMapping("/api/updateProduit")
    public ResponseEntity<ProduitResponse> updateProduit(@RequestBody ProduitUpdateRequest produit) {
        return ResponseEntity.ok(service.modifier(produit));
    }

    @DeleteMapping("/api/deleteProduit")
    public String deleteProduit(@RequestParam Long id) {
        repo.deleteById(id);
        return "Produit supprime";
    }

    @PostMapping("/api/searchProduits")
    public List<ProduitResponse> searchProduits(@RequestBody Map<String, String> criteres) {
        return service.chercher(criteres.get("categorie"), criteres.get("motCle"));
    }

    @PostMapping("/api/Produit/decrementerStock")
    public Map<String, Object> decrementerStock(@RequestParam Long id, @RequestParam int qte) {
        Map<String, Object> resultat = new HashMap<>();
        resultat.put("status", "ok");
        resultat.put("stock_restant", service.decrementerStock(id, qte));
        return resultat;
    }

    @GetMapping("/api/tout")
    public Map<String, Object> tout() {
        List<Produit> produits = repo.findAll();
        double valeurStock = 0;
        for (Produit p : produits) {
            valeurStock = valeurStock + p.getPrixAchat() * p.getStock();
        }
        Map<String, Object> statistiques = new HashMap<>();
        statistiques.put("nombreProduits", produits.size());
        statistiques.put("valeurStockAuPrixAchat", valeurStock);
        Map<String, Object> resultat = new HashMap<>();
        resultat.put("produits", produits.stream().map(ProduitResponse::from).toList());
        resultat.put("statistiques", statistiques);
        return resultat;
    }
}
