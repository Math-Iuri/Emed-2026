package com.emed.controller;

import com.emed.config.DBConfig;
import com.emed.dao.AgendaMedicoDAO;
import com.emed.dao.MedicoDAO;
import com.emed.model.AgendaMedico;
import com.emed.model.Medico;
import com.emed.model.Usuario;
import com.emed.model.TipoUsuario;
import com.emed.service.AgendaMedicoService;
import jakarta.persistence.EntityManagerFactory;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.input.MouseButton;
import javafx.util.StringConverter;
import com.emed.util.SelectionDialogUtil;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;

/**
 * Controller para cadastro de agenda do médico.
 * - Agenda Padrão: sempre 7 linhas (Segunda..Domingo) — não pode excluir, apenas editar.
 * - Exceções: datas específicas; podem ser adicionadas/excluídas.
 * - Seleção de médico via SelectionDialogUtil; botão Limpar para limpar seleção.
 */
public class AgendaMedicoController {

    @FXML private TableView<AgendaMedico> tabelaPadrao;
    @FXML private TableColumn<AgendaMedico, String> colPadraoDia;
    @FXML private TableColumn<AgendaMedico, String> colPadraoInicio;
    @FXML private TableColumn<AgendaMedico, String> colPadraoFim;
    @FXML private TableColumn<AgendaMedico, String> colPadraoIntervalo;
    @FXML private TableColumn<AgendaMedico, String> colPadraoAtivo;

    @FXML private TableView<AgendaMedico> tabelaExcecoes;
    @FXML private TableColumn<AgendaMedico, String> colExcData;
    @FXML private TableColumn<AgendaMedico, String> colExcInicio;
    @FXML private TableColumn<AgendaMedico, String> colExcFim;
    @FXML private TableColumn<AgendaMedico, String> colExcIntervalo;
    @FXML private TableColumn<AgendaMedico, String> colExcAtivo;

    @FXML private TextField campoBuscaMedico;
    @FXML private Button btnSelecionarMedico;
    @FXML private Button btnLimparMedico;

    @FXML private TextField campoInicio;
    @FXML private TextField campoFim;
    @FXML private TextField campoIntervaloInicio;
    @FXML private TextField campoIntervaloFim;
    @FXML private DatePicker campoDataExcecao;
    @FXML private CheckBox campoAtivo;
    @FXML private Label labelMensagem;

    @FXML private Button btnNovo;
    @FXML private Button btnSalvar;
    @FXML private Button btnExcluir;
    @FXML private Button btnCriarPadrao;

    private final AgendaMedicoService agendaService;
    private final MedicoDAO medicoDAO;
    private final AgendaMedicoDAO agendaDAO;

    private Medico medicoSelecionado;
    private Usuario usuarioLogado;
    private final DateTimeFormatter timeFmt = DateTimeFormatter.ofPattern("HH:mm");

    // callback para notificar alterações (p.ex. recarregar grade de agendamentos)
    private Runnable onAgendaChanged;

    public AgendaMedicoController() {
        EntityManagerFactory emf = DBConfig.criarEntityManagerFactory();
        this.agendaService = new AgendaMedicoService();
        this.medicoDAO = new MedicoDAO(emf);
        this.agendaDAO = new AgendaMedicoDAO(emf);
    }

