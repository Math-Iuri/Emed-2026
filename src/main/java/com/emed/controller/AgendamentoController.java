package com.emed.controller;

import com.emed.config.DBConfig;
import com.emed.dao.AgendamentoDAO;
import com.emed.dao.MedicoDAO;
import com.emed.model.Agendamento;
import com.emed.model.Medico;
import com.emed.model.Usuario;
import com.emed.model.TipoUsuario;
import com.emed.model.AgendamentoStatus;
import com.emed.service.AgendamentoService;
import com.emed.service.AgendaMedicoService;
import com.emed.service.SyncService;
import jakarta.persistence.EntityManagerFactory;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.time.*;
import java.time.format.TextStyle;
import java.util.*;

public class AgendamentoController {

    @FXML private HBox topHBox;
    @FXML private Button btnNovoAgendamento;
    @FXML private DatePicker filtroData;
    @FXML private TextField filtroMedicoField;
    @FXML private Button filtroMedicoBtn;
    @FXML private CheckBox filtroMostrarCancelados;
    @FXML private Label labelMensagem;
    @FXML private GridPane gradeGrid;
    @FXML private ScrollPane gradeScroll;
    @FXML private Circle circleSyncStatus;
    @FXML private Button btnSincronizar;
    @FXML private Label labelIdAgendamento;
    @FXML private Label labelStatus;
    @FXML private Label labelDataHora;
    @FXML private Label labelDuracaoServico;
    @FXML private Label labelPacienteNome;
    @FXML private Label labelPacienteCpf;
    @FXML private Label labelPacienteEmail;
    @FXML private Label labelPacienteTelefone;
    @FXML private Label labelMedicoNome;
    @FXML private Label labelMedicoEspecialidade;
    @FXML private Label labelMedicoTelefone;
    @FXML private Label labelServicoNome;
    @FXML private Label labelServicoDescricao;
    @FXML private Label labelServicoPreco;
    @FXML private Label labelObservacoes;
    @FXML private Label labelUsuarioCadastrou;
    @FXML private Button btnMarcarConcluido;
    @FXML private Button btnMarcarCancelado;
    
    private final AgendamentoService agendamentoService;
    private final AgendaMedicoService agendaMedicoService;
    private final MedicoDAO medicoDAO;
    private final AgendamentoDAO agendamentoDAO;
    private final SyncService syncService;

    private Usuario usuarioLogado;

    private AgendamentoTabelaController tabelaController;
    private Node tabelaNode;

    // último agendamento selecionado
    private Agendamento agendamentoSelecionado;

    public AgendamentoController() {
        EntityManagerFactory emf = DBConfig.criarEntityManagerFactory();
        this.agendamentoService = new AgendamentoService(emf);
        this.agendaMedicoService = new AgendaMedicoService();
        this.medicoDAO = new MedicoDAO(emf);
        this.agendamentoDAO = new AgendamentoDAO(emf);
        this.syncService = new SyncService();
    }

    @FXML
    public void initialize() {
        if (filtroData != null) filtroData.setValue(LocalDate.now());

        if (btnNovoAgendamento != null) btnNovoAgendamento.setOnAction(ev -> abrirNovoAgendamento());

        if (btnMarcarConcluido != null) btnMarcarConcluido.setDisable(true);
        if (btnMarcarCancelado != null) btnMarcarCancelado.setDisable(true);

        if (btnSincronizar != null) btnSincronizar.setOnAction(ev -> acaoSincronizar());

        if (filtroMedicoBtn != null) filtroMedicoBtn.setOnAction(ev -> abrirFiltroMedico());

        try { carregarTabelaSomente(); }
        catch (Exception e) { e.printStackTrace(); if (labelMensagem != null) { labelMensagem.setStyle("-fx-text-fill:red;"); labelMensagem.setText("Erro ao carregar tabela: " + e.getMessage()); } }

        destacarTitulosDetalhes();

        Platform.runLater(this::atualizarIndicadorSincronizacao);
    }

