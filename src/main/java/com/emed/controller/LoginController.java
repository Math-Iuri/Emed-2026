package com.emed.controller;

import com.emed.model.Usuario;
import com.emed.service.AuthService;
import com.emed.service.UsuarioService;
import com.emed.util.SenhaUtil;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

public class LoginController {

    @FXML private TextField campoEmail;
    @FXML private PasswordField campoSenha;
    @FXML private Label labelMensagem;

    private final AuthService authService = new AuthService();
    private final UsuarioService usuarioService = new UsuarioService();

    public LoginController() { }

    @FXML
    public void acaoEntrar() {
        String email = safe(campoEmail.getText());
        String senha = safe(campoSenha.getText());

        if (email.isEmpty() || senha.isEmpty()) {
            labelMensagem.setStyle("-fx-text-fill:red;");
            labelMensagem.setText("Informe e-mail e senha.");
            return;
        }

        // Buscar usuário por e-mail
        Usuario u = usuarioService.buscarPorEmail(email);
        if (u == null) {
            labelMensagem.setStyle("-fx-text-fill:red;");
            labelMensagem.setText("Credenciais inválidas.");
            return;
        }

        // Verificar se usuário está ativo
        if (!Boolean.TRUE.equals(u.getAtivo())) {
            labelMensagem.setStyle("-fx-text-fill:orange;");
            labelMensagem.setText("Usuário inativo. Acesso bloqueado até reativação pelo proprietário.");
            return;
        }

        // Verificar senha 
        boolean senhaOk = SenhaUtil.verificarSenha(senha, u.getSenhaHash());
        if (!senhaOk) {
            labelMensagem.setStyle("-fx-text-fill:red;");
            labelMensagem.setText("Senha incorreta. Verifique e tente novamente.");
            return;
        }

        // Primeiro acesso solicitar troca de senha
        if (Boolean.TRUE.equals(u.getPrimeiroAcesso())) {
            Dialog<String> dialog = new Dialog<>();
            dialog.setTitle("Primeiro acesso");
            dialog.setHeaderText("Trocar senha");

            PasswordField campoSenha = new PasswordField();
            campoSenha.setPromptText("Nova senha");

            VBox box = new VBox(8, new Label("Informe nova senha:"), campoSenha);
            box.setPadding(new Insets(10));
            dialog.getDialogPane().setContent(box);
            dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

            dialog.setOnShown(e -> campoSenha.requestFocus());

            dialog.setResultConverter(btn -> btn == ButtonType.OK ? campoSenha.getText() : null);

            dialog.showAndWait().ifPresent(nova -> {
                if (nova == null || nova.trim().isEmpty()) {
                    labelMensagem.setStyle("-fx-text-fill:red;");
                    labelMensagem.setText("Senha não alterada. Login cancelado.");
                } else {
                    authService.trocarSenhaPrimeiroAcesso(u, nova.trim());
                    labelMensagem.setStyle("-fx-text-fill:green;");
                    labelMensagem.setText("Senha alterada. Faça login novamente.");
                }
            });
            return;
        }

        // sucesso abrir tela principal
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/principal.fxml"));
            javafx.scene.Parent root = loader.load();

            com.emed.controller.PrincipalController pc = loader.getController();
            pc.setUsuarioLogado(u);

            Stage mainStage = new Stage();
            mainStage.setTitle("Emed - Principal");
            mainStage.setScene(new javafx.scene.Scene(root, 1400, 750));
            mainStage.show();

            Stage loginStage = (Stage) campoEmail.getScene().getWindow();
            loginStage.close();

        } catch (Exception ex) {
            labelMensagem.setStyle("-fx-text-fill:red;");
            labelMensagem.setText("Erro ao abrir tela principal: " + ex.getMessage());
            ex.printStackTrace();
        }
    }

    @FXML
    public void acaoCancelar() {
        Stage stage = (Stage) campoEmail.getScene().getWindow();
        stage.close();
    }

    private String safe(String s) { return s == null ? "" : s.trim(); }
}
