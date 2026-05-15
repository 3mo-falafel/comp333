package database;

import javafx.application.Application;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public class Main extends Application {

    private final StoreRepository store = new StoreRepository();

    private final ComboBox<BranchOption> branchBox = new ComboBox<>();
    private final TableView<ProductRow> productTable = new TableView<>();
    private final ObservableList<ProductRow> products = FXCollections.observableArrayList();
    private final TextField quantityField = new TextField();
    private final Label status = new Label("Choose a branch then click Show Products.");

    private Button showProductsButton;
    private Button payButton;
    private boolean productsLoaded;

    private PendingSale pendingSale;
    private CustomerFormData pendingCustomer;

    @Override
    public void start(Stage stage) {
        BorderPane root = new BorderPane();
        root.setPadding(new Insets(12));
        root.setTop(buildTopSection());
        root.setCenter(buildMainSection());

        loadBranches();
        branchBox.valueProperty().addListener((obs, oldValue, newValue) -> onBranchChange());

        Scene scene = new Scene(root, 1120, 680);
        stage.setScene(scene);
        stage.setTitle("Electronics Store");
        stage.show();
    }

    private Node buildTopSection() {
        HBox top = new HBox(10, new Label("Branch"), branchBox);
        branchBox.setPrefWidth(340);
        top.setPadding(new Insets(0, 0, 10, 0));
        return top;
    }

    private Node buildMainSection() {
        setupTable();

        showProductsButton = new Button("Show Products");
        showProductsButton.setOnAction(event -> showProductsOnce());

        Button addButton = new Button("Add Product");
        addButton.setOnAction(event -> addProduct());

        Button editButton = new Button("Edit Product");
        editButton.setOnAction(event -> editProduct());

        Button deleteButton = new Button("Delete Product");
        deleteButton.setOnAction(event -> deleteProduct());

        Button purchaseButton = new Button("Purchase");
        purchaseButton.setOnAction(event -> startPurchase());

        payButton = new Button("Pay");
        payButton.setDisable(true);
        payButton.setOnAction(event -> finishPayment());

        Button refreshButton = new Button("Refresh");
        refreshButton.setOnAction(event -> refreshProducts());

        quantityField.setPrefWidth(90);
        quantityField.setPromptText("Quantity");

        FlowPane buttons = new FlowPane(8, 8);
        buttons.getChildren().addAll(
                showProductsButton,
                addButton,
                editButton,
                deleteButton,
                new Label("Qty:"),
                quantityField,
                purchaseButton,
                payButton,
                refreshButton
        );

        VBox.setVgrow(productTable, Priority.ALWAYS);
        return new VBox(10, buttons, productTable, status);
    }

    private void setupTable() {
        TableColumn<ProductRow, Integer> id = new TableColumn<>("ID");
        id.setCellValueFactory(new PropertyValueFactory<>("productId"));
        id.setPrefWidth(70);

        TableColumn<ProductRow, String> name = new TableColumn<>("Name");
        name.setCellValueFactory(new PropertyValueFactory<>("productName"));
        name.setPrefWidth(190);

        TableColumn<ProductRow, String> brand = new TableColumn<>("Brand");
        brand.setCellValueFactory(new PropertyValueFactory<>("brand"));
        brand.setPrefWidth(130);

        TableColumn<ProductRow, String> model = new TableColumn<>("Model");
        model.setCellValueFactory(new PropertyValueFactory<>("model"));
        model.setPrefWidth(130);

        TableColumn<ProductRow, String> category = new TableColumn<>("Category");
        category.setCellValueFactory(new PropertyValueFactory<>("categoryName"));
        category.setPrefWidth(120);

        TableColumn<ProductRow, BigDecimal> price = new TableColumn<>("Price");
        price.setCellValueFactory(new PropertyValueFactory<>("price"));
        price.setPrefWidth(120);

        TableColumn<ProductRow, Integer> quantity = new TableColumn<>("Warehouse Qty");
        quantity.setCellValueFactory(new PropertyValueFactory<>("quantityAvailable"));
        quantity.setPrefWidth(110);

        TableColumn<ProductRow, String> description = new TableColumn<>("Description");
        description.setCellValueFactory(new PropertyValueFactory<>("description"));
        description.setPrefWidth(250);

        productTable.getColumns().setAll(id, name, brand, model, category, price, quantity, description);
        productTable.setItems(products);
    }

    private void onBranchChange() {
        if (pendingSale != null) {
            cancelPendingSale("Branch changed. Checkout canceled and stock restored.");
        }

        if (productsLoaded) {
            loadProductsForBranch();
        } else {
            products.clear();
            status.setText("Choose branch then click Show Products.");
        }
    }

    private void showProductsOnce() {
        productsLoaded = true;
        showProductsButton.setDisable(true);
        loadProductsForBranch();
    }

    private void refreshProducts() {
        if (!productsLoaded) {
            warn("Click Show Products first.");
            return;
        }
        loadProductsForBranch();
    }

    private void loadBranches() {
        runSql("Cannot load branches.", () -> {
            List<BranchOption> branches = store.fetchBranches();
            branchBox.setItems(FXCollections.observableArrayList(branches));
            if (branches.isEmpty()) {
                status.setText("No branches found.");
                return;
            }
            branchBox.getSelectionModel().selectFirst();
            status.setText("Branches loaded.");
        });
    }

    private void loadProductsForBranch() {
        BranchOption branch = branchBox.getValue();
        if (branch == null) {
            warn("Choose a branch first.");
            return;
        }

        runSql("Cannot load products.", () -> {
            Integer warehouseId = store.findWarehouseIdByBranch(branch.getBranchId());
            if (warehouseId == null) {
                products.clear();
                status.setText("No warehouse linked to selected branch.");
                warn("Selected branch has no branch warehouse.");
                return;
            }

            List<ProductRow> rows = store.fetchProductsByWarehouse(warehouseId);
            products.setAll(rows);
            status.setText("Loaded " + rows.size() + " products for " + branch.getBranchName() + ".");
        });
    }

    private void addProduct() {
        Integer warehouseId = getSelectedWarehouseId();
        if (warehouseId == null) {
            return;
        }

        runSql("Cannot add product.", () -> {
            List<CategoryOption> categories = store.fetchCategories();
            Optional<ProductFormData> data = showProductDialog("Add Product", categories, null);
            if (data.isEmpty()) {
                return;
            }
            store.addProductAndInventory(data.get(), warehouseId);
            loadProductsForBranch();
            status.setText("Product added.");
        });
    }

    private void editProduct() {
        Integer warehouseId = getSelectedWarehouseId();
        ProductRow row = productTable.getSelectionModel().getSelectedItem();
        if (warehouseId == null || row == null) {
            if (row == null) {
                warn("Select a product row first.");
            }
            return;
        }

        runSql("Cannot edit product.", () -> {
            List<CategoryOption> categories = store.fetchCategories();
            Optional<ProductFormData> data = showProductDialog("Edit Product", categories, row);
            if (data.isEmpty()) {
                return;
            }
            store.updateProductAndInventory(row.getProductId(), data.get(), warehouseId);
            loadProductsForBranch();
            status.setText("Product updated.");
        });
    }

    private void deleteProduct() {
        Integer warehouseId = getSelectedWarehouseId();
        ProductRow row = productTable.getSelectionModel().getSelectedItem();
        if (warehouseId == null || row == null) {
            if (row == null) {
                warn("Select a product row first.");
            }
            return;
        }

        Alert confirm = new Alert(
                Alert.AlertType.CONFIRMATION,
                "Delete '" + row.getProductName() + "' from this branch?",
                ButtonType.YES,
                ButtonType.NO
        );
        confirm.setTitle("Delete Product");
        Optional<ButtonType> answer = confirm.showAndWait();
        if (answer.isEmpty() || answer.get() != ButtonType.YES) {
            return;
        }

        runSql("Cannot delete product.", () -> {
            boolean deletedFromProduct = store.deleteProductFromBranch(row.getProductId(), warehouseId);
            loadProductsForBranch();
            status.setText(deletedFromProduct
                    ? "Product removed from inventory and product list."
                    : "Product removed from selected branch inventory.");
        });
    }

    private void startPurchase() {
        if (!productsLoaded) {
            warn("Click Show Products first.");
            return;
        }
        if (pendingSale != null) {
            warn("Finish Pay or cancel current purchase first.");
            return;
        }

        BranchOption branch = branchBox.getValue();
        ProductRow product = productTable.getSelectionModel().getSelectedItem();
        Integer warehouseId = getSelectedWarehouseId();
        Integer quantity = readQuantity();

        if (branch == null) {
            warn("Choose a branch first.");
            return;
        }
        if (product == null) {
            warn("Select a product first.");
            return;
        }
        if (warehouseId == null || quantity == null) {
            return;
        }

        runSql("Cannot start purchase.", () -> {
            pendingSale = store.reserveProductForCheckout(
                    branch.getBranchId(),
                    warehouseId,
                    product.getProductId(),
                    quantity
            );

            Optional<CustomerFormData> customer = new CustomerDetailsPage(pendingSale)
                    .showAndWait(productTable.getScene().getWindow());

            if (customer.isEmpty()) {
                cancelPendingSale("Purchase canceled. Reserved stock restored.");
                loadProductsForBranch();
                return;
            }

            pendingCustomer = customer.get();
            payButton.setDisable(false);
            loadProductsForBranch();
            status.setText("Customer details saved. Click Pay to complete.");
        });
    }

    private void finishPayment() {
        if (pendingSale == null || pendingCustomer == null) {
            warn("Start Purchase and fill customer details first.");
            return;
        }

        try {
            int orderId = store.completeCustomerCheckout(pendingSale, pendingCustomer);
            BigDecimal total = pendingSale.getUnitPrice().multiply(BigDecimal.valueOf(pendingSale.getQuantity()));

            clearPendingSale();
            quantityField.clear();
            loadProductsForBranch();

            String text = "Order #" + orderId + " paid. Total = " + total.toPlainString();
            status.setText(text);
            info("Payment Completed", text);
        } catch (SQLException ex) {
            cancelPendingSale("Payment failed. Reserved stock restored.");
            loadProductsForBranch();
            error("Cannot complete payment.", ex.getMessage());
        }
    }

    private void cancelPendingSale(String message) {
        if (pendingSale == null) {
            return;
        }
        try {
            store.releaseReservedStock(pendingSale);
        } catch (SQLException ex) {
            error("Cannot restore stock.", ex.getMessage());
        }
        clearPendingSale();
        status.setText(message);
    }

    private void clearPendingSale() {
        pendingSale = null;
        pendingCustomer = null;
        payButton.setDisable(true);
    }

    private Integer getSelectedWarehouseId() {
        BranchOption branch = branchBox.getValue();
        if (branch == null) {
            warn("Choose a branch first.");
            return null;
        }

        try {
            Integer warehouseId = store.findWarehouseIdByBranch(branch.getBranchId());
            if (warehouseId == null) {
                warn("Selected branch has no linked warehouse.");
            }
            return warehouseId;
        } catch (SQLException ex) {
            error("Cannot load warehouse.", ex.getMessage());
            return null;
        }
    }

    private Integer readQuantity() {
        String text = quantityField.getText() == null ? "" : quantityField.getText().trim();
        if (text.isEmpty()) {
            warn("Enter quantity.");
            return null;
        }
        try {
            int quantity = Integer.parseInt(text);
            if (quantity <= 0) {
                warn("Quantity must be greater than zero.");
                return null;
            }
            return quantity;
        } catch (NumberFormatException ex) {
            warn("Quantity must be a number.");
            return null;
        }
    }

    private Optional<ProductFormData> showProductDialog(String title, List<CategoryOption> categories, ProductRow current) {
        Dialog<ProductFormData> dialog = new Dialog<>();
        dialog.setTitle(title);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        TextField nameField = new TextField();
        TextField brandField = new TextField();
        TextField modelField = new TextField();
        TextField descriptionField = new TextField();
        TextField priceField = new TextField();
        TextField quantityBox = new TextField();
        ComboBox<CategoryOption> categoryBox = new ComboBox<>(FXCollections.observableArrayList(categories));

        categoryBox.setPrefWidth(250);
        if (!categories.isEmpty()) {
            categoryBox.getSelectionModel().selectFirst();
        }

        if (current != null) {
            nameField.setText(current.getProductName());
            brandField.setText(current.getBrand());
            modelField.setText(current.getModel());
            descriptionField.setText(current.getDescription());
            priceField.setText(current.getPrice().toPlainString());
            quantityBox.setText(String.valueOf(current.getQuantityAvailable()));
            categoryBox.getItems().stream()
                    .filter(item -> item.getCategoryId() == current.getCategoryId())
                    .findFirst()
                    .ifPresent(categoryBox::setValue);
        }

        GridPane form = new GridPane();
        form.setHgap(10);
        form.setVgap(10);
        form.setPadding(new Insets(10));
        form.addRow(0, new Label("Name:"), nameField);
        form.addRow(1, new Label("Brand:"), brandField);
        form.addRow(2, new Label("Model:"), modelField);
        form.addRow(3, new Label("Description:"), descriptionField);
        form.addRow(4, new Label("Price:"), priceField);
        form.addRow(5, new Label("Quantity:"), quantityBox);
        form.addRow(6, new Label("Category:"), categoryBox);

        dialog.getDialogPane().setContent(form);
        ProductFormData[] result = new ProductFormData[1];

        Node ok = dialog.getDialogPane().lookupButton(ButtonType.OK);
        ok.addEventFilter(ActionEvent.ACTION, event -> {
            try {
                result[0] = parseProductForm(nameField, brandField, modelField, descriptionField, priceField, quantityBox, categoryBox);
            } catch (IllegalArgumentException ex) {
                warn(ex.getMessage());
                event.consume();
            }
        });

        dialog.setResultConverter(buttonType -> buttonType == ButtonType.OK ? result[0] : null);
        return dialog.showAndWait();
    }

    private ProductFormData parseProductForm(
            TextField nameField,
            TextField brandField,
            TextField modelField,
            TextField descriptionField,
            TextField priceField,
            TextField quantityField,
            ComboBox<CategoryOption> categoryBox
    ) {
        String name = text(nameField);
        String brand = text(brandField);
        String model = text(modelField);
        String description = text(descriptionField);
        String priceText = text(priceField);
        String quantityText = text(quantityField);
        CategoryOption category = categoryBox.getValue();

        if (name.isEmpty() || brand.isEmpty() || priceText.isEmpty() || quantityText.isEmpty() || category == null) {
            throw new IllegalArgumentException("Fill all required fields.");
        }

        BigDecimal price;
        int quantity;
        try {
            price = new BigDecimal(priceText);
            quantity = Integer.parseInt(quantityText);
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Price/Quantity values are invalid.");
        }

        if (price.compareTo(BigDecimal.ZERO) < 0 || quantity < 0) {
            throw new IllegalArgumentException("Price and quantity cannot be negative.");
        }

        return new ProductFormData(name, brand, model, description, price, quantity, category.getCategoryId());
    }

    private String text(TextField field) {
        return field.getText() == null ? "" : field.getText().trim();
    }

    private void runSql(String message, SqlWork work) {
        try {
            work.run();
        } catch (SQLException ex) {
            error(message, ex.getMessage());
        }
    }

    private void warn(String message) {
        Alert alert = new Alert(Alert.AlertType.WARNING);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    private void error(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Error");
        alert.setHeaderText(title);
        alert.setContentText(message);
        alert.showAndWait();
    }

    private void info(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(title);
        alert.setHeaderText(title);
        alert.setContentText(message);
        alert.showAndWait();
    }

    @FunctionalInterface
    private interface SqlWork {
        void run() throws SQLException;
    }

    public static void main(String[] args) {
        launch();
    }
}
