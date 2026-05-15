package database;

public class BranchOption {
    private final int branchId;
    private final String branchName;
    private final String branchLocation;

    public BranchOption(int branchId, String branchName, String branchLocation) {
        this.branchId = branchId;
        this.branchName = branchName;
        this.branchLocation = branchLocation;
    }

    public int getBranchId() {
        return branchId;
    }

    public String getBranchName() {
        return branchName;
    }

    @Override
    public String toString() {
        return branchName + " - " + branchLocation;
    }
}
