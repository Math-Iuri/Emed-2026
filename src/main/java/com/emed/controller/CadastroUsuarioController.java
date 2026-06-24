package com.emed.controller;

import com.emed.model.TipoUsuario;
import com.emed.model.Usuario;
import com.emed.service.GoogleCalendarService;
import com.emed.service.UsuarioService;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;

import java.util.List;
import java.util.concurrent.CompletableFuture;

public class CadastroUsuarioController {

    @FXML private TableView<Usuario> tabelaUsuarios;
    @FXML private TableColumn<Usuario, Long> colId;
    @FXML private TableColumn<Usuario, String> colEmail;
    @FXML private TableColumn<Usuario, String> colTipo;
    @FXML private TableColumn<Usuario, String> colAtivo;

    @FXML private TextField campoEmail;
    @FXML private ChoiceBox<TipoUsuario> choiceTipo;
    @FXML private CheckBox checkAtivo;
    @FXML private Label labelMensagem;

    @FXML private Circle circleGoogleStatus;
    @FXML private Label labelGoogleStatus;
    @FXML private Button btnAutorizarGoogle;

    private final UsuarioService usuarioService = new UsuarioService();
    private final ObservableList<Usuario> dados = FXCollections.observableArrayList();
    private Usuario selecionado = null;

    public CadastroUsuarioController() { }

    @FXML
    public void initialize() {
        colId.setCellValueFactory(new javafx.scene.control.cell.PropertyValueFactory<>("idUsuario"));
        colEmail.setCellValueFactory(new javafx.scene.control.cell.PropertyValueFactory<>("email"));
        colTipo.setCellValueFactory(cell -> new javafx.beans.property.SimpleStringProperty(
                cell.getValue().getTipoUsuario() != null ? cell.getValue().getTipoUsuario().name() : ""));
        colAtivo.setCellValueFactory(cell -> new javafx.beans.property.SimpleStringProperty(
                Boolean.TRUE.equals(cell.getValue().getAtivo()) ? "Ativo" : "Inativo"));

        tabelaUsuarios.setItems(dados);
        tabelaUsuarios.getSelectionModel().selectedItemProperty().addListener((obs, oldV, newV) -> {
            if (newV != null) carregarParaEdicao(newV);
        });

        choiceTipo.setItems(FXCollections.observableArrayList(TipoUsuario.values()));
        carregarTabela();

        atualizarIndicadorGoogle(null);
    }

