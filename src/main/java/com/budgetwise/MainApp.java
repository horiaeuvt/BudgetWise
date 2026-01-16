package com.budgetwise;

import javafx.application.Application;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.chart.PieChart;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.util.Duration;
import javafx.animation.FadeTransition;
import javafx.animation.TranslateTransition;

import java.io.*;
import java.net.Socket;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

import com.budgetwise.model.Transaction;
import com.budgetwise.storage.DatabaseStorage;
import com.budgetwise.storage.FileStorageService;
import com.budgetwise.exception.BudgetLimitException;
import com.budgetwise.exception.InvalidTransactionException;

public class MainApp extends Application {

    private double xOffset = 0;
    private double yOffset = 0;
    private Stage primaryStage;
    private BorderPane rootLayout;

    private int currentUserId = -1;
    private String currentUsername = "";
    private String currentUserRole = "USER";

    private Socket socket;
    private ObjectOutputStream out;
    private ObjectInputStream in;

    private final FileStorageService fileService = new FileStorageService();
    private final ObservableList<String> categories = FXCollections.observableArrayList(
            "Food", "Transport", "Utilities", "Entertainment", "Rent", "Health", "Shopping", "Other"
    );

    public static void main(String[] args) {
        launch(args);
    }

    @Override
    public void start(Stage stage) {
        this.primaryStage = stage;
        DatabaseStorage.initialize();
        connectToServer();
        showLoginScreen();
    }

    private void connectToServer() {
        try {
            socket = new Socket("localhost", 8080);
            out = new ObjectOutputStream(socket.getOutputStream());
            in = new ObjectInputStream(socket.getInputStream());
            System.out.println("Connected to BudgetServer.");
        } catch (IOException e) {
            System.out.println("Server connection failed. Running in Offline Mode.");
        }
    }

    // ==============================================================================================
    // 1. ADMIN PANEL
    // ==============================================================================================

    public static class AdminUser {
        private int id;
        private String username;
        private String password;
        private String fullName;
        private String role;

        public AdminUser(int id, String u, String p, String f, String r) {
            this.id = id; this.username = u; this.password = p; this.fullName = f; this.role = r;
        }
        public int getId() { return id; }
        public String getUsername() { return username; }
        public String getPassword() { return password; }
        public String getFullName() { return fullName; }
        public String getRole() { return role; }
    }

