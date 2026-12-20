package com.mess.Service;

import com.mess.Entity.FoodItem;
import com.mess.Repository.FoodRepository;

import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class FoodServiceImpl implements FoodService {

    private final FoodRepository foodRepository;


    // Constructor Injection
    public FoodServiceImpl(FoodRepository foodRepository) {
        this.foodRepository = foodRepository;
    }


    // Get all food items
    @Override
    public List<FoodItem> getAllFoodItems() {

        return foodRepository.findAll();

    }


    // Get food item by ID
    @Override
    public FoodItem getFoodItemById(Long id) {

        return foodRepository.findById(id)
                .orElseThrow(() ->
                    new RuntimeException("Food item not found with ID: " + id)
                );

    }


    // Add new food item
    @Override
    public FoodItem addFoodItem(FoodItem foodItem) {

        return foodRepository.save(foodItem);

    }


    // Update food item
    @Override
    public FoodItem updateFoodItem(Long id, FoodItem foodItem) {

        FoodItem existingFood = getFoodItemById(id);

        existingFood.setName(foodItem.getName());

        existingFood.setDescription(foodItem.getDescription());

        existingFood.setCategory(foodItem.getCategory());

        existingFood.setPrice(foodItem.getPrice());

        existingFood.setImageUrl(foodItem.getImageUrl());

        existingFood.setFoodType(foodItem.getFoodType());

        existingFood.setAvailable(foodItem.isAvailable());

        return foodRepository.save(existingFood);
    }

    // Delete food item
    @Override
    public void deleteFoodItem(Long id) {

        FoodItem existingFood = getFoodItemById(id);

        foodRepository.delete(existingFood);

    }

}