package fr.ynov.catalogue.controller;

import fr.ynov.catalogue.dto.ProduitRequest;
import fr.ynov.catalogue.dto.ProduitResponse;
import fr.ynov.catalogue.dto.SortieStockRequest;
import fr.ynov.catalogue.dto.StatistiquesResponse;
import fr.ynov.catalogue.service.ProduitService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

@RestController
@RequestMapping("/api/v1/produits")
public class ProduitController {

    @Autowired
    ProduitService service;

    /** Liste paginee : ?page=0&size=20&sort=nomProduit,asc. La taille est bornee a 100. */
    @GetMapping
    public Page<ProduitResponse> lister(@RequestParam(required = false) String categorie,
                                        @RequestParam(name = "q", required = false) String motCle,
                                        @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.ASC)
                                        Pageable pageable) {
        return service.chercher(categorie, motCle, pageable);
    }

    @GetMapping("/{id}")
    public ResponseEntity<ProduitResponse> trouver(@PathVariable Long id) {
        ProduitResponse produit = service.trouver(id);
        return ResponseEntity.ok().eTag(produit.etag()).body(produit);
    }

    @PostMapping
    public ResponseEntity<ProduitResponse> creer(@Valid @RequestBody ProduitRequest requete) {
        ProduitResponse cree = service.creer(requete);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(cree.id()).toUri();
        return ResponseEntity.created(location).eTag(cree.etag()).body(cree);
    }

    /** Remplacement complet. Exige If-Match avec l'ETag lu par GET (sinon 428, 412 si perime). */
    @PutMapping("/{id}")
    public ResponseEntity<ProduitResponse> remplacer(@PathVariable Long id,
                                                     @RequestHeader(name = HttpHeaders.IF_MATCH, required = false)
                                                     String ifMatch,
                                                     @Valid @RequestBody ProduitRequest requete) {
        ProduitResponse modifie = service.remplacer(id, ifMatch, requete);
        return ResponseEntity.ok().eTag(modifie.etag()).body(modifie);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimer(@PathVariable Long id) {
        service.supprimer(id);
    }

    @PostMapping("/{id}/sorties-stock")
    public ResponseEntity<ProduitResponse> sortirDuStock(@PathVariable Long id,
                                                         @Valid @RequestBody SortieStockRequest requete) {
        ProduitResponse produit = service.sortirDuStock(id, requete.quantite());
        return ResponseEntity.ok().eTag(produit.etag()).body(produit);
    }

    @GetMapping("/statistiques")
    public StatistiquesResponse statistiques() {
        return service.statistiques();
    }
}
