
package com.mess.Controller;

import com.mess.Entity.CartItem;
import com.mess.Entity.FoodItem;
import com.mess.Repository.CartRepository;
import com.mess.Repository.FoodRepository;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/cart")
public class CartApiController {

    private final CartRepository cartRepository;
    private final FoodRepository foodRepository;

    public CartApiController(
            CartRepository cartRepository,
            FoodRepository foodRepository) {
        this.cartRepository = cartRepository;
        this.foodRepository = foodRepository;
    }

    @GetMapping
    public ResponseEntity<?> getCart(
            Authentication authentication) {

        if (!isLoggedIn(authentication)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("message", "Please log in."));
        }

        return ResponseEntity.ok(
                cartRepository.findByUsername(
                        authentication.getName()));
    }

    @PostMapping("/add")
    public ResponseEntity<?> addToCart(
            @RequestBody Map<String, Object> request,
            Authentication authentication) {

        if (!isLoggedIn(authentication)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("message", "Please log in."));
        }

        try {
            Long foodId = Long.valueOf(
                    request.get("foodId").toString());

            int quantity = request.containsKey("quantity")
                    ? Integer.parseInt(
                            request.get("quantity").toString())
                    : 1;

            if (quantity < 1) {
                return ResponseEntity.badRequest()
                        .body(Map.of("message",
                                "Quantity must be at least 1."));
            }

            FoodItem food = foodRepository.findById(foodId)
                    .orElse(null);

            if (food == null || !food.isAvailable()) {
                return ResponseEntity.badRequest()
                        .body(Map.of("message",
                                "Food item is unavailable."));
            }

            String username = authentication.getName();

            CartItem item = cartRepository
                    .findByUsernameAndFoodId(username, foodId)
                    .orElseGet(CartItem::new);

            item.setUsername(username);
            item.setFoodId(food.getId());
            item.setName(food.getName());
            item.setPrice(food.getPrice());
            item.setImageUrl(food.getImageUrl());
            item.setQuantity(item.getId() == null
                    ? quantity
                    : item.getQuantity() + quantity);

            return ResponseEntity.ok(
                    cartRepository.save(item));

        } catch (RuntimeException exception) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message",
                            "Invalid food item or quantity."));
        }
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> updateQuantity(
            @PathVariable Long id,
            @RequestBody Map<String, Integer> request,
            Authentication authentication) {

        if (!isLoggedIn(authentication)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("message", "Please log in."));
        }

        Integer quantity = request.get("quantity");

        if (quantity == null || quantity < 1) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message",
                            "Quantity must be at least 1."));
        }

        CartItem item = cartRepository
                .findByIdAndUsername(
                        id, authentication.getName())
                .orElse(null);

        if (item == null) {
            return ResponseEntity.notFound().build();
        }

        item.setQuantity(quantity);
        return ResponseEntity.ok(cartRepository.save(item));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> removeItem(
            @PathVariable Long id,
            Authentication authentication) {

        if (!isLoggedIn(authentication)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .build();
        }

        CartItem item = cartRepository
                .findByIdAndUsername(
                        id, authentication.getName())
                .orElse(null);

        if (item == null) {
            return ResponseEntity.notFound().build();
        }

        cartRepository.delete(item);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping
    public ResponseEntity<?> clearCart(
            Authentication authentication) {

        if (!isLoggedIn(authentication)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .build();
        }

        cartRepository.deleteByUsername(
                authentication.getName());

        return ResponseEntity.noContent().build();
    }

    private boolean isLoggedIn(
            Authentication authentication) {
        return authentication != null
                && authentication.isAuthenticated()
                && !(authentication instanceof
                    org.springframework.security.authentication
                    .AnonymousAuthenticationToken);
    }
}
