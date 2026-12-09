package fr.ynov.catalogue.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.UUID;

@Entity
public class Produit {

    /** Identifiant non devinable (protection contre l'enumeration, OWASP API1). */
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    /** Verrou optimiste : incremente a chaque modification, expose en ETag. */
    @Version
    private Long version;

    private String nomProduit;
    @Column(unique = true, nullable = false)
    private String reference;
    private double prixUnitaire;
    private double prixAchat;
    private int stock;
    private String categorie;
    private Instant dateCreation;
    @Enumerated(EnumType.STRING)
    private StatutProduit statut;

    public Produit() {
    }

    public Produit(String nomProduit, String reference, double prixUnitaire, double prixAchat, int stock,
                   String categorie, Instant dateCreation, StatutProduit statut) {
        this.nomProduit = nomProduit;
        this.reference = reference;
        this.prixUnitaire = prixUnitaire;
        this.prixAchat = prixAchat;
        this.stock = stock;
        this.categorie = categorie;
        this.dateCreation = dateCreation;
        this.statut = StatutProduit.effectif(statut, stock);
    }

    public UUID getId() {
        return id;
    }

    public Long getVersion() {
        return version;
    }

    public String getNomProduit() {
        return nomProduit;
    }

    public void setNomProduit(String nomProduit) {
        this.nomProduit = nomProduit;
    }

    public String getReference() {
        return reference;
    }

    public void setReference(String reference) {
        this.reference = reference;
    }

    public double getPrixUnitaire() {
        return prixUnitaire;
    }

    public void setPrixUnitaire(double prixUnitaire) {
        this.prixUnitaire = prixUnitaire;
    }

    public double getPrixAchat() {
        return prixAchat;
    }

    public void setPrixAchat(double prixAchat) {
        this.prixAchat = prixAchat;
    }

    public int getStock() {
        return stock;
    }

    public void setStock(int stock) {
        this.stock = stock;
    }

    public String getCategorie() {
        return categorie;
    }

    public void setCategorie(String categorie) {
        this.categorie = categorie;
    }

    public Instant getDateCreation() {
        return dateCreation;
    }

    public void setDateCreation(Instant dateCreation) {
        this.dateCreation = dateCreation;
    }

    public StatutProduit getStatut() {
        return statut;
    }

    public void setStatut(StatutProduit statut) {
        this.statut = statut;
    }
}
