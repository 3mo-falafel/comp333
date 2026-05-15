package database;

public class CustomerFormData {
    private final String name;
    private final String address;
    private final String phoneNumber;
    private final String email;
    private final String paymentMethod;

    public CustomerFormData(
            String name,
            String address,
            String phoneNumber,
            String email,
            String paymentMethod
    ) {
        this.name = name;
        this.address = address;
        this.phoneNumber = phoneNumber;
        this.email = email;
        this.paymentMethod = paymentMethod;
    }

    public String getName() {
        return name;
    }

    public String getAddress() {
        return address;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public String getEmail() {
        return email;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }
}
