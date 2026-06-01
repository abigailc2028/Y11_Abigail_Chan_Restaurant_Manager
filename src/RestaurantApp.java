import java.sql.*;
import java.time.LocalDate;
import java.util.Scanner;

public class RestaurantApp {
    private static final String DB_URL = "jdbc:sqlite:identifier.sqlite";
    private static final Scanner scanner = new Scanner(System.in);

    public static void main(String[] args) {
        boolean running = true;
        while (running) {
            System.out.println("\n==============================================");
            System.out.println("             RESTAURANT MANAGEMENT               ");
            System.out.println("==============================================");
            System.out.println("1. Register New Ingredient");
            System.out.println("2. Add New Menu Dish & Recipe");
            System.out.println("3. Record Customer Sale");
            System.out.println("4. View Inventory");
            System.out.println("5. Financial Report By Month");
            System.out.println("6. Top 3 Dishes");
            System.out.println("7. Remove Dish Item From Menu List");
            System.out.println("8. Restock Existing Ingredients");
            System.out.println("0. End Session");
            System.out.print("Select option: ");

            String choice = scanner.nextLine().trim();

            switch (choice) {
                case "1":
                    registerIngredient();
                    break;
                case "2":
                    addDishAndRecipe();
                    break;
                case "3":
                    recordSale();
                    break;
                case "4":
                    viewInventory();
                    break;
                case "5":
                    viewMonthlyReports();
                    break;
                case "6":
                    viewTopThreeDishes();
                    break;
                case "7":
                    deleteDish();
                    break;
                case "8":
                    restockIngredient();
                    break;
                case "0":
                    System.out.println("Terminating session ... Goodbye!");
                    running = false;
                    break;
                default:
                    System.out.println("Error: Invalid Choice. Please input a choice matching the dashboard options.");
                    break;
            }
        }
    }

    private static Connection getConnection() throws SQLException {
        try {
            Class.forName("org.sqlite.JDBC");
        } catch (ClassNotFoundException e) {
            System.out.println("JDBC Driver framework missing: " + e.getMessage());
        }
        return DriverManager.getConnection(DB_URL);
    }

    // function 1: Add new ingredient
    private static void registerIngredient() {
        System.out.println("\n--- Register New Ingredient ---");
        try {
            System.out.print("Enter Ingredient Name (e.g., Flour, Buns): ");
            String name = scanner.nextLine().trim();
            if (name.isEmpty()) {
                System.out.println("Error: Name cannot be blank.");
                return;
            }

            if (ingredientExists(name)) {
                System.out.println("Error: Ingredient already exists. Use the update function instead.");
                return;
            }

            System.out.print("Enter Measurement Unit (e.g., kg, units): ");
            String unit_type = scanner.nextLine().trim();
            System.out.print("Enter Initial Stock Volume: ");
            double stock = Double.parseDouble(scanner.nextLine());

            if (stock < 0) {
                System.out.println("Error: Starting quantities cannot be below zero.");
                return;
            }

            String sql = "INSERT INTO Ingredients (name, unit_type, stock_level) VALUES (?, ?, ?)";
            try (Connection conn = getConnection(); PreparedStatement pstmt = conn.prepareStatement(sql)) {
                pstmt.setString(1, name);
                pstmt.setString(2, unit_type);
                pstmt.setDouble(3, stock);
                pstmt.executeUpdate();
                System.out.println("Success: Brand new ingredient added to database.");
            }
        } catch (NumberFormatException e) {
            System.out.println("Error: Numeric field configuration failure. Input strings rejected.");
        } catch (SQLException e) {
            System.out.println("Database transmission error: " + e.getMessage());
        }
    }

