
package com.mess.Repository;

import com.mess.Entity.CartItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

public interface CartRepository
        extends JpaRepository<CartItem, Long> {

    List<CartItem> findByUsername(String username);

    Optional<CartItem> findByUsernameAndFoodId(
            String username, Long foodId);

    Optional<CartItem> findByIdAndUsername(
            Long id, String username);

    @Transactional
    void deleteByUsername(String username);
}
