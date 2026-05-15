package database;

import java.math.BigDecimal;

public class ProductFormData {
    private final String productName;
    private final String brand;
    private final String model;
    private final String description;
    private final BigDecimal price;
    private final int quantity;
    private final int categoryId;

    public ProductFormData(
            String productName,
            String brand,
            String model,
            String description,
            BigDecimal price,
            int quantity,
            int categoryId
    ) {
        this.productName = productName;
        this.brand = brand;
        this.model = model;
        this.description = description;
        this.price = price;
        this.quantity = quantity;
        this.categoryId = categoryId;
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

    public int getQuantity() {
        return quantity;
    }

    public int getCategoryId() {
        return categoryId;
    }
}
