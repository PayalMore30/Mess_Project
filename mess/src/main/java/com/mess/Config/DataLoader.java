package com.mess.Config;

import com.mess.Entity.FoodItem;
import com.mess.Repository.FoodRepository;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class DataLoader {

    @Bean
    CommandLineRunner loadFoodData(FoodRepository foodRepository) {

        return args -> {

            // Check if database already has food items
            if (foodRepository.count() == 0) {

            	FoodItem food1 = new FoodItem(
            	        "Poha & Tea",
            	        "Fresh homemade poha served with hot tea.",
            	        "Breakfast",
            	        50.0,
            	        "https://images.unsplash.com/photo-1601050690597-df0568f70950",
            	        "Veg",
            	        true
            	);

            	FoodItem food2 = new FoodItem(
            	        "Special Veg Thali",
            	        "Roti, rice, dal, sabzi, salad and sweet.",
            	        "Lunch",
            	        100.0,
            	        "https://images.unsplash.com/photo-1585937421612-70a008356fbe",
            	        "Veg",
            	        true
            	);

            	FoodItem food3 = new FoodItem(
            	        "Dal Rice Combo",
            	        "Delicious dal rice served with seasonal vegetable.",
            	        "Lunch",
            	        80.0,
            	        "https://images.unsplash.com/photo-1601050690117-94f5f6fa8bd7",
            	        "Veg",
            	        true
            	);

            	FoodItem food4 = new FoodItem(
            	        "Chicken Thali",
            	        "Chicken curry, roti, rice, salad and sweet.",
            	        "Dinner",
            	        150.0,
            	        "https://images.unsplash.com/photo-1565299507177-b0ac66763828",
            	        "Non-Veg",
            	        true
            	);


                // Save food items to MySQL
                foodRepository.save(food1);

                foodRepository.save(food2);

                foodRepository.save(food3);

                foodRepository.save(food4);


                System.out.println(
                        "===================================="
                );

                System.out.println(
                        "Sample food data inserted successfully!"
                );

                System.out.println(
                        "===================================="
                );

            } else {

                System.out.println(
                        "Food data already exists."
                );

            }

        };

    }

}