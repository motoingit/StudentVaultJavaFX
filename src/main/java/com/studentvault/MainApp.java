package com.studentvault;

/**
 * Application entry point.
 *
 * <p>This class is intentionally a plain Java class (it does NOT extend
 * {@link javafx.application.Application}). This is the standard Maven/classpath
 * workaround: if the main class itself extends Application, the JVM checks for
 * the JavaFX runtime before {@code main()} is called, which can throw
 * "JavaFX runtime components are missing" on some setups.
 *
 * <p>By delegating to {@link App#launch}, we let JavaFX initialise itself
 * properly via the plugin's module configuration.
 */
public class MainApp {

    public static void main(String[] args) {
        App.launch(App.class, args);
    }
}
