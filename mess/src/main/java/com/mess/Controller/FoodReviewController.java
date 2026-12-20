package com.mess.Controller;
import com.mess.Entity.User;
import com.mess.Repository.UserRepository;

import com.mess.DTO.FoodReviewRequest;
import com.mess.Entity.FoodItem;
import com.mess.Entity.FoodReview;
import com.mess.Repository.FoodRepository;
import com.mess.Repository.FoodReviewRepository;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/reviews")
public class FoodReviewController {

    private final FoodReviewRepository reviewRepository;
    private final FoodRepository foodRepository;
    private final UserRepository userRepository;

    public FoodReviewController(
            FoodReviewRepository reviewRepository,
            FoodRepository foodRepository,
            UserRepository userRepository) {

        this.reviewRepository = reviewRepository;
        this.foodRepository = foodRepository;
        this.userRepository = userRepository;
    }

    @GetMapping("/latest")
    public ResponseEntity<?> getLatestReviews() {

        var reviews = reviewRepository.findTop10ByOrderByCreatedAtDesc();

        var result = reviews.stream().map(review -> {

            Map<String, Object> data = new LinkedHashMap<>();

            User customer = userRepository
                    .findByEmail(review.getCustomerUsername())
                    .orElse(null);

            String customerName = customer != null
                    ? customer.getFullName()
                    : review.getCustomerUsername();

            data.put("id", review.getId());
            data.put("customerName", customerName);
            data.put("rating", review.getRating());
            data.put("comment", review.getComment());
            data.put("createdAt", review.getCreatedAt());

            return data;

        }).toList();

        return ResponseEntity.ok(result);
    }
    @GetMapping("/food/{foodId}")
    public ResponseEntity<?> getFoodReviews(
            @PathVariable Long foodId) {

        if (!foodRepository.existsById(foodId)) {
            return ResponseEntity.notFound().build();
        }

        Map<String, Object> result = new LinkedHashMap<>();

        result.put("averageRating",
                reviewRepository.findAverageRatingByFoodId(foodId));

        result.put("reviewCount",
                reviewRepository.countByFoodId(foodId));

        result.put("reviews",
                reviewRepository.findByFoodIdOrderByCreatedAtDesc(foodId));

        return ResponseEntity.ok(result);
    }

    @PostMapping
    public ResponseEntity<?> submitReview(
            @Valid @RequestBody FoodReviewRequest request,
            Authentication authentication) {

        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {

            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of(
                            "message",
                            "Please log in before submitting a review."));
        }

        FoodItem food = foodRepository.findById(request.getFoodId())
                .orElse(null);

        if (food == null) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", "Food item not found."));
        }

        FoodReview review = new FoodReview();
        review.setFoodId(food.getId());
        review.setCustomerUsername(authentication.getName());
        review.setRating(request.getRating());
        review.setComment(
                request.getComment() == null
                        ? ""
                        : request.getComment().trim());

        FoodReview saved = reviewRepository.save(review);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(Map.of(
                        "message", "Review saved successfully.",
                        "reviewId", saved.getId()));
    }
}