    public void setUsuarioLogado(Usuario usuario) {
        this.usuarioLogado = usuario;
        if (tabelaController != null) tabelaController.setUsuarioLogado(usuario);

        if (usuario != null && usuario.getTipoUsuario() == TipoUsuario.MEDICO) {
            Long pessoaId = usuario.getPessoa() != null ? usuario.getPessoa().getIdPessoa() : null;
            if (pessoaId != null) {
                Medico medico = medicoDAO.buscarPorId(pessoaId);
                if (medico != null) {
                    if (filtroMedicoField != null) filtroMedicoField.setText(medico.getNome());
                    if (filtroMedicoBtn != null) filtroMedicoBtn.setDisable(true);
                }
            }
        } else {
            if (filtroMedicoBtn != null) filtroMedicoBtn.setDisable(false);
        }
    }

    private void abrirFiltroMedico() {
        try {
            List<Medico> medicos = medicoDAO.listarTodos();
            if (medicos == null || medicos.isEmpty()) return;
            TableColumn<Medico, String> colNome = new TableColumn<>("Nome");
            colNome.setCellValueFactory(cell -> new javafx.beans.property.SimpleStringProperty(cell.getValue().getNome()));
            colNome.setPrefWidth(260);
            TableColumn<Medico, String> colTel = new TableColumn<>("Telefone");
            colTel.setCellValueFactory(cell -> new javafx.beans.property.SimpleStringProperty(cell.getValue().getTelefone() != null ? cell.getValue().getTelefone() : ""));
            colTel.setPrefWidth(140);
            Medico sel = com.emed.util.SelectionDialogUtil.abrirDialogoSelecao("Filtrar Médico", medicos, List.of(colNome, colTel));
            if (sel != null) {
                if (filtroMedicoField != null) filtroMedicoField.setText(sel.getNome());
                if (tabelaController != null) tabelaController.setFiltroMedicoId(sel.getIdPessoa());
                if (tabelaController != null) tabelaController.recarregarGrade();
            }
        } catch (Exception ex) {
            ex.printStackTrace();
        }
    }