    private void showAdminPanel() {
        BorderPane root = new BorderPane();
        root.getStyleClass().add("root");
        setupWindowDrag(root);

        // --- Header ---
        HBox header = new HBox(20);
        header.setPadding(new Insets(20));
        header.setAlignment(Pos.CENTER_LEFT);

        Label title = new Label("ADMINISTRATOR PANEL");
        title.getStyleClass().add("h1");
        title.setStyle("-fx-text-fill: #FFD700;");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Button btnLogout = new Button("Logout");
        btnLogout.setStyle("-fx-background-color: #FF6584; -fx-text-fill: white;");
        btnLogout.setOnAction(e -> { currentUserId = -1; showLoginScreen(); });

        header.getChildren().addAll(title, spacer, btnLogout);
        root.setTop(header);

        // --- Table ---
        TableView<AdminUser> table = new TableView<>();

        TableColumn<AdminUser, Integer> idCol = new TableColumn<>("ID");
        idCol.setCellValueFactory(new PropertyValueFactory<>("id"));

        TableColumn<AdminUser, String> userCol = new TableColumn<>("Username");
        userCol.setCellValueFactory(new PropertyValueFactory<>("username"));

        TableColumn<AdminUser, String> passCol = new TableColumn<>("Password");
        passCol.setCellValueFactory(new PropertyValueFactory<>("password"));
        // Mask password
        passCol.setCellFactory(column -> new TableCell<AdminUser, String>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) { setText(null); }
                else { setText("****"); }
            }
        });

        TableColumn<AdminUser, String> nameCol = new TableColumn<>("Full Name");
        nameCol.setCellValueFactory(new PropertyValueFactory<>("fullName"));

        TableColumn<AdminUser, String> roleCol = new TableColumn<>("Role");
        roleCol.setCellValueFactory(new PropertyValueFactory<>("role"));

        // Delete Button Column
        TableColumn<AdminUser, Void> actionCol = new TableColumn<>("Action");
        actionCol.setCellFactory(param -> new TableCell<>() {
            private final Button btn = new Button("Delete");
            {
                btn.setStyle("-fx-background-color: #FF4444; -fx-text-fill: white; -fx-font-size: 10px;");
                btn.setOnAction(event -> {
                    AdminUser user = getTableView().getItems().get(getIndex());
                    if (user.getId() == currentUserId) {
                        Alert a = new Alert(Alert.AlertType.ERROR, "You cannot delete yourself!");
                        a.show();
                    } else {
                        DatabaseStorage.deleteUser(user.getId());
                        getTableView().getItems().remove(user);
                    }
                });
            }
            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                setGraphic(empty ? null : btn);
            }
        });

        table.getColumns().addAll(idCol, userCol, passCol, nameCol, roleCol, actionCol);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);

        // Load Data
        refreshAdminTable(table);

        // --- Create User Form ---
        HBox formBox = new HBox(10);
        formBox.setAlignment(Pos.CENTER);
        formBox.setPadding(new Insets(10));
        formBox.getStyleClass().add("glass-pane");

        TextField uField = new TextField(); uField.setPromptText("New Username");
        TextField pField = new TextField(); pField.setPromptText("Password");
        TextField nField = new TextField(); nField.setPromptText("Full Name");
        ComboBox<String> rBox = new ComboBox<>(FXCollections.observableArrayList("USER", "ADMIN"));
        rBox.setValue("USER");

        Button btnAdd = new Button("Create User");
        btnAdd.getStyleClass().add("action-button");
        btnAdd.setOnAction(e -> {
            if(!uField.getText().isEmpty() && !pField.getText().isEmpty()) {
                DatabaseStorage.registerUser(uField.getText(), pField.getText(), nField.getText(), rBox.getValue());
                refreshAdminTable(table);
                uField.clear(); pField.clear(); nField.clear();
            }
        });

        formBox.getChildren().addAll(uField, pField, nField, rBox, btnAdd);

        // Layout
        VBox centerBox = new VBox(20);
        centerBox.setPadding(new Insets(20));
        centerBox.getChildren().addAll(table, formBox);

        root.setCenter(centerBox);
        applyScene(root, 900, 600);
    }

    private void refreshAdminTable(TableView<AdminUser> table) {
        table.getItems().clear();
        List<String> rawUsers = DatabaseStorage.getAllUsersRaw();
        for(String line : rawUsers) {
            String[] parts = line.split("\\|");
            if(parts.length >= 5) {
                table.getItems().add(new AdminUser(
                        Integer.parseInt(parts[0]), parts[1], parts[2], parts[3], parts[4]
                ));
            }
        }
    }

    // ==============================================================================================
    // 2. DASHBOARD LOGIC
    // ==============================================================================================

    private void showDashboardScreen() {
        rootLayout = new BorderPane();
        rootLayout.getStyleClass().add("root");
        setupWindowDrag(rootLayout);
        rootLayout.setLeft(createSidebar());

        loadDashboardView();

        applyScene(rootLayout, 1100, 800);
        FadeTransition ft = new FadeTransition(Duration.millis(800), rootLayout);
        ft.setFromValue(0); ft.setToValue(1); ft.play();
    }

    private void loadDashboardView() {
        VBox content = new VBox(15);
        content.setPadding(new Insets(30));

        // Header
        String dateString = LocalDate.now().format(DateTimeFormatter.ofPattern("dd MMMM", java.util.Locale.ENGLISH));
        String displayName = DatabaseStorage.getFullName(currentUserId);
        Label lblHeader = new Label("Welcome, " + displayName + ", today is " + dateString);
        lblHeader.getStyleClass().add("h1");

        // Fetch Data
        double spent = DatabaseStorage.getMonthlySpent(currentUserId);
        double budget = DatabaseStorage.getBudget(currentUserId);
        double goal = DatabaseStorage.getGoal(currentUserId);
        double remaining = budget - spent;

        // Layout
        HBox mainArea = new HBox(20);

        // LEFT COLUMN
        VBox leftColumn = new VBox(15);
        leftColumn.setPrefWidth(500);

        VBox spentCard = createStatCard("Spent (This Month)", String.format("%.2f RON", spent), "#FF6584");
        spentCard.setMaxWidth(Double.MAX_VALUE);

        VBox chartPane = new VBox(10);
        chartPane.getStyleClass().add("glass-pane");
        chartPane.setPadding(new Insets(20));
        chartPane.setPrefWidth(500);

        Label chartTitle = new Label("Monthly Breakdown");
        chartTitle.getStyleClass().add("h2");
        PieChart pieChart = new PieChart();
        pieChart.setLegendVisible(true);
        pieChart.setLabelsVisible(false);
        updatePieChart(pieChart);
        chartPane.getChildren().addAll(chartTitle, pieChart);

        leftColumn.getChildren().addAll(spentCard, chartPane);


        // RIGHT COLUMN
        VBox rightColumn = new VBox(15);
        rightColumn.setPrefWidth(350);

        VBox remainingCard = createStatCard("Remaining Budget", String.format("%.2f RON", remaining), remaining < 0 ? "#FF0000" : "#6C63FF");
        VBox goalCard = createGoalCard("Savings Goal", goal, budget, spent);
        VBox quickAdd = createQuickAddForm();
        VBox recentActivity = createRecentActivityList();

        rightColumn.getChildren().addAll(remainingCard, goalCard, quickAdd, recentActivity);

        mainArea.getChildren().addAll(leftColumn, rightColumn);
        content.getChildren().addAll(lblHeader, mainArea);
        rootLayout.setCenter(content);
    }

    // --- WIDGET HELPERS ---
    private VBox createGoalCard(String title, double goal, double budget, double spent) {
        VBox card = new VBox(10);
        card.getStyleClass().add("glass-pane");
        card.setPadding(new Insets(20));
        Label lblTitle = new Label(title);
        lblTitle.getStyleClass().add("card-label");
        Label lblVal = new Label(String.format("Goal: %.0f", goal));
        lblVal.getStyleClass().add("card-value");
        lblVal.setStyle("-fx-font-size: 16px;");

        double pct = DatabaseStorage.getSavingsPercent(currentUserId);
        double monthlySavingsTarget = budget * (pct / 100.0);
        double monthlySpendable = budget - monthlySavingsTarget;
        double dailyLimit = monthlySpendable / 30.0;

        Label lblGreen = new Label(String.format("Daily Limit (Saving %.0f%%): %.0f RON", pct, dailyLimit));
        lblGreen.setStyle("-fx-text-fill: #00FF7F; -fx-font-size: 11px; -fx-font-weight: bold;");

        card.getChildren().addAll(lblTitle, lblVal, lblGreen);
        return card;
    }

    private VBox createStatCard(String title, String value, String colorHex) {
        VBox card = new VBox(10);
        card.getStyleClass().add("glass-pane");
        card.setPadding(new Insets(20));
        card.setMinWidth(200);
        Region accent = new Region();
        accent.setPrefSize(30, 4);
        accent.setStyle("-fx-background-color: " + colorHex + "; -fx-background-radius: 5;");
        Label lblTitle = new Label(title);
        lblTitle.getStyleClass().add("card-label");
        Label lblValue = new Label(value);
        lblValue.getStyleClass().add("card-value");
        card.getChildren().addAll(accent, lblTitle, lblValue);
        return card;
    }

    private VBox createRecentActivityList() {
        VBox box = new VBox(10);
        box.getStyleClass().add("glass-pane");
        box.setPadding(new Insets(15));
        Label title = new Label("Recent Activity");
        title.getStyleClass().add("h2");
        ListView<String> list = new ListView<>();
        list.getStyleClass().add("no-scroll-list");
        list.setPrefHeight(100);
        List<Transaction> recent = DatabaseStorage.getRecentTransactions(currentUserId, 3);
        for(Transaction t : recent) {
            list.getItems().add(t.getDate() + " | " + t.getCategory() + ": " + t.getAmount() + " RON");
        }
        box.getChildren().addAll(title, list);
        return box;
    }

    private VBox createQuickAddForm() {
        VBox addForm = new VBox(10);
        addForm.getStyleClass().add("glass-pane");
        addForm.setPadding(new Insets(20));
        Label addLabel = new Label("Add Transaction");
        addLabel.getStyleClass().add("h2");

        TextField amountField = new TextField();
        amountField.setPromptText("Amount (RON)");
        ComboBox<String> catBox = new ComboBox<>(categories);
        catBox.setPromptText("Select Category");
        catBox.setMaxWidth(Double.MAX_VALUE);

        Button btnAdd = new Button("Add Expense");
        btnAdd.getStyleClass().add("action-button");
        btnAdd.setMaxWidth(Double.MAX_VALUE);
        Label statusLabel = new Label();

        btnAdd.setOnAction(e -> {
            try {
                if (amountField.getText().isEmpty()) throw new NumberFormatException();
                double amt = Double.parseDouble(amountField.getText());
                String cat = catBox.getValue();
                if (cat == null) throw new InvalidTransactionException("Select a category");
                if (amt <= 0) throw new InvalidTransactionException("Amount must be positive");

                double currentBudget = DatabaseStorage.getBudget(currentUserId);
                double currentSpent = DatabaseStorage.getMonthlySpent(currentUserId);
                if (currentSpent + amt > currentBudget) throw new BudgetLimitException("Over Budget Limit!");

                DatabaseStorage.addTransaction(currentUserId, amt, cat, "Quick Add", "EXPENSE");
                statusLabel.setText("Added!"); statusLabel.setTextFill(Color.GREEN);
                loadDashboardView();
            } catch (BudgetLimitException ex) { statusLabel.setText(ex.getMessage()); statusLabel.setTextFill(Color.ORANGE);
            } catch (Exception ex) { statusLabel.setText(ex.getMessage()); statusLabel.setTextFill(Color.RED); }
        });

        addForm.getChildren().addAll(addLabel, amountField, catBox, btnAdd, statusLabel);
        return addForm;
    }

    // ==============================================================================================
    // 3. SAVINGS GOALS & OTHER VIEWS
    // ==============================================================================================

    private void loadSavingsView() {
        HBox mainContainer = new HBox(30);
        mainContainer.setPadding(new Insets(40));
        mainContainer.setAlignment(Pos.TOP_LEFT);

        VBox settingsPanel = new VBox(20);
        settingsPanel.getStyleClass().add("glass-pane");
        settingsPanel.setPadding(new Insets(30));
        settingsPanel.setPrefWidth(400);

        Label lblTitle = new Label("Goal Settings");
        lblTitle.getStyleClass().add("h1");

        double currentGoal = DatabaseStorage.getGoal(currentUserId);
        double currentPercent = DatabaseStorage.getSavingsPercent(currentUserId);

        Label lblTargetVal = new Label(String.format("Target: %.0f RON", currentGoal));
        lblTargetVal.setStyle("-fx-text-fill: #00FF7F; -fx-font-size: 18px; -fx-font-weight: bold;");

        TextField targetField = new TextField();
        targetField.setPromptText("New target amount...");

        Label lblSlider = new Label(String.format("Desired Monthly Saving: %.0f%%", currentPercent));
        lblSlider.setStyle("-fx-text-fill: #ddd;");

        Slider savingsSlider = new Slider(0, 35, currentPercent);
        savingsSlider.setShowTickLabels(true);
        savingsSlider.setShowTickMarks(true);
        savingsSlider.setMajorTickUnit(5);

        Button btnUpdate = new Button("Update Settings");
        btnUpdate.getStyleClass().add("action-button");
        btnUpdate.setMaxWidth(Double.MAX_VALUE);

        VBox rightPanel = new VBox(20);
        rightPanel.setPrefWidth(450);

        VBox wisdomCard = new VBox(10);
        wisdomCard.getStyleClass().add("glass-pane");
        wisdomCard.setPadding(new Insets(20));
        Label wisTitle = new Label("Daily Wisdom:");
        wisTitle.setStyle("-fx-font-weight: bold; -fx-text-fill: white;");
        Label wisText = new Label("\"Do not save what is left after spending, but spend what is left after saving.\" – Warren Buffett");
        wisText.setWrapText(true);
        wisText.setStyle("-fx-text-fill: #ccc; -fx-font-style: italic;");
        wisdomCard.getChildren().addAll(wisTitle, wisText);

        VBox strategyCard = new VBox(10);
        strategyCard.getStyleClass().add("glass-pane");
        strategyCard.setPadding(new Insets(20));
        Label stratTitle = new Label("Timeline Strategy");
        stratTitle.getStyleClass().add("h2");

        Label stratDetails = new Label();
        stratDetails.setStyle("-fx-text-fill: white;");

        Label stratResult = new Label();
        stratResult.setStyle("-fx-text-fill: #00FF7F; -fx-font-weight: bold;");

        Runnable updateTextLogic = () -> {
            double budget = DatabaseStorage.getBudget(currentUserId);
            double pct = savingsSlider.getValue();
            double monthlySave = budget * (pct / 100.0);
            double goalAmt = currentGoal;
            try { if(!targetField.getText().isEmpty()) goalAmt = Double.parseDouble(targetField.getText()); } catch(Exception e){}

            lblSlider.setText(String.format("Desired Monthly Saving: %.0f%%", pct));
            stratDetails.setText(String.format("• Saving %.0f%% means keeping %.0f RON/month.", pct, monthlySave));

            if (monthlySave <= 0) {
                stratResult.setText("• Goal will never be reached at 0%.");
                stratResult.setStyle("-fx-text-fill: #FF4444; -fx-font-weight: bold;");
            } else {
                double months = goalAmt / monthlySave;
                stratResult.setText(String.format("• Goal reached in approx. %.0f months.", months));
                stratResult.setStyle("-fx-text-fill: #00FF7F; -fx-font-weight: bold;");
            }
        };

        updateTextLogic.run();
        savingsSlider.valueProperty().addListener((obs, o, n) -> updateTextLogic.run());
        targetField.textProperty().addListener((obs, o, n) -> updateTextLogic.run());

        btnUpdate.setOnAction(e -> {
            try {
                double newTarget = currentGoal;
                if(!targetField.getText().isEmpty()) newTarget = Double.parseDouble(targetField.getText());
                DatabaseStorage.setGoal(currentUserId, newTarget, savingsSlider.getValue());
                lblTargetVal.setText(String.format("Target: %.0f RON", newTarget));
                Alert a = new Alert(Alert.AlertType.INFORMATION, "Settings Updated!");
                a.show();
            } catch (Exception ex) { }
        });

        strategyCard.getChildren().addAll(stratTitle, stratDetails, stratResult);
        rightPanel.getChildren().addAll(wisdomCard, strategyCard);
        settingsPanel.getChildren().addAll(lblTitle, lblTargetVal, targetField, lblSlider, savingsSlider, btnUpdate);
        mainContainer.getChildren().addAll(settingsPanel, rightPanel);

        rootLayout.setCenter(mainContainer);
    }

    private void loadTransactionsView() {
        VBox content = new VBox(20);
        content.setPadding(new Insets(30));
        Label title = new Label("Transactions Archive");
        title.getStyleClass().add("h1");

        TableView<Transaction> table = new TableView<>();
        TableColumn<Transaction, String> dateCol = new TableColumn<>("Date");
        dateCol.setCellValueFactory(new PropertyValueFactory<>("date"));
        TableColumn<Transaction, String> catCol = new TableColumn<>("Category");
        catCol.setCellValueFactory(new PropertyValueFactory<>("category"));
        TableColumn<Transaction, Double> amtCol = new TableColumn<>("Amount");
        amtCol.setCellValueFactory(new PropertyValueFactory<>("amount"));

        table.getColumns().addAll(dateCol, catCol, amtCol);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);

        String currentMonth = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM"));
        List<Transaction> data = DatabaseStorage.getTransactionsByMonth(currentUserId, currentMonth);
        // Process transactions in a separate thread (background processing)
        Thread transactionThread = new Thread(() -> {
            for (Transaction t : data) {
                System.out.println("Processing transaction: " + t);
            }
        });

        transactionThread.start();

        table.setItems(FXCollections.observableArrayList(data));

        ContextMenu contextMenu = new ContextMenu();
        MenuItem deleteItem = new MenuItem("Delete");
        deleteItem.setOnAction(e -> {
            Transaction selected = table.getSelectionModel().getSelectedItem();
            if (selected != null) {
                DatabaseStorage.deleteTransaction(selected.getId());
                table.getItems().remove(selected);
            }
        });
        contextMenu.getItems().add(deleteItem);
        table.setContextMenu(contextMenu);

        content.getChildren().addAll(title, table);
        rootLayout.setCenter(content);
    }

    private void loadBudgetView() {
        VBox content = new VBox(20);
        content.setPadding(new Insets(30));
        content.setAlignment(Pos.TOP_CENTER);
        Label title = new Label("Manage Monthly Budget");
        title.getStyleClass().add("h1");

        VBox card = new VBox(20);
        card.getStyleClass().add("glass-pane");
        card.setMaxWidth(500);
        card.setPadding(new Insets(40));

        Label currentLbl = new Label("Limit: " + DatabaseStorage.getBudget(currentUserId) + " RON");
        currentLbl.getStyleClass().add("h2");

        TextField newLimitField = new TextField();
        newLimitField.setPromptText("New limit (e.g. 3000)");

        Button saveBtn = new Button("Update");
        saveBtn.getStyleClass().add("action-button");
        Label status = new Label();

        saveBtn.setOnAction(e -> {
            try {
                double val = Double.parseDouble(newLimitField.getText());
                DatabaseStorage.setBudget(currentUserId, val);
                currentLbl.setText("Limit: " + val + " RON");
                status.setText("Updated!"); status.setTextFill(Color.GREEN);
            } catch (Exception ex) { status.setText("Invalid"); status.setTextFill(Color.RED); }
        });

        card.getChildren().addAll(currentLbl, newLimitField, saveBtn, status);
        content.getChildren().addAll(title, card);
        rootLayout.setCenter(content);
    }

    private VBox createSidebar() {
        VBox sidebar = new VBox(15);
        sidebar.getStyleClass().add("sidebar");
        sidebar.setPrefWidth(220);

        Label logo = new Label("Budget Wise");
        logo.getStyleClass().add("h1");
        logo.setStyle("-fx-text-fill: #6C63FF; -fx-padding: 0 0 30 0;");

        Button btnDash = createNavButton("Dashboard");
        Button btnTrans = createNavButton("Transactions");
        Button btnBudget = createNavButton("My Budget");
        Button btnSavings = createNavButton("Savings Goals");

        btnDash.setOnAction(e -> loadDashboardView());
        btnTrans.setOnAction(e -> loadTransactionsView());
        btnBudget.setOnAction(e -> loadBudgetView());
        btnSavings.setOnAction(e -> loadSavingsView());

        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);

        Button btnLogout = createNavButton("Logout");
        btnLogout.setStyle("-fx-text-fill: #FF6584;");
        btnLogout.setOnAction(e -> { currentUserId = -1; showLoginScreen(); });

        Button btnExit = createNavButton("Exit");
        btnExit.setOnAction(e -> System.exit(0));

        sidebar.getChildren().addAll(logo, btnDash, btnTrans, btnBudget, btnSavings, spacer, btnLogout, btnExit);
        return sidebar;
    }

    private Button createNavButton(String text) {
        Button btn = new Button(text);
        btn.getStyleClass().add("sidebar-button");
        btn.setMaxWidth(Double.MAX_VALUE);
        return btn;
    }

    private void updatePieChart(PieChart chart) {
        Map<String, Double> data = DatabaseStorage.getCategoryTotals(currentUserId);
        for (Map.Entry<String, Double> entry : data.entrySet()) {
            chart.getData().add(new PieChart.Data(entry.getKey(), entry.getValue()));
        }
    }

    // ==============================================================================================
    // 4. AUTHENTICATION SCREENS
    // ==============================================================================================

    private void showLoginScreen() {
        BorderPane loginRoot = new BorderPane();
        loginRoot.getStyleClass().add("root");

        VBox glassPanel = new VBox(20);
        glassPanel.getStyleClass().add("glass-pane");
        glassPanel.setMaxWidth(350);
        glassPanel.setPadding(new Insets(40));
        glassPanel.setAlignment(Pos.CENTER);

        Label title = new Label("Budget Wise");
        title.getStyleClass().add("h1");

        TextField userField = new TextField();
        userField.setPromptText("Username");
        PasswordField passField = new PasswordField();
        passField.setPromptText("Password");
        Label errorLabel = new Label("");
        errorLabel.setTextFill(Color.RED);

        Button btnLogin = new Button("Login");
        btnLogin.getStyleClass().add("action-button");
        btnLogin.setMaxWidth(Double.MAX_VALUE);

        Button btnRegister = new Button("Register New Account");
        btnRegister.setStyle("-fx-background-color: transparent; -fx-text-fill: #a0a0a0; -fx-underline: true; -fx-cursor: hand;");

        btnLogin.setOnAction(e -> {
            String u = userField.getText();
            String p = passField.getText();
            handleLogin(u, p, errorLabel, glassPanel);
        });
        btnRegister.setOnAction(e -> showRegisterScreen());

        glassPanel.getChildren().addAll(title, userField, passField, btnLogin, btnRegister, errorLabel);

        VBox centerBox = new VBox(glassPanel);
        centerBox.setAlignment(Pos.CENTER);
        loginRoot.setCenter(centerBox);
        setupWindowDrag(loginRoot);
        applyScene(loginRoot, 900, 600);
    }

    private void handleLogin(String user, String pass, Label errorLabel, VBox pane) {
        try {
            if (socket != null && socket.isConnected()) {
                out.writeObject("LOGIN:" + user + ":" + pass);
                out.flush();
                int uid = (Integer) in.readObject();
                if (uid != -1) {
                    currentUserId = uid;
                    currentUsername = user;
                    currentUserRole = (String) in.readObject();
                    if ("ADMIN".equals(currentUserRole)) showAdminPanel();
                    else showDashboardScreen();
                    return;
                }
            } else {
                int uid = DatabaseStorage.validateUser(user, pass);
                if (uid != -1) {
                    currentUserId = uid;
                    currentUsername = user;
                    currentUserRole = DatabaseStorage.getUserRole(uid);
                    if ("ADMIN".equals(currentUserRole)) showAdminPanel();
                    else showDashboardScreen();
                    return;
                }
            }
            errorLabel.setText("Invalid Credentials");
            animateShake(pane);
        } catch (Exception e) {
            e.printStackTrace();
            errorLabel.setText("Connection Error");
        }
    }

    private void showRegisterScreen() {
        BorderPane regRoot = new BorderPane();
        regRoot.getStyleClass().add("root");

        VBox glassPanel = new VBox(15);
        glassPanel.getStyleClass().add("glass-pane");
        glassPanel.setMaxWidth(400);
        glassPanel.setPadding(new Insets(30));
        glassPanel.setAlignment(Pos.CENTER);

        Label title = new Label("Create Account");
        title.getStyleClass().add("h1");

        TextField fullNameField = new TextField();
        fullNameField.setPromptText("Full Name");
        TextField userField = new TextField();
        userField.setPromptText("Username");
        PasswordField passField = new PasswordField();
        passField.setPromptText("Password");
        PasswordField confirmPassField = new PasswordField();
        confirmPassField.setPromptText("Confirm Password");

        Label errorLabel = new Label("");
        errorLabel.setTextFill(Color.RED);

        Button btnDoRegister = new Button("Sign Up");
        btnDoRegister.getStyleClass().add("action-button");
        btnDoRegister.setMaxWidth(Double.MAX_VALUE);
        Button btnBack = new Button("Back to Login");
        btnBack.setOnAction(e -> showLoginScreen());

        btnDoRegister.setOnAction(e -> {
            try {
                if(socket != null && socket.isConnected()) {
                    out.writeObject("REGISTER:" + userField.getText() + ":" + passField.getText() + ":" + fullNameField.getText());
                    out.flush();
                    if((Boolean)in.readObject()) showLoginScreen();
                    else errorLabel.setText("Taken!");
                } else {
                    if(DatabaseStorage.registerUser(userField.getText(), passField.getText(), fullNameField.getText(), "USER")) showLoginScreen();
                    else errorLabel.setText("Taken!");
                }
            } catch (Exception ex) { errorLabel.setText("Error"); }
        });

        glassPanel.getChildren().addAll(title, fullNameField, userField, passField, confirmPassField, errorLabel, btnDoRegister, btnBack);
        VBox center = new VBox(glassPanel); center.setAlignment(Pos.CENTER);
        regRoot.setCenter(center);
        setupWindowDrag(regRoot);
        applyScene(regRoot, 900, 600);
    }

    private void setupWindowDrag(Pane root) {
        root.setOnMousePressed(event -> { xOffset = event.getSceneX(); yOffset = event.getSceneY(); });
        root.setOnMouseDragged(event -> { primaryStage.setX(event.getScreenX() - xOffset); primaryStage.setY(event.getScreenY() - yOffset); });
    }

    private void applyScene(Pane root, int width, int height) {
        Scene scene = new Scene(root, width, height);
        scene.setFill(Color.TRANSPARENT);
        try { scene.getStylesheets().add(getClass().getResource("/styles.css").toExternalForm()); }
        catch (Exception e) {}
        if (primaryStage.getStyle() != StageStyle.TRANSPARENT) primaryStage.initStyle(StageStyle.TRANSPARENT);
        primaryStage.setScene(scene);
        primaryStage.show();
    }

    private void animateShake(Node node) {
        TranslateTransition tt = new TranslateTransition(Duration.millis(50), node);
        tt.setByX(10); tt.setAutoReverse(true); tt.setCycleCount(4); tt.play();
    }
}

