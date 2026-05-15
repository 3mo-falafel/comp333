package database;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

public class StoreRepository {

    public List<BranchOption> fetchBranches() throws SQLException {
        String sql = """
                SELECT Branch_ID, Branch_Name, Branch_Location
                FROM Branch
                ORDER BY Branch_Name
                """;

        List<BranchOption> branches = new ArrayList<>();
        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {

            while (resultSet.next()) {
                branches.add(new BranchOption(
                        resultSet.getInt("Branch_ID"),
                        resultSet.getString("Branch_Name"),
                        resultSet.getString("Branch_Location")
                ));
            }
        }
        return branches;
    }

    public Integer findWarehouseIdByBranch(int branchId) throws SQLException {
        String sql = """
                SELECT Warehouse_ID
                FROM Warehouse
                WHERE Branch_ID = ?
                  AND Warehouse_Type = ?
                ORDER BY Warehouse_ID
                LIMIT 1
                """;

        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, branchId);
            statement.setString(2, "Branch");

            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return resultSet.getInt("Warehouse_ID");
                }
            }
        }
        return null;
    }

    public List<ProductRow> fetchProductsByWarehouse(int warehouseId) throws SQLException {
        String sql = """
                SELECT p.Product_ID,
                       p.Product_Name,
                       p.Brand,
                       p.Model,
                       p.Description,
                       p.Price,
                       p.Category_ID,
                       c.Category_Name,
                       i.Quantity_Available
                FROM Inventory i
                JOIN Product p ON p.Product_ID = i.Product_ID
                JOIN Category c ON c.Category_ID = p.Category_ID
                WHERE i.Warehouse_ID = ?
                ORDER BY p.Product_Name
                """;

        List<ProductRow> products = new ArrayList<>();
        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, warehouseId);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    products.add(new ProductRow(
                            resultSet.getInt("Product_ID"),
                            resultSet.getString("Product_Name"),
                            resultSet.getString("Brand"),
                            resultSet.getString("Model"),
                            resultSet.getString("Description"),
                            resultSet.getBigDecimal("Price"),
                            resultSet.getInt("Quantity_Available"),
                            resultSet.getInt("Category_ID"),
                            resultSet.getString("Category_Name")
                    ));
                }
            }
        }
        return products;
    }

    public List<CategoryOption> fetchCategories() throws SQLException {
        String sql = """
                SELECT Category_ID, Category_Name
                FROM Category
                ORDER BY Category_Name
                """;

        List<CategoryOption> categories = new ArrayList<>();
        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {

            while (resultSet.next()) {
                categories.add(new CategoryOption(
                        resultSet.getInt("Category_ID"),
                        resultSet.getString("Category_Name")
                ));
            }
        }
        return categories;
    }

    public void addProductAndInventory(ProductFormData data, int warehouseId) throws SQLException {
        String insertProduct = """
                INSERT INTO Product (
                    Product_Name, Brand, Model, Quantity_In_Stock, Description, Price, Category_ID
                ) VALUES (?, ?, ?, ?, ?, ?, ?)
                """;
        String insertInventory = """
                INSERT INTO Inventory (
                    Product_ID, Warehouse_ID, Quantity_Available, Last_Updated
                ) VALUES (?, ?, ?, NOW())
                """;

        try (Connection connection = DBConnection.getConnection()) {
            connection.setAutoCommit(false);
            try {
                int productId;
                try (PreparedStatement statement = connection.prepareStatement(insertProduct, Statement.RETURN_GENERATED_KEYS)) {
                    statement.setString(1, data.getProductName());
                    statement.setString(2, data.getBrand());
                    statement.setString(3, data.getModel());
                    statement.setInt(4, data.getQuantity());
                    statement.setString(5, data.getDescription());
                    statement.setBigDecimal(6, data.getPrice());
                    statement.setInt(7, data.getCategoryId());
                    statement.executeUpdate();
                    productId = generatedId(statement);
                }

                try (PreparedStatement statement = connection.prepareStatement(insertInventory)) {
                    statement.setInt(1, productId);
                    statement.setInt(2, warehouseId);
                    statement.setInt(3, data.getQuantity());
                    statement.executeUpdate();
                }

                syncTotalStock(connection, productId);
                connection.commit();
            } catch (SQLException ex) {
                connection.rollback();
                throw ex;
            }
        }
    }

    public void updateProductAndInventory(int productId, ProductFormData data, int warehouseId) throws SQLException {
        String updateProduct = """
                UPDATE Product
                SET Product_Name = ?, Brand = ?, Model = ?, Description = ?, Price = ?, Category_ID = ?
                WHERE Product_ID = ?
                """;
        String updateInventory = """
                UPDATE Inventory
                SET Quantity_Available = ?, Last_Updated = NOW()
                WHERE Product_ID = ? AND Warehouse_ID = ?
                """;
        String insertInventory = """
                INSERT INTO Inventory (
                    Product_ID, Warehouse_ID, Quantity_Available, Last_Updated
                ) VALUES (?, ?, ?, NOW())
                """;

        try (Connection connection = DBConnection.getConnection()) {
            connection.setAutoCommit(false);
            try {
                try (PreparedStatement statement = connection.prepareStatement(updateProduct)) {
                    statement.setString(1, data.getProductName());
                    statement.setString(2, data.getBrand());
                    statement.setString(3, data.getModel());
                    statement.setString(4, data.getDescription());
                    statement.setBigDecimal(5, data.getPrice());
                    statement.setInt(6, data.getCategoryId());
                    statement.setInt(7, productId);
                    statement.executeUpdate();
                }

                int rows;
                try (PreparedStatement statement = connection.prepareStatement(updateInventory)) {
                    statement.setInt(1, data.getQuantity());
                    statement.setInt(2, productId);
                    statement.setInt(3, warehouseId);
                    rows = statement.executeUpdate();
                }

                if (rows == 0) {
                    try (PreparedStatement statement = connection.prepareStatement(insertInventory)) {
                        statement.setInt(1, productId);
                        statement.setInt(2, warehouseId);
                        statement.setInt(3, data.getQuantity());
                        statement.executeUpdate();
                    }
                }

                syncTotalStock(connection, productId);
                connection.commit();
            } catch (SQLException ex) {
                connection.rollback();
                throw ex;
            }
        }
    }

    public boolean deleteProductFromBranch(int productId, int warehouseId) throws SQLException {
        String deleteInventory = """
                DELETE FROM Inventory
                WHERE Product_ID = ? AND Warehouse_ID = ?
                """;
        String countInventory = """
                SELECT COUNT(*) AS TotalRows
                FROM Inventory
                WHERE Product_ID = ?
                """;
        String countReferences = """
                SELECT
                    (SELECT COUNT(*) FROM Order_Item WHERE Product_ID = ?) +
                    (SELECT COUNT(*) FROM Purchase_Item WHERE Product_ID = ?) +
                    (SELECT COUNT(*) FROM Returns WHERE Product_ID = ?) +
                    (SELECT COUNT(*) FROM Product_Transfer WHERE Product_ID = ?) AS ReferenceCount
                """;
        String deleteAdminProduct = """
                DELETE FROM Admin_Product
                WHERE Product_ID = ?
                """;
        String deleteProduct = """
                DELETE FROM Product
                WHERE Product_ID = ?
                """;

        try (Connection connection = DBConnection.getConnection()) {
            connection.setAutoCommit(false);
            try {
                int removedRows;
                try (PreparedStatement statement = connection.prepareStatement(deleteInventory)) {
                    statement.setInt(1, productId);
                    statement.setInt(2, warehouseId);
                    removedRows = statement.executeUpdate();
                }

                if (removedRows == 0) {
                    throw new SQLException("Selected product is not linked to this branch inventory.");
                }

                syncTotalStock(connection, productId);

                int left;
                try (PreparedStatement statement = connection.prepareStatement(countInventory)) {
                    statement.setInt(1, productId);
                    try (ResultSet rs = statement.executeQuery()) {
                        rs.next();
                        left = rs.getInt("TotalRows");
                    }
                }

                boolean deletedFromProduct = false;
                if (left == 0) {
                    int refs;
                    try (PreparedStatement statement = connection.prepareStatement(countReferences)) {
                        statement.setInt(1, productId);
                        statement.setInt(2, productId);
                        statement.setInt(3, productId);
                        statement.setInt(4, productId);
                        try (ResultSet rs = statement.executeQuery()) {
                            rs.next();
                            refs = rs.getInt("ReferenceCount");
                        }
                    }

                    if (refs == 0) {
                        try (PreparedStatement statement = connection.prepareStatement(deleteAdminProduct)) {
                            statement.setInt(1, productId);
                            statement.executeUpdate();
                        }
                        try (PreparedStatement statement = connection.prepareStatement(deleteProduct)) {
                            statement.setInt(1, productId);
                            statement.executeUpdate();
                            deletedFromProduct = true;
                        }
                    }
                }

                connection.commit();
                return deletedFromProduct;
            } catch (SQLException ex) {
                connection.rollback();
                throw ex;
            }
        }
    }

    public PendingSale reserveProductForCheckout(int branchId, int warehouseId, int productId, int quantity) throws SQLException {
        String findProduct = """
                SELECT p.Product_Name, p.Price, i.Quantity_Available
                FROM Inventory i
                JOIN Product p ON p.Product_ID = i.Product_ID
                WHERE i.Product_ID = ? AND i.Warehouse_ID = ?
                """;
        String takeStock = """
                UPDATE Inventory
                SET Quantity_Available = Quantity_Available - ?, Last_Updated = NOW()
                WHERE Product_ID = ? AND Warehouse_ID = ? AND Quantity_Available >= ?
                """;

        try (Connection connection = DBConnection.getConnection()) {
            connection.setAutoCommit(false);
            try {
                String name;
                BigDecimal price;
                int available;

                try (PreparedStatement statement = connection.prepareStatement(findProduct)) {
                    statement.setInt(1, productId);
                    statement.setInt(2, warehouseId);
                    try (ResultSet rs = statement.executeQuery()) {
                        if (!rs.next()) {
                            throw new SQLException("Selected product does not exist in this branch.");
                        }
                        name = rs.getString("Product_Name");
                        price = rs.getBigDecimal("Price");
                        available = rs.getInt("Quantity_Available");
                    }
                }

                if (available < quantity) {
                    throw new SQLException("Not enough stock. Available quantity is " + available + ".");
                }

                int updated;
                try (PreparedStatement statement = connection.prepareStatement(takeStock)) {
                    statement.setInt(1, quantity);
                    statement.setInt(2, productId);
                    statement.setInt(3, warehouseId);
                    statement.setInt(4, quantity);
                    updated = statement.executeUpdate();
                }

                if (updated == 0) {
                    throw new SQLException("Stock changed. Refresh and try again.");
                }

                syncTotalStock(connection, productId);
                connection.commit();
                return new PendingSale(branchId, warehouseId, productId, name, quantity, price);
            } catch (SQLException ex) {
                connection.rollback();
                throw ex;
            }
        }
    }

    public void releaseReservedStock(PendingSale pending) throws SQLException {
        String addBack = """
                UPDATE Inventory
                SET Quantity_Available = Quantity_Available + ?, Last_Updated = NOW()
                WHERE Product_ID = ? AND Warehouse_ID = ?
                """;
        String insertInventory = """
                INSERT INTO Inventory (
                    Product_ID, Warehouse_ID, Quantity_Available, Last_Updated
                ) VALUES (?, ?, ?, NOW())
                """;

        try (Connection connection = DBConnection.getConnection()) {
            connection.setAutoCommit(false);
            try {
                int rows;
                try (PreparedStatement statement = connection.prepareStatement(addBack)) {
                    statement.setInt(1, pending.getQuantity());
                    statement.setInt(2, pending.getProductId());
                    statement.setInt(3, pending.getWarehouseId());
                    rows = statement.executeUpdate();
                }

                if (rows == 0) {
                    try (PreparedStatement statement = connection.prepareStatement(insertInventory)) {
                        statement.setInt(1, pending.getProductId());
                        statement.setInt(2, pending.getWarehouseId());
                        statement.setInt(3, pending.getQuantity());
                        statement.executeUpdate();
                    }
                }

                syncTotalStock(connection, pending.getProductId());
                connection.commit();
            } catch (SQLException ex) {
                connection.rollback();
                throw ex;
            }
        }
    }

    public int completeCustomerCheckout(PendingSale pending, CustomerFormData customer) throws SQLException {
        String findCustomer = """
                SELECT Customer_ID
                FROM Customer
                WHERE Email = ?
                LIMIT 1
                """;
        String insertCustomer = """
                INSERT INTO Customer (Customer_Name, Email, Phone_Number, Address)
                VALUES (?, ?, ?, ?)
                """;
        String findEmployee = """
                SELECT Employee_ID
                FROM Employee
                WHERE Branch_ID = ?
                ORDER BY Employee_ID
                LIMIT 1
                """;
        String insertOrder = """
                INSERT INTO Orders (Customer_ID, Employee_ID, Order_Date, Order_Status, Total_Amount)
                VALUES (?, ?, NOW(), ?, ?)
                """;
        String insertOrderItem = """
                INSERT INTO Order_Item (Order_ID, Product_ID, Quantity, Unit_Price)
                VALUES (?, ?, ?, ?)
                """;
        String insertPayment = """
                INSERT INTO Payment (Order_ID, Payment_Method, Payment_Date, Amount, Payment_Status)
                VALUES (?, ?, NOW(), ?, ?)
                """;
        String insertSales = """
                INSERT INTO Sales_Record (Order_ID, Sale_Date, Total_Sale_Amount)
                VALUES (?, NOW(), ?)
                """;

        BigDecimal total = pending.getUnitPrice().multiply(BigDecimal.valueOf(pending.getQuantity()));

        try (Connection connection = DBConnection.getConnection()) {
            connection.setAutoCommit(false);
            try {
                int customerId = findOrCreateCustomer(connection, customer, findCustomer, insertCustomer);
                int employeeId = findEmployee(connection, pending.getBranchId(), findEmployee);

                int orderId;
                try (PreparedStatement statement = connection.prepareStatement(insertOrder, Statement.RETURN_GENERATED_KEYS)) {
                    statement.setInt(1, customerId);
                    statement.setInt(2, employeeId);
                    statement.setString(3, "Paid");
                    statement.setBigDecimal(4, total);
                    statement.executeUpdate();
                    orderId = generatedId(statement);
                }

                try (PreparedStatement statement = connection.prepareStatement(insertOrderItem)) {
                    statement.setInt(1, orderId);
                    statement.setInt(2, pending.getProductId());
                    statement.setInt(3, pending.getQuantity());
                    statement.setBigDecimal(4, pending.getUnitPrice());
                    statement.executeUpdate();
                }

                try (PreparedStatement statement = connection.prepareStatement(insertPayment)) {
                    statement.setInt(1, orderId);
                    statement.setString(2, customer.getPaymentMethod());
                    statement.setBigDecimal(3, total);
                    statement.setString(4, "Completed");
                    statement.executeUpdate();
                }

                try (PreparedStatement statement = connection.prepareStatement(insertSales)) {
                    statement.setInt(1, orderId);
                    statement.setBigDecimal(2, total);
                    statement.executeUpdate();
                }

                connection.commit();
                return orderId;
            } catch (SQLException ex) {
                connection.rollback();
                throw ex;
            }
        }
    }

    private int findOrCreateCustomer(
            Connection connection,
            CustomerFormData customer,
            String findCustomerSql,
            String insertCustomerSql
    ) throws SQLException {
        String email = customer.getEmail();

        if (email != null && !email.isBlank()) {
            try (PreparedStatement statement = connection.prepareStatement(findCustomerSql)) {
                statement.setString(1, email);
                try (ResultSet rs = statement.executeQuery()) {
                    if (rs.next()) {
                        return rs.getInt("Customer_ID");
                    }
                }
            }
        }

        try (PreparedStatement statement = connection.prepareStatement(insertCustomerSql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, customer.getName());
            if (email == null || email.isBlank()) {
                statement.setNull(2, java.sql.Types.VARCHAR);
            } else {
                statement.setString(2, email);
            }
            statement.setString(3, customer.getPhoneNumber());
            statement.setString(4, customer.getAddress());
            statement.executeUpdate();
            return generatedId(statement);
        }
    }

    private int findEmployee(Connection connection, int branchId, String sql) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, branchId);
            try (ResultSet rs = statement.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt("Employee_ID");
                }
            }
        }
        throw new SQLException("No employee found for selected branch.");
    }

    private void syncTotalStock(Connection connection, int productId) throws SQLException {
        String sql = """
                UPDATE Product
                SET Quantity_In_Stock = (
                    SELECT COALESCE(SUM(Quantity_Available), 0)
                    FROM Inventory
                    WHERE Product_ID = ?
                )
                WHERE Product_ID = ?
                """;

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, productId);
            statement.setInt(2, productId);
            statement.executeUpdate();
        }
    }

    private int generatedId(PreparedStatement statement) throws SQLException {
        try (ResultSet keys = statement.getGeneratedKeys()) {
            if (keys.next()) {
                return keys.getInt(1);
            }
        }
        throw new SQLException("No generated key returned.");
    }
}
