package com.emed.controller;

import com.emed.config.DBConfig;
import com.emed.dao.ServicoDAO;
import com.emed.model.Servico;
import jakarta.persistence.EntityManagerFactory;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;

import java.math.BigDecimal;
import java.util.List;

public class CadastroServicoController {

    @FXML private TableView<Servico> tabelaServicos;
    @FXML private TableColumn<Servico, Long> colId;
    @FXML private TableColumn<Servico, String> colNome;
    @FXML private TableColumn<Servico, BigDecimal> colPreco;
    @FXML private TableColumn<Servico, Integer> colDuracao;

    @FXML private TextField campoNome;
    @FXML private TextArea campoDescricao;
    @FXML private TextField campoPreco;
    @FXML private TextField campoDuracao;
    @FXML private Label labelMensagem;

    private final ServicoDAO servicoDAO;
    private Servico selecionado = null;

    public CadastroServicoController() {
        EntityManagerFactory emf = DBConfig.criarEntityManagerFactory();
        this.servicoDAO = new ServicoDAO(emf);
    }

    @FXML
    public void initialize() {
        colId.setCellValueFactory(new PropertyValueFactory<>("idServico"));
        colNome.setCellValueFactory(new PropertyValueFactory<>("nome"));
        colPreco.setCellValueFactory(new PropertyValueFactory<>("preco"));
        colDuracao.setCellValueFactory(new PropertyValueFactory<>("duracaoMinutos"));

        tabelaServicos.getSelectionModel().selectedItemProperty().addListener((obs, oldSel, newSel) -> {
            if (newSel != null) carregarParaEdicao(newSel);
        });

        carregarTabela();
    }

    private void carregarTabela() {
        try {
            List<Servico> lista = servicoDAO.listarTodos();
            tabelaServicos.getItems().clear();
            if (lista != null && !lista.isEmpty()) {
                tabelaServicos.getItems().addAll(lista);
            }
        } catch (Exception e) {
            e.printStackTrace();
            labelMensagem.setText("Erro ao carregar serviços: " + e.getMessage());
        }
    }

    private void carregarParaEdicao(Servico s) {
        selecionado = s;
        campoNome.setText(s.getNome());
        campoDescricao.setText(s.getDescricao());
        campoPreco.setText(s.getPreco() != null ? s.getPreco().toString().replace(".", ",") : "");
        campoDuracao.setText(s.getDuracaoMinutos() != null ? s.getDuracaoMinutos().toString() : "");
        labelMensagem.setText("");
    }

    @FXML
    public void acaoNovo() {
        selecionado = null;
        campoNome.clear();
        campoDescricao.clear();
        campoPreco.clear();
        campoDuracao.clear();
        labelMensagem.setText("");
        tabelaServicos.getSelectionModel().clearSelection();
    }

    @FXML
    public void acaoSalvar() {
        try {
            String nome = safe(campoNome.getText());
            if (nome.isEmpty()) {
                labelMensagem.setText("Nome é obrigatório.");
                return;
            }

            // valida preço
            BigDecimal preco = null;
            String precoRaw = safe(campoPreco.getText());
            if (!precoRaw.isEmpty()) {
                if (!precoRaw.matches("[0-9\\.\\,\\s]+")) {
                    labelMensagem.setText("Preço inválido. Use apenas números, ponto ou vírgula.");
                    return;
                }
                preco = parseDecimal(precoRaw);
                if (preco.compareTo(BigDecimal.ZERO) < 0) {
                    labelMensagem.setText("Preço deve ser >= 0.");
                    return;
                }
            }

            // valida duração
            Integer duracao = null;
            String durRaw = safe(campoDuracao.getText());
            if (!durRaw.isEmpty()) {
                if (!durRaw.matches("\\d+")) {
                    labelMensagem.setText("Duração inválida. Use apenas números inteiros.");
                    return;
                }
                duracao = Integer.parseInt(durRaw);
                if (duracao <= 0) {
                    labelMensagem.setText("Duração deve ser maior que zero.");
                    return;
                }
            }

            Servico s = selecionado != null ? selecionado : new Servico();
            s.setNome(nome);
            s.setDescricao(safe(campoDescricao.getText()));
            s.setPreco(preco);
            s.setDuracaoMinutos(duracao);

            s = servicoDAO.salvar(s);
            labelMensagem.setStyle("-fx-text-fill:green;");
            labelMensagem.setText("Serviço salvo. ID: " + s.getIdServico());
            carregarTabela();
            acaoNovo();
        } catch (Exception e) {
            labelMensagem.setStyle("-fx-text-fill:red;");
            labelMensagem.setText("Erro ao salvar: " + e.getMessage());
            e.printStackTrace();
        }
    }

    @FXML
    public void acaoExcluir() {
        try {
            Servico s = tabelaServicos.getSelectionModel().getSelectedItem();
            if (s == null) {
                labelMensagem.setText("Selecione um serviço para excluir.");
                return;
            }
            try {
                servicoDAO.remover(s.getIdServico());
                labelMensagem.setStyle("-fx-text-fill:green;");
                labelMensagem.setText("Serviço excluído.");
                carregarTabela();
                acaoNovo();
            } catch (IllegalStateException ise) {
                labelMensagem.setStyle("-fx-text-fill:orange;");
                labelMensagem.setText("Não é possível excluir: " + ise.getMessage());
            }
        } catch (Exception e) {
            labelMensagem.setStyle("-fx-text-fill:red;");
            labelMensagem.setText("Erro ao excluir: " + e.getMessage());
            e.printStackTrace();
        }
    }


    private String safe(String t) { return t == null ? "" : t.trim(); }

    private java.math.BigDecimal parseDecimal(String texto) {
        if (texto == null) return null;
        String t = texto.trim();
        if (t.isEmpty()) return null;
        t = t.replaceAll("\\s+", "");
        if (t.contains(",")) {
            t = t.replace(".", "").replace(",", ".");
        } else {
            t = t.replace(",", "");
        }
        return new java.math.BigDecimal(t);
    }
}
