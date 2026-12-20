package com.mess.Controller;

import com.mess.Entity.FoodReview;
import com.mess.Entity.MealOrder;
import com.mess.Entity.MealOrderItem;
import com.mess.Repository.FoodReviewRepository;
import com.mess.Repository.MealOrderRepository;

import java.security.Principal;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class FeedbackController {

    private final MealOrderRepository mealOrderRepository;
    private final FoodReviewRepository foodReviewRepository;

    public FeedbackController(
            MealOrderRepository mealOrderRepository,
            FoodReviewRepository foodReviewRepository) {
        this.mealOrderRepository = mealOrderRepository;
        this.foodReviewRepository = foodReviewRepository;
    }

    @PostMapping("/feedback/submit")
    public String submitFeedback(
            Principal principal,
            @RequestParam Long orderId,
            @RequestParam Long foodId,
            @RequestParam Integer rating,
            @RequestParam(required = false, defaultValue = "")
            String comment,
            RedirectAttributes redirectAttributes) {

        if (principal == null) {
            return "redirect:/login";
        }

        if (rating == null || rating < 1 || rating > 5) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    "Please select a rating from 1 to 5.");
            return "redirect:/profile";
        }

        if (comment.length() > 1000) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    "Feedback must be 1000 characters or fewer.");
            return "redirect:/profile";
        }

        MealOrder order = mealOrderRepository
                .findByIdAndUsername(
                        orderId, principal.getName())
                .orElse(null);

        if (order == null) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    "Order not found.");
            return "redirect:/profile";
        }

        boolean foodBelongsToOrder = order.getItems()
                .stream()
                .map(MealOrderItem::getFoodId)
                .anyMatch(id -> id != null && id.equals(foodId));

        if (!foodBelongsToOrder) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    "This food item does not belong to your order.");
            return "redirect:/profile";
        }

        FoodReview review = new FoodReview();
        review.setFoodId(foodId);
        review.setCustomerUsername(principal.getName());
        review.setRating(rating);
        review.setComment(comment.trim());

        foodReviewRepository.save(review);

        redirectAttributes.addFlashAttribute(
                "successMessage",
                "Thank you! Your food feedback has been submitted.");

        return "redirect:/profile";
    }
}