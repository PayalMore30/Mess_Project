package com.mess.Controller;

import com.mess.Entity.FoodItem;
import com.mess.Service.FoodService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/foods")
@CrossOrigin(origins = "*")
public class FoodController {

    private final FoodService foodService;

    // Constructor Injection
    public FoodController(FoodService foodService) {
        this.foodService = foodService;
    }


    // ==========================================
    // GET ALL FOOD ITEMS
    // URL: GET /api/foods
    // ==========================================

    @GetMapping
    public ResponseEntity<List<FoodItem>> getAllFoodItems() {

        List<FoodItem> foods = foodService.getAllFoodItems();

        return ResponseEntity.ok(foods);
    }


    // ==========================================
    // GET FOOD ITEM BY ID
    // URL: GET /api/foods/1
    // ==========================================

    @GetMapping("/{id}")
    public ResponseEntity<FoodItem> getFoodItemById(
            @PathVariable Long id) {

        FoodItem food = foodService.getFoodItemById(id);

        return ResponseEntity.ok(food);
    }


    // ==========================================
    // ADD NEW FOOD ITEM
    // URL: POST /api/foods
    // ==========================================

    @PostMapping
    public ResponseEntity<FoodItem> addFoodItem(
            @RequestBody FoodItem foodItem) {

        FoodItem savedFood =
                foodService.addFoodItem(foodItem);

        return new ResponseEntity<>(
                savedFood,
                HttpStatus.CREATED
        );
    }


    // ==========================================
    // UPDATE FOOD ITEM
    // URL: PUT /api/foods/1
    // ==========================================

    @PutMapping("/{id}")
    public ResponseEntity<FoodItem> updateFoodItem(
            @PathVariable Long id,
            @RequestBody FoodItem foodItem) {

        FoodItem updatedFood =
                foodService.updateFoodItem(id, foodItem);

        return ResponseEntity.ok(updatedFood);
    }


    // ==========================================
    // DELETE FOOD ITEM
    // URL: DELETE /api/foods/1
    // ==========================================

    @DeleteMapping("/{id}")
    public ResponseEntity<String> deleteFoodItem(
            @PathVariable Long id) {

        foodService.deleteFoodItem(id);

        return ResponseEntity.ok(
                "Food item deleted successfully"
        );
    }

}