    @FXML
    public void initialize() {
        // Colunas padrão
        colPadraoDia.setCellValueFactory(cell -> new javafx.beans.property.SimpleStringProperty(traduzDia(cell.getValue().getDiaSemana(), cell.getValue().getDataExcecao())));
        colPadraoInicio.setCellValueFactory(cell -> new javafx.beans.property.SimpleStringProperty(cell.getValue().getInicio() != null ? cell.getValue().getInicio().toString() : ""));
        colPadraoFim.setCellValueFactory(cell -> new javafx.beans.property.SimpleStringProperty(cell.getValue().getFim() != null ? cell.getValue().getFim().toString() : ""));
        colPadraoIntervalo.setCellValueFactory(cell -> new javafx.beans.property.SimpleStringProperty(
                (cell.getValue().getIntervaloInicio() != null ? cell.getValue().getIntervaloInicio().toString() : "-")
                        + " - " + (cell.getValue().getIntervaloFim() != null ? cell.getValue().getIntervaloFim().toString() : "-")));
        colPadraoAtivo.setCellValueFactory(cell -> new javafx.beans.property.SimpleStringProperty(cell.getValue().isAtivo() ? "Sim" : "Não"));

        // Colunas exceções
        colExcData.setCellValueFactory(cell -> new javafx.beans.property.SimpleStringProperty(cell.getValue().getDataExcecao() != null ? cell.getValue().getDataExcecao().toString() : ""));
        colExcInicio.setCellValueFactory(cell -> new javafx.beans.property.SimpleStringProperty(cell.getValue().getInicio() != null ? cell.getValue().getInicio().toString() : ""));
        colExcFim.setCellValueFactory(cell -> new javafx.beans.property.SimpleStringProperty(cell.getValue().getFim() != null ? cell.getValue().getFim().toString() : ""));
        colExcIntervalo.setCellValueFactory(cell -> new javafx.beans.property.SimpleStringProperty(
                (cell.getValue().getIntervaloInicio() != null ? cell.getValue().getIntervaloInicio().toString() : "-")
                        + " - " + (cell.getValue().getIntervaloFim() != null ? cell.getValue().getIntervaloFim().toString() : "-")));
        colExcAtivo.setCellValueFactory(cell -> new javafx.beans.property.SimpleStringProperty(cell.getValue().isAtivo() ? "Sim" : "Não"));

        // seleção nas tabelas
        tabelaPadrao.getSelectionModel().selectedItemProperty().addListener((obs, oldV, newV) -> {
            if (newV != null) carregarParaEdicao(newV);
        });
        tabelaExcecoes.getSelectionModel().selectedItemProperty().addListener((obs, oldV, newV) -> {
            if (newV != null) carregarParaEdicao(newV);
        });

        // botões
        if (btnSelecionarMedico != null) btnSelecionarMedico.setOnAction(ev -> abrirDialogoMedico());
        if (btnLimparMedico != null) btnLimparMedico.setOnAction(ev -> acaoLimparMedico());
        if (btnNovo != null) btnNovo.setOnAction(ev -> acaoNovo());
        if (btnSalvar != null) btnSalvar.setOnAction(ev -> acaoSalvar());
        if (btnExcluir != null) btnExcluir.setOnAction(ev -> acaoExcluir());
        if (btnCriarPadrao != null) btnCriarPadrao.setOnAction(ev -> acaoCriarPadrao());

        carregarTabela();
    }

    public void setOnAgendaChanged(Runnable r) { this.onAgendaChanged = r; }

    /**
     * Define o usuário logado. Se o usuário for do tipo MEDICO, trava a tela
     * na agenda dele: preenche automaticamente o médico selecionado e desabilita
     * os botões "Selecionar" e "Limpar" para impedir acesso à agenda de outro médico.
     */
    public void setUsuarioLogado(Usuario usuario) {
        this.usuarioLogado = usuario;

        if (usuario != null && usuario.getTipoUsuario() == TipoUsuario.MEDICO) {
            Long pessoaId = usuario.getPessoa() != null ? usuario.getPessoa().getIdPessoa() : null;
            if (pessoaId != null) {
                Medico medico = medicoDAO.buscarPorId(pessoaId);
                if (medico != null) {
                    this.medicoSelecionado = medico;
                    if (campoBuscaMedico != null) campoBuscaMedico.setText(medico.getNome());
                    carregarTabela();
                }
            }
            if (btnSelecionarMedico != null) btnSelecionarMedico.setDisable(true);
            if (btnLimparMedico != null) btnLimparMedico.setDisable(true);
        } else {
            if (btnSelecionarMedico != null) btnSelecionarMedico.setDisable(false);
            if (btnLimparMedico != null) btnLimparMedico.setDisable(false);
        }
    }

