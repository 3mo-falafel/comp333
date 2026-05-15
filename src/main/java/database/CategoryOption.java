package database;

public class CategoryOption {
    private final int categoryId;
    private final String categoryName;

    public CategoryOption(int categoryId, String categoryName) {
        this.categoryId = categoryId;
        this.categoryName = categoryName;
    }

    public int getCategoryId() {
        return categoryId;
    }

    @Override
    public String toString() {
        return categoryName;
    }
}
