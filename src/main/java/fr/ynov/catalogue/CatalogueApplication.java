package fr.ynov.catalogue;

import fr.ynov.catalogue.model.Produit;
import fr.ynov.catalogue.repository.ProduitRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

import java.time.Instant;

import static fr.ynov.catalogue.model.StatutProduit.EN_VENTE;
import static fr.ynov.catalogue.model.StatutProduit.RETIRE;

@SpringBootApplication
public class CatalogueApplication {

    public static void main(String[] args) {
        SpringApplication.run(CatalogueApplication.class, args);
    }

    /** Quelques produits au demarrage. */
    @Bean
    CommandLineRunner donneesDeDepart(ProduitRepository repository) {
        return args -> {
            repository.save(new Produit("Clavier mecanique", "CLAVIER-01", 49.90, 21.50, 50, "peripheriques",
                    Instant.parse("2026-09-01T07:00:00Z"), EN_VENTE));
            repository.save(new Produit("Souris sans fil", "SOURIS-02", 19.90, 7.80, 200, "peripheriques",
                    Instant.parse("2026-09-01T07:05:00Z"), EN_VENTE));
            repository.save(new Produit("Ecran 27 pouces", "ECRAN-03", 189.00, 120.00, 12, "ecrans",
                    Instant.parse("2026-09-02T12:30:00Z"), EN_VENTE));
            repository.save(new Produit("Ecran 34 pouces incurve", "ECRAN-04", 399.00, 260.00, 4, "ecrans",
                    Instant.parse("2026-09-02T12:45:00Z"), EN_VENTE));
            repository.save(new Produit("Casque audio", "CASQUE-05", 59.00, 24.00, 30, "audio",
                    Instant.parse("2026-09-03T09:10:00Z"), RETIRE));
        };
    }
}
