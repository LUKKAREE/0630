package com.camppa.entity;

import jakarta.persistence.*;

@Entity
public class Equipment {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String name;
    private Double pricePerDay;
    private Integer stock;
    private String category;
    private String imageUrl;
    private String description;
    private Boolean featured = false;

    public Equipment() {}

    public Equipment(Long id, String name, Double pricePerDay, Integer stock) {
        this.id = id;
        this.name = name;
        this.pricePerDay = pricePerDay;
        this.stock = stock;
    }

    public Equipment(Long id, String name, Double pricePerDay, Integer stock, String category, String imageUrl, String description, Boolean featured) {
        this.id = id;
        this.name = name;
        this.pricePerDay = pricePerDay;
        this.stock = stock;
        this.category = category;
        this.imageUrl = imageUrl;
        this.description = description;
        this.featured = featured;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public Double getPricePerDay() { return pricePerDay; }
    public void setPricePerDay(Double pricePerDay) { this.pricePerDay = pricePerDay; }

    public Integer getStock() { return stock; }
    public void setStock(Integer stock) { this.stock = stock; }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public String getImageUrl() { return normalizeImageUrl(imageUrl); }
    public void setImageUrl(String imageUrl) { this.imageUrl = normalizeImageUrl(imageUrl); }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public Boolean getFeatured() { return featured; }
    public void setFeatured(Boolean featured) { this.featured = featured; }

    private String normalizeImageUrl(String value) {
        if (value == null || value.isBlank()) return "/icon/TENT.jpg";
        String trimmed = value.trim().replace("\\", "/");
        String lower = trimmed.toLowerCase();
        if (lower.startsWith("http://") || lower.startsWith("https://") || lower.startsWith("data:") || trimmed.startsWith("/")) {
            return trimmed;
        }
        return "/" + trimmed;
    }
}
