package com.emed.controller;

import com.emed.model.TipoUsuario;
import com.emed.model.Usuario;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.stage.Stage;

public class PrincipalController {

    @FXML private Label labelUsuario;
    @FXML private Button btnAgendamentos;
    @FXML private Button btnPacientes;
    @FXML private Button btnMedicos;
    @FXML private Button btnServicos;
    @FXML private Button btnUsuarios;
    @FXML private Button btnLogout;
    @FXML private BorderPane rootPane;
    @FXML private Button btnAgendaMedico;
    private Usuario usuarioLogado;

    public PrincipalController() { }

    /**
     * Define o usuário logado e ajusta visibilidade/habilitação dos botões conforme regras:
     * - PROPRIETARIO: acesso total
     * - ATENDENTE: não vê Usuários; vê Médicos/Serviços/Pacientes/Agendamentos
     * - MEDICO: não vê Usuários; não pode abrir cadastro de Médicos/Serviços botões desabilitados
     */
    public void setUsuarioLogado(Usuario usuario) {
        this.usuarioLogado = usuario;
        if (usuario != null) {
            String nome = usuario.getPessoa() != null && usuario.getPessoa().getNome() != null ? usuario.getPessoa().getNome() : usuario.getEmail();
            labelUsuario.setText("Usuário: " + nome);
        }

        // mostrar e habilitar
        if (btnUsuarios != null) btnUsuarios.setVisible(true);
        if (btnMedicos != null) btnMedicos.setDisable(false);
        if (btnServicos != null) btnServicos.setDisable(false);

        if (usuario == null) return;

        switch (usuario.getTipoUsuario()) {
            case PROPRIETARIO:
                // acesso total
                break;
            case ATENDENTE:
                // atendente não pode acessar tela de usuários
                if (btnUsuarios != null) btnUsuarios.setVisible(false);
                break;
            case MEDICO:
                // medico não pode acessar usuários nem criar/editar médicos/serviços
                if (btnUsuarios != null) btnUsuarios.setVisible(false);
                if (btnMedicos != null) btnMedicos.setDisable(true);
                if (btnServicos != null) btnServicos.setDisable(true);
                break;
            default:
                if (btnUsuarios != null) btnUsuarios.setVisible(false);
                break;
        }
    }

    private void loadCenter(String fxmlPath) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource(fxmlPath));
            Parent root = loader.load();
            Object controller = loader.getController();
            try {
                controller.getClass().getMethod("setUsuarioLogado", com.emed.model.Usuario.class).invoke(controller, usuarioLogado);
            } catch (NoSuchMethodException ignored) {}
            rootPane.setCenter(root);
        } catch (Exception e) {
            e.printStackTrace();
            Throwable cause = e.getCause();
            if (cause != null) {
                System.err.println("Caused by: " + cause.getClass().getName() + " - " + cause.getMessage());
                cause.printStackTrace();
            }
            javafx.application.Platform.runLater(() -> {
                Alert a = new Alert(Alert.AlertType.ERROR);
                a.setTitle("Erro ao abrir tela");
                a.setHeaderText("Falha ao carregar " + fxmlPath);
                String msg = e.getClass().getSimpleName() + ": " + (e.getMessage() != null ? e.getMessage() : "");
                if (cause != null) msg += "\nCausa: " + cause.getClass().getSimpleName() + ": " + cause.getMessage();
                a.setContentText(msg);
                a.showAndWait();
            });
        }

         /* } catch (Exception e) {
            e.printStackTrace(); // imprime no console
            // mostra diálogo amigável com a mensagem de erro
            javafx.application.Platform.runLater(() -> {
                Alert a = new Alert(Alert.AlertType.ERROR);
                a.setTitle("Erro ao abrir tela");
                a.setHeaderText("Falha ao carregar " + fxmlPath);
                String msg = e.getClass().getSimpleName() + ": " + (e.getMessage() != null ? e.getMessage() : "");
                a.setContentText(msg);
                a.showAndWait();
            });
        }*/
    }


    @FXML public void abrirAgendamentos() { loadCenter("/fxml/agendamento.fxml"); }
    @FXML public void abrirPacientes() { loadCenter("/fxml/paciente.fxml"); }
    @FXML public void abrirMedicos() { loadCenter("/fxml/cadastro_medico.fxml"); }
    @FXML public void abrirServicos() { loadCenter("/fxml/cadastro_servico.fxml"); }
    @FXML public void abrirUsuarios() { loadCenter("/fxml/cadastro_usuario.fxml"); }
    @FXML public void abrirAgendaMedico() {loadCenter("/fxml/cadastro_agenda_medico.fxml");}

    @FXML
    public void acaoLogout() {
        try {
            Stage stage = (Stage) labelUsuario.getScene().getWindow();
            stage.close();
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/login.fxml"));
            Parent root = loader.load();
            Stage loginStage = new Stage();
            loginStage.setTitle("Login");
            loginStage.setScene(new javafx.scene.Scene(root));
            loginStage.show();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
