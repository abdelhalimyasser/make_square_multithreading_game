package edu.fcai.os2.make_square_multithreading_game.ui;

import java.io.IOException;
import java.net.URL;
import java.util.Objects;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Rectangle2D;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.paint.Color;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.StageStyle;

/**
 * JavaFX {@link Application} entry point for Make a Square.
 *
 * <p>Loads {@code main.fxml} and {@code styles.css}, configures a cross-platform
 * {@link StageStyle#UNDECORATED} stage with 8-direction resizing via {@link WindowResizeHelper},
 * and guarantees solver thread-pool shutdown inside {@link #stop()}.
 */
public class MakeSquareApplication extends Application {

    private static final double DEFAULT_WIDTH = 1240.0;
    private static final double DEFAULT_HEIGHT = 780.0;
    private static final double MIN_WIDTH = 1024.0;
    private static final double MIN_HEIGHT = 680.0;

    private MakeSquareController controller;

    /**
     * Explicit public constructor required by the JavaFX launcher.
     */
    public MakeSquareApplication() {
    }

    @Override
    public void start(Stage stage) throws IOException {
        URL fxmlUrl = Objects.requireNonNull(
                MakeSquareApplication.class.getResource("main.fxml"),
                "Missing FXML resource: main.fxml");
        URL cssUrl = Objects.requireNonNull(
                MakeSquareApplication.class.getResource("styles.css"),
                "Missing CSS resource: styles.css");

        FXMLLoader fxmlLoader = new FXMLLoader(fxmlUrl);
        Parent root = fxmlLoader.load();
        this.controller = fxmlLoader.getController();

        Rectangle2D visualBounds = Screen.getPrimary().getVisualBounds();
        double initialWidth = Math.max(MIN_WIDTH, Math.min(DEFAULT_WIDTH, visualBounds.getWidth() - 48.0));
        double initialHeight = Math.max(MIN_HEIGHT, Math.min(DEFAULT_HEIGHT, visualBounds.getHeight() - 48.0));
        if (visualBounds.getWidth() < MIN_WIDTH) {
            initialWidth = visualBounds.getWidth();
        }
        if (visualBounds.getHeight() < MIN_HEIGHT) {
            initialHeight = visualBounds.getHeight();
        }

        Scene scene = new Scene(root, initialWidth, initialHeight, Color.web("#141416"));
        scene.getStylesheets().add(cssUrl.toExternalForm());

        stage.initStyle(StageStyle.UNDECORATED);
        stage.setTitle("Make a Square");
        stage.setMinWidth(MIN_WIDTH);
        stage.setMinHeight(MIN_HEIGHT);
        stage.setScene(scene);

        WindowResizeHelper resizeHelper = WindowResizeHelper.install(stage, scene, MIN_WIDTH, MIN_HEIGHT);
        if (this.controller != null) {
            this.controller.attachStage(stage, resizeHelper);
        }

        stage.setOnCloseRequest(event -> {
            if (this.controller != null) {
                this.controller.shutdown();
            }
        });

        double centerX = visualBounds.getMinX() + Math.max(0.0, (visualBounds.getWidth() - initialWidth) / 2.0);
        double centerY = visualBounds.getMinY() + Math.max(0.0, (visualBounds.getHeight() - initialHeight) / 2.0);
        stage.setX(centerX);
        stage.setY(centerY);

        stage.show();
    }

    @Override
    public void stop() {
        if (this.controller != null) {
            this.controller.shutdown();
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