    private void abrirDialogoMedico() {
        if (usuarioLogado != null && usuarioLogado.getTipoUsuario() == TipoUsuario.MEDICO) {
            // médico não pode selecionar a agenda de outro médico
            return;
        }
        try {
            List<Medico> medicos = medicoDAO.listarTodos();
            if (medicos == null || medicos.isEmpty()) {
                labelMensagem.setStyle("-fx-text-fill:orange;");
                labelMensagem.setText("Nenhum médico cadastrado.");
                return;
            }
            // filtrar apenas médicos ativos
            List<Medico> ativos = new ArrayList<>();
            for (Medico m : medicos) if (m != null && m.isAtivo()) ativos.add(m);
            if (ativos.isEmpty()) {
                labelMensagem.setStyle("-fx-text-fill:orange;");
                labelMensagem.setText("Nenhum médico ativo disponível.");
                return;
            }

            String filtro = campoBuscaMedico != null ? campoBuscaMedico.getText() : null;
            List<Medico> filtrados = medicoDAO.filtrarPorNome(ativos, filtro);

            TableColumn<Medico, String> colNome = new TableColumn<>("Nome");
            colNome.setCellValueFactory(cell -> new javafx.beans.property.SimpleStringProperty(cell.getValue().getNome()));
            colNome.setPrefWidth(260);

            TableColumn<Medico, String> colTel = new TableColumn<>("Telefone");
            colTel.setCellValueFactory(cell -> new javafx.beans.property.SimpleStringProperty(cell.getValue().getTelefone() != null ? cell.getValue().getTelefone() : ""));
            colTel.setPrefWidth(140);

            Medico sel = SelectionDialogUtil.abrirDialogoSelecao("Selecionar Médico", filtrados, List.of(colNome, colTel));
            if (sel != null) {
                this.medicoSelecionado = medicoDAO.buscarPorId(sel.getIdPessoa());
                campoBuscaMedico.setText(sel.getNome());
                carregarTabela();
                labelMensagem.setText("");
            }
        } catch (Exception e) {
            e.printStackTrace();
            labelMensagem.setStyle("-fx-text-fill:red;");
            labelMensagem.setText("Erro ao abrir diálogo de médicos: " + e.getMessage());
        }
    }

    private void acaoLimparMedico() {
        if (usuarioLogado != null && usuarioLogado.getTipoUsuario() == TipoUsuario.MEDICO) {
            // médico não pode limpar a seleção e acessar agenda de outro médico
            return;
        }
        this.medicoSelecionado = null;
        campoBuscaMedico.setText("");
        tabelaPadrao.getItems().clear();
        tabelaExcecoes.getItems().clear();
        acaoNovo();
    }

    private void carregarTabela() {
        tabelaPadrao.getItems().clear();
        tabelaExcecoes.getItems().clear();

        if (medicoSelecionado == null) {
            // exibir 7 linhas vazias na tabela padrão para visualização/edição
            List<AgendaMedico> padrao = criarLinhasPadraoVazias();
            tabelaPadrao.setItems(FXCollections.observableArrayList(padrao));
            return;
        }

        // carregar todas as agendas do médico
        List<AgendaMedico> todas = agendaService.listarTodos();
        List<AgendaMedico> porMedico = new ArrayList<>();
        for (AgendaMedico a : todas) {
            if (a != null && a.getMedico() != null && Objects.equals(a.getMedico().getIdPessoa(), medicoSelecionado.getIdPessoa())) {
                porMedico.add(a);
            }
        }

        // separar padrão (diaSemana != null && dataExcecao == null) e exceções (dataExcecao != null)
        Map<Integer, AgendaMedico> mapaPadrao = new HashMap<>();
        List<AgendaMedico> excecoes = new ArrayList<>();
        for (AgendaMedico a : porMedico) {
            if (a.getDataExcecao() != null) excecoes.add(a);
            else if (a.getDiaSemana() != null) mapaPadrao.put(a.getDiaSemana(), a);
        }

        // montar lista padrão com 7 linhas (1..7)
        List<AgendaMedico> padrao = new ArrayList<>();
        for (int d = 1; d <= 7; d++) {
            AgendaMedico a = mapaPadrao.get(d);
            if (a == null) {
                a = new AgendaMedico();
                a.setMedico(medicoSelecionado);
                a.setDiaSemana(d);
                a.setAtivo(false);
            }
            padrao.add(a);
        }

        tabelaPadrao.setItems(FXCollections.observableArrayList(padrao));
        tabelaExcecoes.setItems(FXCollections.observableArrayList(excecoes));
    }

    private List<AgendaMedico> criarLinhasPadraoVazias() {
        List<AgendaMedico> padrao = new ArrayList<>();
        for (int d = 1; d <= 7; d++) {
            AgendaMedico a = new AgendaMedico();
            a.setDiaSemana(d);
            a.setAtivo(false);
            padrao.add(a);
        }
        return padrao;
    }

    private void carregarParaEdicao(AgendaMedico a) {
        if (a == null) return;
        // preencher campos do formulário
        campoInicio.setText(a.getInicio() != null ? a.getInicio().toString() : "");
        campoFim.setText(a.getFim() != null ? a.getFim().toString() : "");
        campoIntervaloInicio.setText(a.getIntervaloInicio() != null ? a.getIntervaloInicio().toString() : "");
        campoIntervaloFim.setText(a.getIntervaloFim() != null ? a.getIntervaloFim().toString() : "");
        campoDataExcecao.setValue(a.getDataExcecao());
        campoAtivo.setSelected(a.isAtivo());
        labelMensagem.setText("");
    }

