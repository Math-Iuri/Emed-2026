package com.emed;

import com.emed.config.DBConfig;
import com.emed.service.AuthService;
import jakarta.persistence.EntityManagerFactory;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class Emed extends Application {

    private static EntityManagerFactory emf;

    public static void main(String[] args) {
        // Inicializa EntityManagerFactory antes de qualquer operação
        emf = DBConfig.criarEntityManagerFactory();

        // Garante que o usuário admin exista antes de abrir a UI
        AuthService authService = new AuthService(emf);
        authService.criarAdminSeNaoExistir();

        // Lança a aplicação JavaFX
        launch(args);

        // Ao finalizar, fecha o EMF
        DBConfig.fecharEntityManagerFactory();
    }

    @Override
    public void start(Stage primaryStage) throws Exception {
        FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/login.fxml"));
        Parent root = loader.load();
        primaryStage.setTitle("E_MED - Login");
        Scene cena = new Scene(root);
        primaryStage.setScene(cena);
        primaryStage.setResizable(false);
        primaryStage.show();
    }
}
