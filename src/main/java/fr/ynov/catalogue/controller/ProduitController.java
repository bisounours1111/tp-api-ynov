package fr.ynov.catalogue.controller;

import fr.ynov.catalogue.dto.ProduitRequest;
import fr.ynov.catalogue.dto.ProduitResponse;
import fr.ynov.catalogue.dto.SortieStockRequest;
import fr.ynov.catalogue.dto.StatistiquesResponse;
import fr.ynov.catalogue.service.ProduitService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.CacheControl;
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
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/produits")
@Tag(name = "Produits", description = "Catalogue de produits")
public class ProduitController {

    /** Seuls les champs publics sont triables : trier sur prixAchat revelerait un champ cache. */
    private static final Set<String> CHAMPS_TRIABLES =
            Set.of("nomProduit", "reference", "prixUnitaire", "stock", "categorie", "dateCreation");

    private final ProduitService service;

    public ProduitController(ProduitService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Lister et rechercher les produits",
            description = "Liste paginee (20 par defaut, 100 au maximum). Tri possible sur : "
                    + "nomProduit, reference, prixUnitaire, stock, categorie, dateCreation.")
    @ApiResponse(responseCode = "200", description = "Page de produits")
    @ApiResponse(responseCode = "400", description = "Critere de tri inconnu", content = @Content)
    public Page<ProduitResponse> lister(
            @Parameter(description = "Categorie exacte") @RequestParam(required = false) String categorie,
            @Parameter(description = "Mot contenu dans le nom, insensible a la casse")
            @RequestParam(name = "q", required = false) String motCle,
            @PageableDefault(size = 20, sort = "reference", direction = Sort.Direction.ASC) Pageable pageable) {
        for (Sort.Order ordre : pageable.getSort()) {
            if (!CHAMPS_TRIABLES.contains(ordre.getProperty())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Critere de tri inconnu : " + ordre.getProperty());
            }
        }
        return service.chercher(categorie, motCle, pageable);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Lire un produit",
            description = "Renvoie l'ETag du produit. Avec If-None-Match egal a cet ETag, repond 304 sans corps.")
    @ApiResponse(responseCode = "200", description = "Produit trouve",
            headers = @Header(name = "ETag", description = "Version du produit"))
    @ApiResponse(responseCode = "304", description = "Produit inchange depuis l'ETag fourni", content = @Content)
    @ApiResponse(responseCode = "404", description = "Produit introuvable", content = @Content)
    public ResponseEntity<ProduitResponse> trouver(
            @PathVariable UUID id,
            @RequestHeader(name = HttpHeaders.IF_NONE_MATCH, required = false) String ifNoneMatch) {
        ProduitResponse produit = service.trouver(id);
        if (produit.etag().equals(ifNoneMatch)) {
            return ResponseEntity.status(HttpStatus.NOT_MODIFIED)
                    .eTag(produit.etag()).cacheControl(CacheControl.noCache()).build();
        }
        return ResponseEntity.ok().eTag(produit.etag()).cacheControl(CacheControl.noCache()).body(produit);
    }

    @PostMapping
    @SecurityRequirement(name = "basicAuth")
    @Operation(summary = "Creer un produit (ADMIN)")
    @ApiResponse(responseCode = "201", description = "Produit cree",
            headers = @Header(name = "Location", description = "URI du produit cree"))
    @ApiResponse(responseCode = "400", description = "Donnees invalides", content = @Content)
    @ApiResponse(responseCode = "409", description = "Reference deja utilisee", content = @Content)
    public ResponseEntity<ProduitResponse> creer(@Valid @RequestBody ProduitRequest requete) {
        ProduitResponse cree = service.creer(requete);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(cree.id()).toUri();
        return ResponseEntity.created(location).eTag(cree.etag()).body(cree);
    }

    @PutMapping("/{id}")
    @SecurityRequirement(name = "basicAuth")
    @Operation(summary = "Remplacer un produit (ADMIN)",
            description = "Exige If-Match avec l'ETag obtenu par GET, pour ne pas ecraser une modification concurrente.")
    @ApiResponse(responseCode = "200", description = "Produit remplace")
    @ApiResponse(responseCode = "404", description = "Produit introuvable", content = @Content)
    @ApiResponse(responseCode = "409", description = "Reference deja utilisee", content = @Content)
    @ApiResponse(responseCode = "412", description = "ETag perime : le produit a change", content = @Content)
    @ApiResponse(responseCode = "428", description = "En-tete If-Match manquant", content = @Content)
    public ResponseEntity<ProduitResponse> remplacer(
            @PathVariable UUID id,
            @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @Valid @RequestBody ProduitRequest requete) {
        ProduitResponse modifie = service.remplacer(id, ifMatch, requete);
        return ResponseEntity.ok().eTag(modifie.etag()).body(modifie);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @SecurityRequirement(name = "basicAuth")
    @Operation(summary = "Supprimer un produit (ADMIN)")
    @ApiResponse(responseCode = "204", description = "Produit supprime")
    @ApiResponse(responseCode = "404", description = "Produit introuvable", content = @Content)
    public void supprimer(@PathVariable UUID id) {
        service.supprimer(id);
    }

    @PostMapping("/{id}/sorties-stock")
    @SecurityRequirement(name = "basicAuth")
    @Operation(summary = "Sortir une quantite du stock (USER ou ADMIN)",
            description = "Operation atomique. Un produit en vente dont le stock tombe a zero passe EPUISE.")
    @ApiResponse(responseCode = "200", description = "Stock mis a jour")
    @ApiResponse(responseCode = "400", description = "Quantite absente ou negative", content = @Content)
    @ApiResponse(responseCode = "404", description = "Produit introuvable", content = @Content)
    @ApiResponse(responseCode = "422", description = "Stock insuffisant", content = @Content)
    public ResponseEntity<ProduitResponse> sortirDuStock(@PathVariable UUID id,
                                                         @Valid @RequestBody SortieStockRequest requete) {
        ProduitResponse produit = service.sortirDuStock(id, requete.quantite());
        return ResponseEntity.ok().eTag(produit.etag()).body(produit);
    }

    @GetMapping("/statistiques")
    @SecurityRequirement(name = "basicAuth")
    @Operation(summary = "Statistiques du catalogue (ADMIN)")
    public StatistiquesResponse statistiques() {
        return service.statistiques();
    }
}
