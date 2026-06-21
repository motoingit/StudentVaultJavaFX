package com.studentvault;

import com.studentvault.dao.DatabaseManager;
import com.studentvault.util.AppConstants;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/**
 * JavaFX Application class for Student Vault.
 *
 * <p>In the final application this class is responsible for:
 * <ul>
 *   <li>Initialising the {@code DatabaseManager} on startup</li>
 *   <li>Loading the root FXML scene</li>
 *   <li>Applying the saved theme (dark / light)</li>
 *   <li>Releasing all resources on shutdown via {@link #stop()}</li>
 * </ul>
 *
 * <p>Currently (Milestone 0) it renders a simple placeholder screen to
 * confirm that JavaFX + Maven are wired correctly before any DB code is added.
 */
public class App extends Application {

    // ── Stage kept as a field so controllers can resize / re-title it ─────────
    private Stage primaryStage;

    // ── Called by JavaFX after the toolkit is initialised ─────────────────────
    @Override
    public void start(Stage stage) {
        // ── Boot the database (creates directories + schema on first run) ─────
        DatabaseManager.getInstance().initialise();
        this.primaryStage = stage;

        // ── Placeholder scene (replaced in Milestone 3) ───────────────────────
        Label title = new Label("🎓 Student Vault");
        title.setStyle("-fx-font-size: 28px; -fx-font-weight: bold; -fx-text-fill: #6C63FF;");

        Label subtitle = new Label("Milestone 0 — Maven + JavaFX + SQLite verified ✅");
        subtitle.setStyle("-fx-font-size: 14px; -fx-text-fill: #9090C0;");

        Label dbPath = new Label("DB: " + AppConstants.DB_PATH.toAbsolutePath());
        dbPath.setStyle("-fx-font-size: 11px; -fx-text-fill: #606090; -fx-font-family: monospace;");

        VBox root = new VBox(12, title, subtitle, dbPath);
        root.setAlignment(Pos.CENTER);
        root.setPadding(new Insets(40));
        root.setStyle("-fx-background-color: #1A1A2E;");

        Scene scene = new Scene(root, 800, 520);

        stage.setTitle("Student Vault");
        stage.setMinWidth(640);
        stage.setMinHeight(400);
        stage.setScene(scene);
        stage.show();
    }

    /**
     * Called by JavaFX when the application is closing.
     *
     * <p>Place all resource-cleanup here (DB connection close, unsaved state
     * flush, etc.). This is the Java equivalent of a destructor — guaranteed
     * to be called even if the user clicks the window's X button.
     */
    @Override
    public void stop() {
        DatabaseManager.getInstance().close();
        System.out.println("[App] Shutdown complete.");
    }
}