    public void abrirNovoAgendamento() {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/novo_agendamento.fxml"));
            Parent root = loader.load();
            Object ctrl = loader.getController();
            if (ctrl instanceof com.emed.controller.NovoAgendamentoController) {
                ((com.emed.controller.NovoAgendamentoController) ctrl).setUsuarioLogado(usuarioLogado);
            } else {
                try { ctrl.getClass().getMethod("setUsuarioLogado", Usuario.class).invoke(ctrl, usuarioLogado); } catch (NoSuchMethodException ignored) {}
            }
            Stage dialog = new Stage();
            dialog.initModality(Modality.APPLICATION_MODAL);
            dialog.setTitle("Novo Agendamento");
            dialog.setScene(new Scene(root));
            dialog.showAndWait();
            if (tabelaController != null) tabelaController.recarregarGrade();
            atualizarIndicadorSincronizacao();
        } catch (Exception e) {
            e.printStackTrace();
            if (labelMensagem != null) { labelMensagem.setStyle("-fx-text-fill:red;"); labelMensagem.setText("Erro ao abrir Novo Agendamento: " + e.getMessage()); }
        }
    }

    @FXML
    public void acaoSincronizar() {
        if (labelMensagem != null) { labelMensagem.setStyle("-fx-text-fill:black;"); labelMensagem.setText("Sincronizando..."); }
        syncService.sincronizarPendentesAsync();
        new Thread(() -> {
            try { Thread.sleep(1200); } catch (InterruptedException ignored) {}
            Platform.runLater(this::atualizarIndicadorSincronizacao);
        }).start();
    }

    private void atualizarIndicadorSincronizacao() {
        try {
            boolean temPendentes = agendamentoDAO.existePendentesOuFalhas();
            if (circleSyncStatus != null) {
                if (temPendentes) circleSyncStatus.setFill(Color.ORANGE);
                else circleSyncStatus.setFill(Color.LIMEGREEN);
            }
        } catch (Exception ex) {
            if (circleSyncStatus != null) circleSyncStatus.setFill(Color.GRAY);
        }
    }

    public void preencherDetalhesAgendamento(Agendamento a) {
        agendamentoSelecionado = a;
        if (a == null) { limparDetalhes(); return; }

        // se usuário for MEDICO, só mostra detalhes de seus próprios agendamentos
        if (a != null && usuarioLogado != null && usuarioLogado.getTipoUsuario() == TipoUsuario.MEDICO) {
            Long pessoaId = usuarioLogado.getPessoa() != null ? usuarioLogado.getPessoa().getIdPessoa() : null;
            if (a.getMedico() == null || !Objects.equals(a.getMedico().getIdPessoa(), pessoaId)) {
                if (labelMensagem != null) { labelMensagem.setStyle("-fx-text-fill:red;"); labelMensagem.setText("Acesso negado: você só pode ver seus próprios agendamentos."); }
                limparDetalhes();
                return;
            }
        }

        if (labelIdAgendamento != null) labelIdAgendamento.setText(a.getIdAgendamento() != null ? String.valueOf(a.getIdAgendamento()) : "-");
        if (labelStatus != null) labelStatus.setText(a.getStatus() != null ? a.getStatus().name() : "-");

        if (labelStatus != null) {
            if (a.getStatus() == AgendamentoStatus.CANCELADO) {
                labelStatus.setStyle("-fx-background-color:#ffd6d6; -fx-text-fill:#c94a4a; -fx-font-weight:bold; -fx-padding:4 6; -fx-background-radius:4;");
            } else if (a.getStatus() == AgendamentoStatus.CONCLUIDO) {
                labelStatus.setStyle("-fx-background-color:#d6ffd6; -fx-text-fill:#2e8b57; -fx-font-weight:bold; -fx-padding:4 6; -fx-background-radius:4;");
            } else {
                labelStatus.setStyle("-fx-background-color:#c0e0ff; -fx-text-fill:#0b63a8; -fx-font-weight:bold; -fx-padding:4 6; -fx-background-radius:4;");
            }
        }

        if (labelDataHora != null) {
            if (a.getDataHora() != null) {
                LocalDateTime dt = a.getDataHora();
                DayOfWeek dw = dt.getDayOfWeek();
                String diaSemana = dw.getDisplayName(TextStyle.FULL, new Locale("pt", "BR")).toUpperCase();
                String mes = dt.getMonth().getDisplayName(TextStyle.FULL, new Locale("pt", "BR")).toUpperCase();
                String texto = String.format("%s, %02d DE %s DE %d — %02d:%02d",
                        diaSemana, dt.getDayOfMonth(), mes, dt.getYear(), dt.getHour(), dt.getMinute());
                labelDataHora.setText(texto);
            } else {
                labelDataHora.setText("-");
            }
        }

        if (labelDuracaoServico != null) labelDuracaoServico.setText(a.getDuracaoMinutos() != null ? String.valueOf(a.getDuracaoMinutos()) : "-");

        if (a.getPaciente() != null) {
            if (labelPacienteNome != null) labelPacienteNome.setText(a.getPaciente().getNome());
            if (labelPacienteCpf != null) labelPacienteCpf.setText(a.getPaciente().getCpfCnpj());
            if (labelPacienteEmail != null) labelPacienteEmail.setText(a.getPaciente().getEmail());
            if (labelPacienteTelefone != null) labelPacienteTelefone.setText(a.getPaciente().getTelefone());
        } else {
            if (labelPacienteNome != null) labelPacienteNome.setText("-");
            if (labelPacienteCpf != null) labelPacienteCpf.setText("-");
            if (labelPacienteEmail != null) labelPacienteEmail.setText("-");
            if (labelPacienteTelefone != null) labelPacienteTelefone.setText("-");
        }

        if (a.getMedico() != null) {
            if (labelMedicoNome != null) labelMedicoNome.setText(a.getMedico().getNome());
            if (labelMedicoEspecialidade != null) labelMedicoEspecialidade.setText(safeString(() -> a.getMedico().getEspecialidade()));
            if (labelMedicoTelefone != null) labelMedicoTelefone.setText(safeString(() -> a.getMedico().getTelefone()));
        } else {
            if (labelMedicoNome != null) labelMedicoNome.setText("-");
            if (labelMedicoEspecialidade != null) labelMedicoEspecialidade.setText("-");
            if (labelMedicoTelefone != null) labelMedicoTelefone.setText("-");
        }

        if (a.getServico() != null) {
            if (labelServicoNome != null) labelServicoNome.setText(a.getServico().getNome());
            if (labelServicoDescricao != null) labelServicoDescricao.setText(a.getServico().getDescricao());
            if (labelServicoPreco != null) labelServicoPreco.setText(a.getServico().getPreco() != null ? String.format("R$ %.2f", a.getServico().getPreco()) : "-");
        } else {
            if (labelServicoNome != null) labelServicoNome.setText("-");
            if (labelServicoDescricao != null) labelServicoDescricao.setText("-");
            if (labelServicoPreco != null) labelServicoPreco.setText("-");
        }

        if (labelObservacoes != null) labelObservacoes.setText(a.getObservacoes() != null ? a.getObservacoes() : "-");

        if (a.getUsuario() != null) {
            if (labelUsuarioCadastrou != null) labelUsuarioCadastrou.setText(a.getUsuario().getPessoa() != null ? a.getUsuario().getPessoa().getNome() : a.getUsuario().getEmail());
        } else {
            if (labelUsuarioCadastrou != null) labelUsuarioCadastrou.setText("-");
        }

        atualizarEstadoBotoesParaAgendamento(a);
    }

    private void limparDetalhes() {
        agendamentoSelecionado = null;
        if (labelIdAgendamento != null) labelIdAgendamento.setText("-");
        if (labelStatus != null) { labelStatus.setText("-"); labelStatus.setStyle(""); }
        if (labelDataHora != null) labelDataHora.setText("-");
        if (labelDuracaoServico != null) labelDuracaoServico.setText("-");
        if (labelPacienteNome != null) labelPacienteNome.setText("-");
        if (labelPacienteCpf != null) labelPacienteCpf.setText("-");
        if (labelPacienteEmail != null) labelPacienteEmail.setText("-");
        if (labelPacienteTelefone != null) labelPacienteTelefone.setText("-");
        if (labelMedicoNome != null) labelMedicoNome.setText("-");
        if (labelMedicoEspecialidade != null) labelMedicoEspecialidade.setText("-");
        if (labelMedicoTelefone != null) labelMedicoTelefone.setText("-");
        if (labelServicoNome != null) labelServicoNome.setText("-");
        if (labelServicoDescricao != null) labelServicoDescricao.setText("-");
        if (labelServicoPreco != null) labelServicoPreco.setText("-");
        if (labelObservacoes != null) labelObservacoes.setText("-");
        if (labelUsuarioCadastrou != null) labelUsuarioCadastrou.setText("-");
        if (btnMarcarConcluido != null) btnMarcarConcluido.setDisable(true);
        if (btnMarcarCancelado != null) btnMarcarCancelado.setDisable(true);
    }

    private void atualizarEstadoBotoesParaAgendamento(Agendamento a) {
        if (a == null) {
            if (btnMarcarConcluido != null) btnMarcarConcluido.setDisable(true);
            if (btnMarcarCancelado != null) btnMarcarCancelado.setDisable(true);
            return;
        }

        boolean podeAlterar = false;
        if (usuarioLogado != null) {
            if (usuarioLogado.getTipoUsuario() == TipoUsuario.PROPRIETARIO || usuarioLogado.getTipoUsuario() == TipoUsuario.ATENDENTE) {
                podeAlterar = true;
            } else if (usuarioLogado.getTipoUsuario() == TipoUsuario.MEDICO) {
                Long pid = usuarioLogado.getPessoa() != null ? usuarioLogado.getPessoa().getIdPessoa() : null;
                if (pid != null && a.getMedico() != null && Objects.equals(a.getMedico().getIdPessoa(), pid)) {
                    podeAlterar = true;
                }
            }
        }

        if (btnMarcarConcluido != null) btnMarcarConcluido.setDisable(!podeAlterar || (a.getStatus() != null && a.getStatus() == AgendamentoStatus.CONCLUIDO));
        if (btnMarcarCancelado != null) btnMarcarCancelado.setDisable(!podeAlterar || (a.getStatus() != null && a.getStatus() == AgendamentoStatus.CANCELADO));
    }

    @FXML
    public void acaoMarcarConcluido() {
        if (agendamentoSelecionado == null) return;
        alterarStatusSelecionado(AgendamentoStatus.CONCLUIDO);
    }

    @FXML
    public void acaoMarcarCancelado() {
        if (agendamentoSelecionado == null) return;
        alterarStatusSelecionado(AgendamentoStatus.CANCELADO);
    }

    private void alterarStatusSelecionado(AgendamentoStatus novoStatus) {
        if (agendamentoSelecionado == null || novoStatus == null) return;
        Long id = agendamentoSelecionado.getIdAgendamento();
        new Thread(() -> {
            try {
                Agendamento atualizado = agendamentoService.atualizarStatus(id, novoStatus, usuarioLogado);
                Platform.runLater(() -> {
                    if (tabelaController != null) tabelaController.recarregarGrade();
                    if (atualizado != null) preencherDetalhesAgendamento(atualizado);
                    atualizarIndicadorSincronizacao();
                });
            } catch (SecurityException se) {
                Platform.runLater(() -> {
                    if (labelMensagem != null) { labelMensagem.setStyle("-fx-text-fill:red;"); labelMensagem.setText("Acesso negado: " + se.getMessage()); }
                });
            } catch (Throwable t) {
                t.printStackTrace();
                Platform.runLater(() -> {
                    if (labelMensagem != null) { labelMensagem.setStyle("-fx-text-fill:red;"); labelMensagem.setText("Erro ao alterar status: " + t.getMessage()); }
                });
            }
        }, "change-status").start();
    }

    private void destacarTitulosDetalhes() {
        if (gradeGrid == null) return;

        List<Label> valores = new ArrayList<>();
        if (labelIdAgendamento != null) valores.add(labelIdAgendamento);
        if (labelStatus != null) valores.add(labelStatus);
        if (labelDataHora != null) valores.add(labelDataHora);
        if (labelDuracaoServico != null) valores.add(labelDuracaoServico);
        if (labelPacienteNome != null) valores.add(labelPacienteNome);
        if (labelPacienteCpf != null) valores.add(labelPacienteCpf);
        if (labelPacienteEmail != null) valores.add(labelPacienteEmail);
        if (labelPacienteTelefone != null) valores.add(labelPacienteTelefone);
        if (labelMedicoNome != null) valores.add(labelMedicoNome);
        if (labelMedicoEspecialidade != null) valores.add(labelMedicoEspecialidade);
        if (labelMedicoTelefone != null) valores.add(labelMedicoTelefone);
        if (labelServicoNome != null) valores.add(labelServicoNome);
        if (labelServicoDescricao != null) valores.add(labelServicoDescricao);
        if (labelServicoPreco != null) valores.add(labelServicoPreco);
        if (labelObservacoes != null) valores.add(labelObservacoes);
        if (labelUsuarioCadastrou != null) valores.add(labelUsuarioCadastrou);

        for (Node n : gradeGrid.getChildren()) {
            if (n instanceof Label) {
                Label l = (Label) n;
                if (!valores.contains(l)) {
                    l.setStyle("-fx-font-weight:bold; -fx-text-fill:#0b63a8;");
                } else {
                    l.setStyle("-fx-font-weight:normal; -fx-text-fill:#000000;");
                }
            }
        }
    }

    private String safeString(SupplierWithException<String> s) {
        try { return s.get(); } catch (Throwable t) { return ""; }
    }
    @FunctionalInterface private interface SupplierWithException<T> { T get() throws Exception; }

    private void carregarTabelaSomente() throws Exception {
        FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/agendamento_tabela.fxml"));
        Parent tabelaRoot = loader.load();
        this.tabelaController = loader.getController();
        this.tabelaNode = tabelaRoot;

        tabelaController.setOnAgendamentoSelecionado(this::preencherDetalhesAgendamento);
        tabelaController.setUsuarioLogado(usuarioLogado);

        if (gradeScroll != null) {
            gradeScroll.setContent(tabelaRoot);
        } else if (gradeGrid != null) {
            Parent parent = gradeGrid.getParent();
            if (parent instanceof Pane) {
                Pane p = (Pane) parent;
                int idx = p.getChildren().indexOf(gradeGrid);
                if (idx >= 0) p.getChildren().set(idx, tabelaRoot);
            }
        } else if (topHBox != null) {
            Parent parent = topHBox.getParent();
            if (parent instanceof VBox) {
                VBox vb = (VBox) parent;
                int idx = vb.getChildren().indexOf(topHBox);
                if (idx >= 0) vb.getChildren().add(idx + 1, tabelaRoot);
            }
        } else {
            Stage st = new Stage();
            st.initModality(Modality.NONE);
            st.setTitle("Visualização de Agendamentos (Tabela)");
            st.setScene(new Scene(tabelaRoot));
            st.show();
            if (labelMensagem != null) { labelMensagem.setStyle("-fx-text-fill:orange;"); labelMensagem.setText("Tabela aberta em janela separada."); }
        }

        aplicarFiltrosNaTabela();
    }

    @FXML public void acaoAplicarFiltro() { aplicarFiltrosNaTabela(); }

    @FXML public void acaoLimparFiltro() {
        if (filtroData != null) filtroData.setValue(LocalDate.now());
        if (filtroMedicoField != null) filtroMedicoField.setText("");
        if (filtroMostrarCancelados != null) filtroMostrarCancelados.setSelected(false);
        aplicarFiltrosNaTabela();
    }

    @FXML
    public void acaoToggleMostrarCancelados() {
        if (tabelaController != null && filtroMostrarCancelados != null) {
            tabelaController.setMostrarCancelados(filtroMostrarCancelados.isSelected());
            tabelaController.recarregarGrade();
        }
    }

    private void aplicarFiltrosNaTabela() {
        if (tabelaController == null) return;

        if (usuarioLogado != null && usuarioLogado.getTipoUsuario() == TipoUsuario.MEDICO) {
            Long pessoaId = usuarioLogado.getPessoa() != null ? usuarioLogado.getPessoa().getIdPessoa() : null;
            if (pessoaId != null) {
                tabelaController.setFiltroMedicoId(pessoaId);
            } else {
                tabelaController.setFiltroMedicoId(null);
            }
        } else {
            Medico m = null;
            if (filtroMedicoField != null && !filtroMedicoField.getText().isBlank()) {
                List<Medico> medicos = medicoDAO.listarTodos();
                for (Medico mm : medicos) {
                    if (mm != null && mm.getNome() != null && mm.getNome().equalsIgnoreCase(filtroMedicoField.getText().trim())) {
                        m = mm;
                        break;
                    }
                }
            }
            tabelaController.setFiltroMedicoId(m != null ? m.getIdPessoa() : null);
        }

        tabelaController.setDataProvider(filtroData != null ? filtroData.getValue() : LocalDate.now());
        if (filtroMostrarCancelados != null) tabelaController.setMostrarCancelados(filtroMostrarCancelados.isSelected());
        tabelaController.setUsuarioLogado(usuarioLogado);
        tabelaController.recarregarGrade();
    }
}
