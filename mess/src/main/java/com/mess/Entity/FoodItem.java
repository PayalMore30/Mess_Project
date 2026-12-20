package com.mess.Entity;

import jakarta.persistence.*;

@Entity
@Table(name = "food_items")
public class FoodItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(length = 500)
    private String description;

    private String category;

    private double price;

    private String imageUrl;

    private String foodType;

    private boolean available;


    // ==========================================
    // DEFAULT CONSTRUCTOR
    // ==========================================

    public FoodItem() {
    }


    // ==========================================
    // PARAMETERIZED CONSTRUCTOR
    // ==========================================

    public FoodItem(String name,
                    String description,
                    String category,
                    double price,
                    String imageUrl,
                    String foodType,
                    boolean available) {

        this.name = name;
        this.description = description;
        this.category = category;
        this.price = price;
        this.imageUrl = imageUrl;
        this.foodType = foodType;
        this.available = available;
    }


    // ==========================================
    // GETTER AND SETTER - ID
    // ==========================================

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }


    // ==========================================
    // GETTER AND SETTER - NAME
    // ==========================================

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }


    // ==========================================
    // GETTER AND SETTER - DESCRIPTION
    // ==========================================

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }


    // ==========================================
    // GETTER AND SETTER - CATEGORY
    // ==========================================

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }


    // ==========================================
    // GETTER AND SETTER - PRICE
    // ==========================================

    public double getPrice() {
        return price;
    }

    public void setPrice(double price) {
        this.price = price;
    }


    // ==========================================
    // GETTER AND SETTER - IMAGE URL
    // ==========================================

    public String getImageUrl() {
        return imageUrl;
    }

    public void setImageUrl(String imageUrl) {
        this.imageUrl = imageUrl;
    }


    // ==========================================
    // GETTER AND SETTER - FOOD TYPE
    // ==========================================

    public String getFoodType() {
        return foodType;
    }

    public void setFoodType(String foodType) {
        this.foodType = foodType;
    }


    // ==========================================
    // GETTER AND SETTER - AVAILABLE
    // ==========================================

    public boolean isAvailable() {
        return available;
    }

    public void setAvailable(boolean available) {
        this.available = available;
    }

}