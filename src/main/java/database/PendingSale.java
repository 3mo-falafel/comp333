package database;

import java.math.BigDecimal;

public class PendingSale {
    private final int branchId;
    private final int warehouseId;
    private final int productId;
    private final String productName;
    private final int quantity;
    private final BigDecimal unitPrice;

    public PendingSale(
            int branchId,
            int warehouseId,
            int productId,
            String productName,
            int quantity,
            BigDecimal unitPrice
    ) {
        this.branchId = branchId;
        this.warehouseId = warehouseId;
        this.productId = productId;
        this.productName = productName;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
    }

    public int getBranchId() {
        return branchId;
    }

    public int getWarehouseId() {
        return warehouseId;
    }

    public int getProductId() {
        return productId;
    }

    public String getProductName() {
        return productName;
    }

    public int getQuantity() {
        return quantity;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }
}
