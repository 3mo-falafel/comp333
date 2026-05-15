package database;

import java.math.BigDecimal;

public class ProductRow {
    private final int productId;
    private final String productName;
    private final String brand;
    private final String model;
    private final String description;
    private final BigDecimal price;
    private final int quantityAvailable;
    private final int categoryId;
    private final String categoryName;

    public ProductRow(
            int productId,
            String productName,
            String brand,
            String model,
            String description,
            BigDecimal price,
            int quantityAvailable,
            int categoryId,
            String categoryName
    ) {
        this.productId = productId;
        this.productName = productName;
        this.brand = brand;
        this.model = model;
        this.description = description;
        this.price = price;
        this.quantityAvailable = quantityAvailable;
        this.categoryId = categoryId;
        this.categoryName = categoryName;
    }

    public int getProductId() {
        return productId;
    }

    public String getProductName() {
        return productName;
    }

    public String getBrand() {
        return brand;
    }

    public String getModel() {
        return model;
    }

    public String getDescription() {
        return description;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public int getQuantityAvailable() {
        return quantityAvailable;
    }

    public int getCategoryId() {
        return categoryId;
    }

    public String getCategoryName() {
        return categoryName;
    }
}
