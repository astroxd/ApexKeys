package com.apexkeys.repository;

import com.apexkeys.entity.Cart;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.query.Param;

public interface CartRepository extends CrudRepository<Cart, Long> {

    // Carrello attivo dell'utente (con items già caricati per evitare
    // LazyInitializationException)
    @EntityGraph(attributePaths = "items")
    Optional<Cart> findByUserIdAndIsCheckedOutFalse(Long userId);

    // Verifica rapida se esiste già un carrello attivo
    boolean existsByUserIdAndIsCheckedOutFalse(Long userId);

    // Storico ordini (checked out) ordinato dal più recente
    @Query("""
            SELECT DISTINCT c
            FROM Cart c
            LEFT JOIN FETCH c.items
            WHERE c.userId = :userId
              AND c.isCheckedOut = true
            ORDER BY c.checkedOutAt DESC NULLS LAST, c.createdAt DESC
            """)
    List<Cart> findCheckedOutHistoryWithItems(@Param("userId") Long userId);

    // Singolo ordine storico verificando anche l'appartenenza all'utente
    @EntityGraph(attributePaths = "items")
    Optional<Cart> findByIdAndUserIdAndIsCheckedOutTrue(Long id, Long userId);
}
