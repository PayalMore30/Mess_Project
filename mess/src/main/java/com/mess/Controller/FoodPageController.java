package com.mess.Controller;

import com.mess.Entity.FoodItem;
import com.mess.Service.FoodService;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.List;
import java.util.stream.Collectors;

@Controller
public class FoodPageController {

    private final FoodService foodService;

    public FoodPageController(FoodService foodService) {
        this.foodService = foodService;
    }

    @GetMapping("/food/{id}")
    public String foodDetails(
            @PathVariable Long id,
            Model model) {

        // Get selected food from MySQL
        FoodItem food = foodService.getFoodItemById(id);

        // Get all food items from MySQL
        List<FoodItem> allFoods = foodService.getAllFoodItems();

        // Get related foods from same category
        List<FoodItem> relatedFoods = allFoods.stream()
                .filter(item -> item.getCategory() != null
                        && item.getCategory().equalsIgnoreCase(food.getCategory()))
                .filter(item -> !item.getId().equals(food.getId()))
                .filter(FoodItem::isAvailable)
                .limit(4)
                .collect(Collectors.toList());

        model.addAttribute("food", food);
        model.addAttribute("relatedFoods", relatedFoods);

        return "food-details";
    }
}