    @FXML
    public void acaoNovo() {
        tabelaPadrao.getSelectionModel().clearSelection();
        tabelaExcecoes.getSelectionModel().clearSelection();
        campoInicio.clear();
        campoFim.clear();
        campoIntervaloInicio.clear();
        campoIntervaloFim.clear();
        campoDataExcecao.setValue(null);
        campoAtivo.setSelected(true);
        labelMensagem.setText("");
    }

    @FXML
    public void acaoSalvar() {
        try {
            if (medicoSelecionado == null) {
                labelMensagem.setStyle("-fx-text-fill:red;");
                labelMensagem.setText("Selecione um médico antes de salvar a agenda.");
                return;
            }

            // determinar se estamos editando uma exceção ou uma linha padrão selecionada
            AgendaMedico selPadrao = tabelaPadrao.getSelectionModel().getSelectedItem();
            AgendaMedico selExc = tabelaExcecoes.getSelectionModel().getSelectedItem();
            AgendaMedico a = selExc != null ? selExc : selPadrao;

            boolean isExcecao = selExc != null;

            if (a == null) {
                // criar novo registro (se dataExcecao preenchida => exceção, senão não permite criar sem dia)
                if (campoDataExcecao.getValue() == null) {
                    labelMensagem.setStyle("-fx-text-fill:red;");
                    labelMensagem.setText("Selecione uma linha da tabela para editar ou preencha Data Exceção para criar uma exceção.");
                    return;
                }
                a = new AgendaMedico();
            }

            // parse horários com tratamento
            LocalTime inicio = parseTimeSafe(campoInicio.getText());
            LocalTime fim = parseTimeSafe(campoFim.getText());
            LocalTime intInicio = parseTimeSafe(campoIntervaloInicio.getText());
            LocalTime intFim = parseTimeSafe(campoIntervaloFim.getText());
            LocalDate dataExc = campoDataExcecao.getValue();
            boolean ativo = campoAtivo.isSelected();

            if (inicio == null || fim == null) {
                labelMensagem.setStyle("-fx-text-fill:red;");
                labelMensagem.setText("Informe horários válidos de início e fim (HH:mm).");
                return;
            }
            if (!inicio.isBefore(fim)) {
                labelMensagem.setStyle("-fx-text-fill:red;");
                labelMensagem.setText("Horário de início deve ser antes do fim.");
                return;
            }
            if ((intInicio != null && intFim == null) || (intInicio == null && intFim != null)) {
                labelMensagem.setStyle("-fx-text-fill:red;");
                labelMensagem.setText("Informe ambos os horários do intervalo ou deixe ambos vazios.");
                return;
            }
            if (intInicio != null && !(intInicio.isAfter(inicio) || intInicio.equals(inicio)) ) {
                labelMensagem.setStyle("-fx-text-fill:red;");
                labelMensagem.setText("Início do intervalo deve ser dentro do expediente.");
                return;
            }
            if (intFim != null && !(intFim.isBefore(fim) || intFim.equals(fim))) {
                labelMensagem.setStyle("-fx-text-fill:red;");
                labelMensagem.setText("Fim do intervalo deve ser dentro do expediente.");
                return;
            }

            a.setMedico(medicoSelecionado);
            a.setInicio(inicio);
            a.setFim(fim);
            a.setIntervaloInicio(intInicio);
            a.setIntervaloFim(intFim);
            a.setDataExcecao(dataExc);
            a.setAtivo(ativo);

            // se for padrão (sem dataExcecao), garantir diaSemana
            if (dataExc == null) {
                // se veio de seleção de tabela padrão, mantém diaSemana senão, se não tiver, erro
                if (a.getDiaSemana() == null) {
                    labelMensagem.setStyle("-fx-text-fill:red;");
                    labelMensagem.setText("Informe o dia da semana (edite a linha correspondente na tabela padrão).");
                    return;
                }
                // evitar duplicidade: buscar se já existe registro padrão para esse médico/dia e atualizar id
                List<AgendaMedico> todas = agendaService.listarTodos();
                for (AgendaMedico existing : todas) {
                    if (existing != null && existing.getMedico() != null && existing.getDiaSemana() != null
                            && Objects.equals(existing.getMedico().getIdPessoa(), medicoSelecionado.getIdPessoa())
                            && Objects.equals(existing.getDiaSemana(), a.getDiaSemana())
                            && existing.getDataExcecao() == null) {
                        a.setIdAgenda(existing.getIdAgenda());
                        break;
                    }
                }
            } else {
                // exceção: se já existe exceção para a data e médico, atualizar id
                List<AgendaMedico> todas = agendaService.listarTodos();
                for (AgendaMedico existing : todas) {
                    if (existing != null && existing.getMedico() != null && existing.getDataExcecao() != null
                            && Objects.equals(existing.getMedico().getIdPessoa(), medicoSelecionado.getIdPessoa())
                            && Objects.equals(existing.getDataExcecao(), a.getDataExcecao())) {
                        a.setIdAgenda(existing.getIdAgenda());
                        break;
                    }
                }
            }

            // salvar via service (validações adicionais na service)
            a.setMedico(medicoSelecionado);
            agendaService.salvar(a);

            labelMensagem.setStyle("-fx-text-fill:green;");
            labelMensagem.setText("Agenda salva.");
            carregarTabela();
            acaoNovo();

            if (onAgendaChanged != null) onAgendaChanged.run();

        } catch (Exception e) {
            labelMensagem.setStyle("-fx-text-fill:red;");
            labelMensagem.setText("Erro ao salvar: " + e.getMessage());
            e.printStackTrace();
        }
    }

