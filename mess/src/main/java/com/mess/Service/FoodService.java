package com.mess.Service;

import com.mess.Entity.FoodItem;

import java.util.List;

public interface FoodService {

    // Get all food items
    List<FoodItem> getAllFoodItems();

    // Get food item by ID
    FoodItem getFoodItemById(Long id);

    // Add new food item
    FoodItem addFoodItem(FoodItem foodItem);

    // Update existing food item
    FoodItem updateFoodItem(Long id, FoodItem foodItem);

    // Delete food item
    void deleteFoodItem(Long id);
}