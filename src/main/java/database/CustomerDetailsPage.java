package database;

import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.math.BigDecimal;
import java.util.Optional;

public class CustomerDetailsPage {

    private final PendingSale pendingSale;

    public CustomerDetailsPage(PendingSale pendingSale) {
        this.pendingSale = pendingSale;
    }

    public Optional<CustomerFormData> showAndWait(Window owner) {
        Stage stage = new Stage();
        stage.initModality(Modality.WINDOW_MODAL);
        stage.initOwner(owner);
        stage.setTitle("Customer Details");

        Label productLabel = new Label("Product: " + pendingSale.getProductName());
        Label quantityLabel = new Label("Quantity: " + pendingSale.getQuantity());

        BigDecimal total = pendingSale.getUnitPrice().multiply(BigDecimal.valueOf(pendingSale.getQuantity()));
        Label totalLabel = new Label("Total: " + total.toPlainString());

        TextField nameField = new TextField();
        TextField addressField = new TextField();
        TextField phoneField = new TextField();
        TextField emailField = new TextField();

        ComboBox<String> paymentMethodBox = new ComboBox<>(
                FXCollections.observableArrayList("Cash", "Card", "Online")
        );
        paymentMethodBox.getSelectionModel().selectFirst();

        GridPane form = new GridPane();
        form.setHgap(10);
        form.setVgap(10);
        form.addRow(0, new Label("Name:"), nameField);
        form.addRow(1, new Label("Address:"), addressField);
        form.addRow(2, new Label("Phone Number:"), phoneField);
        form.addRow(3, new Label("Email:"), emailField);
        form.addRow(4, new Label("Payment Method:"), paymentMethodBox);

        Button saveButton = new Button("Save Details");
        Button cancelButton = new Button("Cancel");

        final CustomerFormData[] result = new CustomerFormData[1];

        saveButton.setOnAction(event -> {
            String name = safeText(nameField);
            String address = safeText(addressField);
            String phone = safeText(phoneField);
            String email = safeText(emailField);
            String paymentMethod = paymentMethodBox.getValue();

            if (name.isEmpty()) {
                showWarning("Customer name is required.");
                return;
            }
            if (address.isEmpty()) {
                showWarning("Address is required.");
                return;
            }
            if (phone.isEmpty()) {
                showWarning("Phone number is required.");
                return;
            }
            if (paymentMethod == null || paymentMethod.isBlank()) {
                showWarning("Select a payment method.");
                return;
            }

            result[0] = new CustomerFormData(name, address, phone, email, paymentMethod);
            stage.close();
        });

        cancelButton.setOnAction(event -> stage.close());

        HBox actionButtons = new HBox(10, saveButton, cancelButton);
        VBox root = new VBox(12, productLabel, quantityLabel, totalLabel, form, actionButtons);
        root.setPadding(new Insets(12));

        stage.setScene(new Scene(root, 500, 320));
        stage.showAndWait();

        return Optional.ofNullable(result[0]);
    }

    private String safeText(TextField field) {
        if (field.getText() == null) {
            return "";
        }
        return field.getText().trim();
    }

    private void showWarning(String message) {
        Alert alert = new Alert(Alert.AlertType.WARNING);
        alert.setTitle("Warning");
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}