    @FXML
    public void acaoExcluir() {
        try {
            AgendaMedico sel = tabelaExcecoes.getSelectionModel().getSelectedItem();
            if (sel == null) {
                labelMensagem.setStyle("-fx-text-fill:orange;");
                labelMensagem.setText("Selecione uma exceção para excluir.");
                return;
            }
            if (sel.getIdAgenda() == null) {
                // não persistido ainda, apenas remover da tabela
                tabelaExcecoes.getItems().remove(sel);
                labelMensagem.setStyle("-fx-text-fill:green;");
                labelMensagem.setText("Exceção removida (não persistida).");
                return;
            }
            agendaService.remover(sel.getIdAgenda());
            labelMensagem.setStyle("-fx-text-fill:green;");
            labelMensagem.setText("Exceção excluída.");
            carregarTabela();
            acaoNovo();
            if (onAgendaChanged != null) onAgendaChanged.run();
        } catch (Exception e) {
            labelMensagem.setStyle("-fx-text-fill:red;");
            labelMensagem.setText("Erro ao excluir: " + e.getMessage());
            e.printStackTrace();
        }
    }

    @FXML
    public void acaoCriarPadrao() {
        if (medicoSelecionado == null) {
            labelMensagem.setStyle("-fx-text-fill:orange;");
            labelMensagem.setText("Selecione um médico para criar agenda padrão.");
            return;
        }
        try {
            agendaService.criarAgendaPadraoParaMedico(medicoSelecionado);
            labelMensagem.setStyle("-fx-text-fill:green;");
            labelMensagem.setText("Agenda padrão criada para " + medicoSelecionado.getNome());
            carregarTabela();
            if (onAgendaChanged != null) onAgendaChanged.run();
        } catch (Exception e) {
            labelMensagem.setStyle("-fx-text-fill:red;");
            labelMensagem.setText("Erro ao criar agenda padrão: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private LocalTime parseTimeSafe(String txt) {
        if (txt == null) return null;
        String t = txt.trim();
        if (t.isEmpty()) return null;
        try {
            // aceitar 24h HH:mm
            return LocalTime.parse(t, timeFmt);
        } catch (DateTimeParseException ex) {
            try {
                if (t.length() == 4) {
                    String s = t.substring(0,2) + ":" + t.substring(2);
                    return LocalTime.parse(s, timeFmt);
                }
            } catch (Exception ignored) {}
            return null;
        }
    }

    private String traduzDia(Integer diaSemana, LocalDate excecao) {
        if (excecao != null) return "Exceção: " + excecao.toString();
        if (diaSemana == null) return "-";
        switch (diaSemana) {
            case 1: return "Segunda";
            case 2: return "Terça";
            case 3: return "Quarta";
            case 4: return "Quinta";
            case 5: return "Sexta";
            case 6: return "Sábado";
            case 7: return "Domingo";
            default: return String.valueOf(diaSemana);
        }
    }
}