    private void carregarTabela() {
        dados.clear();
        try {
            List<Usuario> lista = usuarioService.listarTodos();
            if (lista != null) dados.addAll(lista);
        } catch (Exception e) {
            labelMensagem.setStyle("-fx-text-fill:red;");
            labelMensagem.setText("Erro ao carregar usuários: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void carregarParaEdicao(Usuario u) {
        selecionado = u;
        campoEmail.setText(u.getEmail());
        choiceTipo.setValue(u.getTipoUsuario());
        checkAtivo.setSelected(Boolean.TRUE.equals(u.getAtivo()));
        labelMensagem.setText("");
        atualizarIndicadorGoogle(u);
    }

    @FXML
    public void acaoNovo() {
        selecionado = null;
        campoEmail.clear();
        choiceTipo.setValue(null);
        checkAtivo.setSelected(true);
        tabelaUsuarios.getSelectionModel().clearSelection();
        labelMensagem.setText("");
        atualizarIndicadorGoogle(null);
    }

    @FXML
    public void acaoSalvar() {
        try {
            String email = safe(campoEmail.getText());
            TipoUsuario tipo = choiceTipo.getValue();
            boolean ativo = checkAtivo.isSelected();

            if (email.isEmpty() || tipo == null) {
                labelMensagem.setStyle("-fx-text-fill:red;");
                labelMensagem.setText("Informe e-mail e tipo de usuário.");
                return;
            }

            if (selecionado == null) {
                Usuario u = new Usuario();
                u.setEmail(email);
                u.setTipoUsuario(tipo);
                u.setAtivo(ativo);
                usuarioService.criarUsuario(u, null);
                labelMensagem.setStyle("-fx-text-fill:green;");
                labelMensagem.setText("Usuário criado. Senha inicial: sistemaemed");
            } else {
                selecionado.setEmail(email);
                selecionado.setTipoUsuario(tipo);
                selecionado.setAtivo(ativo);
                usuarioService.atualizarUsuario(selecionado);
                labelMensagem.setStyle("-fx-text-fill:green;");
                labelMensagem.setText("Usuário atualizado.");
            }

            carregarTabela();
            acaoNovo();
        } catch (Exception e) {
            labelMensagem.setStyle("-fx-text-fill:red;");
            labelMensagem.setText("Erro ao salvar usuário: " + e.getMessage());
            e.printStackTrace();
        }
    }

    @FXML
    public void acaoResetarSenha() {
        try {
            Usuario u = tabelaUsuarios.getSelectionModel().getSelectedItem();
            if (u == null) {
                labelMensagem.setStyle("-fx-text-fill:orange;");
                labelMensagem.setText("Selecione um usuário para resetar a senha.");
                return;
            }
            String nova = usuarioService.resetarSenhaParaPrimeiroAcesso(u);
            labelMensagem.setStyle("-fx-text-fill:green;");
            labelMensagem.setText("Senha resetada para: " + nova);
            carregarTabela();
        } catch (Exception e) {
            labelMensagem.setStyle("-fx-text-fill:red;");
            labelMensagem.setText("Erro ao resetar senha: " + e.getMessage());
            e.printStackTrace();
        }
    }

    @FXML
    public void acaoExcluir() {
        try {
            Usuario u = tabelaUsuarios.getSelectionModel().getSelectedItem();
            if (u == null) {
                labelMensagem.setStyle("-fx-text-fill:orange;");
                labelMensagem.setText("Selecione um usuário para excluir.");
                return;
            }
            usuarioService.remover(u.getIdUsuario());
            labelMensagem.setStyle("-fx-text-fill:green;");
            labelMensagem.setText("Usuário excluído.");
            carregarTabela();
            acaoNovo();
        } catch (Exception e) {
            labelMensagem.setStyle("-fx-text-fill:red;");
            labelMensagem.setText("Erro ao excluir usuário: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private String safe(String s) { return s == null ? "" : s.trim(); }


    @FXML
    public void acaoAutorizarGoogle() {
        Usuario u = tabelaUsuarios.getSelectionModel().getSelectedItem();
        if (u == null) {
            labelMensagem.setStyle("-fx-text-fill:orange;");
            labelMensagem.setText("Selecione um usuário para autorizar o Google Calendar.");
            return;
        }

        labelMensagem.setStyle("-fx-text-fill:black;");
        labelMensagem.setText("Abrindo navegador para autorização...");

        CompletableFuture.runAsync(() -> {
            try {
                GoogleCalendarService gcs = new GoogleCalendarService();
                gcs.authorizeAndStoreForUsuario(u);
                javafx.application.Platform.runLater(() -> {
                    labelMensagem.setStyle("-fx-text-fill:green;");
                    labelMensagem.setText("Autorização concluída para " + u.getEmail());
                    atualizarIndicadorGoogle(u);
                });
            } catch (Exception ex) {
                ex.printStackTrace();
                javafx.application.Platform.runLater(() -> {
                    labelMensagem.setStyle("-fx-text-fill:red;");
                    labelMensagem.setText("Erro na autorização: " + ex.getMessage());
                });
            }
        });
    }

    private void atualizarIndicadorGoogle(Usuario u) {
        try {
            if (u == null) {
                circleGoogleStatus.setFill(Color.GRAY);
                labelGoogleStatus.setText("Google Calendar: não autorizado");
                btnAutorizarGoogle.setDisable(false);
                return;
            }
            com.emed.dao.UsuarioGoogleTokenDAO dao = new com.emed.dao.UsuarioGoogleTokenDAO(com.emed.config.DBConfig.criarEntityManagerFactory());
            com.emed.model.UsuarioGoogleToken t = dao.buscarPorUsuarioId(u.getIdUsuario());
            if (t == null) {
                circleGoogleStatus.setFill(Color.GRAY);
                labelGoogleStatus.setText("Google Calendar: não autorizado");
                btnAutorizarGoogle.setDisable(false);
            } else {
                if (t.isExpired()) {
                    circleGoogleStatus.setFill(Color.ORANGE);
                    labelGoogleStatus.setText("Google Calendar: token expirado");
                    btnAutorizarGoogle.setDisable(false);
                } else {
                    circleGoogleStatus.setFill(Color.LIMEGREEN);
                    labelGoogleStatus.setText("Google Calendar: autorizado");
                    btnAutorizarGoogle.setDisable(false);
                }
            }
        } catch (Exception ex) {
            circleGoogleStatus.setFill(Color.GRAY);
            labelGoogleStatus.setText("Google Calendar: erro");
            btnAutorizarGoogle.setDisable(false);
        }
    }
}