    // function 2: Add dish
    private static void addDishAndRecipe() {
        System.out.println("\n--- Add New Dish & Recipe ---");
        try {
            System.out.print("Enter New Menu Item Name: ");
            String dish_name = scanner.nextLine().trim();
            if (dish_name.isEmpty()) return;

            System.out.print("Price of Dish ($): ");
            double price = Double.parseDouble(scanner.nextLine());
            if (price <= 0) {
                System.out.println("Error: Cost of dish must be above $0.00.");
                return;
            }

            String insertDishSql = "INSERT INTO Dishes (dish_name, price) VALUES (?, ?)";
            try (Connection conn = getConnection();
                 PreparedStatement pstmt = conn.prepareStatement(insertDishSql, Statement.RETURN_GENERATED_KEYS)) {
                pstmt.setString(1, dish_name);
                pstmt.setDouble(2, price);
                pstmt.executeUpdate();

                int generatedDishId = -1;
                try (ResultSet rs = pstmt.getGeneratedKeys()) {
                    if (rs.next()) {
                        generatedDishId = rs.getInt(1);
                    }
                }

                System.out.println("Dish is created. Please list the ingredients needed.");
                boolean assemblingRecipe = true;

                while (assemblingRecipe) {
                    System.out.print(" Ingredient ID (or enter '0' to close recipe): ");
                    int ingredientId = Integer.parseInt(scanner.nextLine());
                    if (ingredientId == 0) {
                        assemblingRecipe = false;
                        continue;
                    }

                    if (!isValidIngredientId(ingredientId)) {
                        System.out.println("Ingredient ID not found. Please add the ingredient first.");
                        continue;
                    }

                    System.out.print("Quantity needed for one portion: ");
                    double quantityNeeded = Double.parseDouble(scanner.nextLine());
                    if (quantityNeeded <= 0) {
                        System.out.println("Error: Required portions must be positive.");
                        continue;
                    }

                    String recipeSql = "INSERT INTO Recipes (dish_id, ingredient_id, quantity_needed) VALUES (?, ?, ?)";
                    try (PreparedStatement recipePstmt = conn.prepareStatement(recipeSql)) {
                        recipePstmt.setInt(1, generatedDishId);
                        recipePstmt.setInt(2, ingredientId);
                        recipePstmt.setDouble(3, quantityNeeded);
                        recipePstmt.executeUpdate();
                        System.out.println("Recipe is successfully created.");
                    }
                }
                System.out.println("Success!");
            }
        } catch (NumberFormatException e) {
            System.out.println("Error: Parsing anomaly detected. Check digit parameters.");
        } catch (SQLException e) {
            System.out.println("Database linkage integrity constraint fault: " + e.getMessage());
        }
    }

    // function 3: record sale
    private static void recordSale() {
        System.out.println("\n--- Record Sale ---");
        try {
            System.out.print("Enter Dish ID sold: ");
            int dishId = Integer.parseInt(scanner.nextLine());

            if (!isValidDishId(dishId)) {
                System.out.println("Error: record not found");
                return;
            }

            System.out.print("Enter Volume Quantity Sold: ");
            int quantitySold = Integer.parseInt(scanner.nextLine());
            if (quantitySold <= 0) {
                System.out.println("Error: Quantities must be positive.");
                return;
            }

            if (!hasSufficientInventory(dishId, quantitySold)) {
                System.out.println("Error: stock insufficient");
                return;
            }

            deductInventoryStock(dishId, quantitySold);

            String currentIsoDate = LocalDate.now().toString();
            String insertSaleSql = "INSERT INTO Sales_History (dish_id, quantity_sold, sale_date) VALUES (?, ?, ?)";

            try (Connection conn = getConnection(); PreparedStatement pstmt = conn.prepareStatement(insertSaleSql)) {
                pstmt.setInt(1, dishId);
                pstmt.setInt(2, quantitySold);
                pstmt.setString(3, currentIsoDate);
                pstmt.executeUpdate();
                System.out.println("Success: Sale is recorded.");
            }
        } catch (NumberFormatException e) {
            System.out.println("Error: Non-numeric payload typed.");
        } catch (SQLException e) {
            System.out.println("Relational transaction exception generated: " + e.getMessage());
        }
    }

    // function 4: view inventory stock
    private static void viewInventory() {
        System.out.println("\n--- View Inventory ---");
        String sql = "SELECT * FROM Ingredients";
        try (Connection conn = getConnection(); Statement stmt = conn.createStatement(); ResultSet rs = stmt.executeQuery(sql)) {
            boolean recordsFound = false;
            while (rs.next()) {
                recordsFound = true;
                int id = rs.getInt("ingredient_id");
                String name = rs.getString("name");
                double stock = rs.getDouble("stock_level");
                String unit_type = rs.getString("unit_type");

                if (stock <= 5.0) {
                    System.out.println("⚠️ [" + id + "] " + name + ": " + stock + " " + unit_type + " ⚠️");
                } else {
                    System.out.println("[" + id + "] " + name + ": " + stock + " " + unit_type + ".");
                }
            }
            if (!recordsFound) System.out.println("No materials logged inside inventory tracking registries.");
        } catch (SQLException e) {
            System.out.println("Error reading structural records: " + e.getMessage());
        }
    }

