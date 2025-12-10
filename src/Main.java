import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.net.URL;

public class Main extends Application {

    @Override
    public void start(Stage stage) {
        try {
            // Vérifie si le FXML est trouvé
            URL fxmlLocation = getClass().getResource("UI/main.fxml");
            if (fxmlLocation == null) {
                throw new RuntimeException("Impossible de trouver le fichier FXML : /UI/main.fxml");
            }

            FXMLLoader loader = new FXMLLoader(fxmlLocation);
            Scene scene = new Scene(loader.load());
            stage.setScene(scene);
            stage.setTitle("Simulation Aéroport");
            stage.show();

        } catch (Exception e) {
            e.printStackTrace();
            // Message d'erreur plus clair
            System.err.println("Erreur lors du chargement de l'application : " + e.getMessage());
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