    // function 5: Finnancial Reports
    private static void viewMonthlyReports() {
        System.out.println("\n--- Financial Report by Month ---");
        System.out.print("Enter month code (e.g., '03' for March, or '2026-03'): ");
        String monthInput = scanner.nextLine().trim();

        if (monthInput.isEmpty()) return;

        if (monthInput.length() == 1) {
            monthInput = "0" + monthInput;
        }

        String reportSql = "SELECT SUM(s.quantity_sold * d.price) AS total_gross " +
                "FROM Sales_History s JOIN Dishes d ON s.dish_id = d.dish_id " +
                "WHERE strftime('%m', s.sale_date) = ? OR strftime('%Y-%m', s.sale_date) = ?";

        try (Connection conn = getConnection(); PreparedStatement pstmt = conn.prepareStatement(reportSql)) {
            pstmt.setString(1, monthInput);
            pstmt.setString(2, monthInput);

            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    double grandTotal = rs.getDouble("total_gross");
                    if (rs.wasNull() || grandTotal == 0.0) {
                        System.out.println("No records found for this period.");
                        System.out.println("Total Daily Revenue: $0.00");
                    } else {
                        double roundedValue = Math.round(grandTotal * 100.0) / 100.0;
                        System.out.println("Total Daily Revenue: $" + String.format("%.2f", roundedValue));
                    }
                }
            }
        } catch (SQLException e) {
            System.out.println("Exception computed during financial tracking: " + e.getMessage());
        }
    }

    // function 6: Top 3 Dishes
    private static void viewTopThreeDishes() {
        System.out.println("\n--- Top 3 Dishes ---");
        String topThreeSql = "SELECT d.dish_name, COUNT(s.sale_id) AS total_orders " +
                "FROM Sales_History s JOIN Dishes d ON s.dish_id = d.dish_id " +
                "GROUP BY d.dish_id ORDER BY total_orders DESC LIMIT 3";

        try (Connection conn = getConnection(); Statement stmt = conn.createStatement(); ResultSet rs = stmt.executeQuery(topThreeSql)) {
            int rank = 1;
            boolean entriesExist = false;
            while (rs.next()) {
                entriesExist = true;
                System.out.println("Rank " + rank + " -> Name: " + rs.getString("dish_name") + " (Total Orders: " + rs.getInt("total_orders") + ")");
                rank++;
            }
            if (!entriesExist) {
                System.out.println("No records available.");
            }
        } catch (SQLException e) {
            System.out.println("Error extracting history analytics: " + e.getMessage());
        }
    }
    // function 7: Remove a dish
    private static void deleteDish() {
        System.out.println("\n--- Remove Dish Item From Menu List ---");
        try {
            System.out.print("Enter Target Dish ID for removal: ");
            int dishId = Integer.parseInt(scanner.nextLine());

            if (!isValidDishId(dishId)) {
                System.out.println("Error: Specified dish reference does not exist.");
                return;
            }

            if (isDishLinkedToSales(dishId)) {
                System.out.println("Action cannot be done. Dish has already been sold.");
                return;
            }

            try (Connection conn = getConnection()) {
                String cleanRecipeSql = "DELETE FROM Recipes WHERE dish_id = ?";
                try (PreparedStatement pstmt1 = conn.prepareStatement(cleanRecipeSql)) {
                    pstmt1.setInt(1, dishId);
                    pstmt1.executeUpdate();
                }

                String cleanDishSql = "DELETE FROM Dishes WHERE dish_id = ?";
                try (PreparedStatement pstmt2 = conn.prepareStatement(cleanDishSql)) {
                    pstmt2.setInt(1, dishId);
                    pstmt2.executeUpdate();
                }
                System.out.println("Success: Dish has been removed.");
            }
        } catch (NumberFormatException e) {
            System.out.println("Error: Number conversion failed.");
        } catch (SQLException e) {
            System.out.println("Database execution abort: " + e.getMessage());
        }
    }

    // function 8: Restock ingredients
    private static void restockIngredient() {
        System.out.println("\n--- Restock Existing Ingredients ---");
        try {
            System.out.print("Ingredient ID: ");
            int ingId = Integer.parseInt(scanner.nextLine());

            if (!isValidIngredientId(ingId)) {
                System.out.println("Error: Target code mapping missing.");
                return;
            }

            System.out.print("Enter volume units to add: ");
            double addition = Double.parseDouble(scanner.nextLine());
            if (addition <= 0) {
                System.out.println("Error: Additions must be positive numeric values.");
                return;
            }

            String sql = "UPDATE Ingredients SET stock_level = stock_level + ? WHERE ingredient_id = ?";
            try (Connection conn = getConnection(); PreparedStatement pstmt = conn.prepareStatement(sql)) {
                pstmt.setDouble(1, addition);
                pstmt.setInt(2, ingId);
                pstmt.executeUpdate();
                System.out.println("Success: Inventory is updated.");
            }
        } catch (NumberFormatException e) {
            System.out.println("Error: Invalid inputs entered.");
        } catch (SQLException e) {
            System.out.println("Stock update failed: " + e.getMessage());
        }
    }

    private static boolean ingredientExists(String name) {
        String sql = "SELECT 1 FROM Ingredients WHERE LOWER(name) = LOWER(?)";
        try (Connection conn = getConnection(); PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, name);
            try (ResultSet rs = pstmt.executeQuery()) { return rs.next(); }
        } catch (SQLException e) { return false; }
    }

    private static boolean isValidIngredientId(int id) {
        String sql = "SELECT 1 FROM Ingredients WHERE ingredient_id = ?";
        try (Connection conn = getConnection(); PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, id);
            try (ResultSet rs = pstmt.executeQuery()) { return rs.next(); }
        } catch (SQLException e) { return false; }
    }

    private static boolean isValidDishId(int id) {
        String sql = "SELECT 1 FROM Dishes WHERE dish_id = ?";
        try (Connection conn = getConnection(); PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, id);
            try (ResultSet rs = pstmt.executeQuery()) { return rs.next(); }
        } catch (SQLException e) { return false; }
    }

    private static boolean isDishLinkedToSales(int dishId) {
        String sql = "SELECT 1 FROM Sales_History WHERE dish_id = ? LIMIT 1";
        try (Connection conn = getConnection(); PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, dishId);
            try (ResultSet rs = pstmt.executeQuery()) { return rs.next(); }
        } catch (SQLException e) { return false; }
    }

    private static boolean hasSufficientInventory(int dishId, int quantitySold) {
        String sql = "SELECT r.ingredient_id, r.quantity_needed, i.stock_level " +
                "FROM Recipes r JOIN Ingredients i ON r.ingredient_id = i.ingredient_id " +
                "WHERE r.dish_id = ?";
        try (Connection conn = getConnection(); PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, dishId);
            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    double neededTotal = rs.getDouble("quantity_needed") * quantitySold;
                    double currentStock = rs.getDouble("stock_level");
                    if (currentStock < neededTotal) {
                        return false;
                    }
                }
            }
        } catch (SQLException e) {
            return false;
        }
        return true;
    }

    private static void deductInventoryStock(int dishId, int quantitySold) {
        String sql = "SELECT ingredient_id, quantity_needed FROM Recipes WHERE dish_id = ?";
        String updateSql = "UPDATE Ingredients SET stock_level = stock_level - ? WHERE ingredient_id = ?";

        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, dishId);
            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    int ingId = rs.getInt("ingredient_id");
                    double deductionAmount = rs.getDouble("quantity_needed") * quantitySold;

                    try (PreparedStatement updatePstmt = conn.prepareStatement(updateSql)) {
                        updatePstmt.setDouble(1, deductionAmount);
                        updatePstmt.setInt(2, ingId);
                        updatePstmt.executeUpdate();
                    }
                }
            }
        } catch (SQLException e) {
            System.out.println("Critical error running internal stock reduction sequences: " + e.getMessage());
        }
    }
}