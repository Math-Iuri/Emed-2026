package com.emed.controller;

import com.emed.config.DBConfig;
import com.emed.dao.AgendamentoDAO;
import com.emed.dao.MedicoDAO;
import com.emed.dao.PacienteDAO;
import com.emed.dao.ServicoDAO;
import com.emed.model.Agendamento;
import com.emed.model.AgendamentoStatus;
import com.emed.model.Medico;
import com.emed.model.Paciente;
import com.emed.model.Servico;
import com.emed.model.Usuario;
import com.emed.model.TipoUsuario;
import com.emed.model.SyncStatus;
import com.emed.service.AgendamentoService;
import com.emed.service.AgendaMedicoService;
import com.emed.service.SyncService;
import com.emed.util.SelectionDialogUtil;
import jakarta.persistence.EntityManagerFactory;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.stage.Stage;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class NovoAgendamentoController {

    @FXML private TextField campoBuscaMedico;
    @FXML private Button btnSelecionarMedico;

    @FXML private TextField campoBuscaServico;
    @FXML private Button btnSelecionarServico;

    @FXML private TextField campoBuscaPaciente;
    @FXML private Button btnSelecionarPaciente;

    @FXML private DatePicker campoData;
    @FXML private ListView<String> listHorarios;
    @FXML private TextField campoObservacoes;
    @FXML private Label labelMensagem;
    @FXML private Button btnAgendar;
    @FXML private Button btnCancelar;

    @FXML private CheckBox checkSincronizar;

    private final MedicoDAO medicoDAO;
    private final ServicoDAO servicoDAO;
    private final PacienteDAO pacienteDAO;
    private final AgendamentoDAO agendamentoDAO;
    private final AgendamentoService agendamentoService;
    private final AgendaMedicoService agendaMedicoService;
    private final SyncService syncService;

    private Usuario usuarioLogado;
    private Medico medicoSelecionado;
    private Servico servicoSelecionado;
    private Paciente pacienteSelecionado;

    private final int passoMinutos = 30;

    public NovoAgendamentoController() {
        EntityManagerFactory emf = DBConfig.criarEntityManagerFactory();
        this.medicoDAO = new MedicoDAO(emf);
        this.servicoDAO = new ServicoDAO(emf);
        this.pacienteDAO = new PacienteDAO(emf);
        this.agendamentoDAO = new AgendamentoDAO(emf);
        this.agendamentoService = new AgendamentoService(emf);
        this.agendaMedicoService = new AgendaMedicoService();
        this.syncService = new SyncService();
    }

    @FXML
    public void initialize() {
        if (campoData != null) {
            campoData.setValue(LocalDate.now());
            campoData.valueProperty().addListener((obs, oldV, newV) -> atualizarHorariosDisponiveis());
        }
        if (listHorarios != null) listHorarios.setItems(FXCollections.observableArrayList());

        if (campoBuscaPaciente != null) campoBuscaPaciente.setEditable(true);

        if (btnSelecionarMedico != null) btnSelecionarMedico.setOnAction(ev -> abrirDialogoMedico());
        if (btnSelecionarServico != null) btnSelecionarServico.setOnAction(ev -> abrirDialogoServico());
        if (btnSelecionarPaciente != null) btnSelecionarPaciente.setOnAction(ev -> abrirDialogoPaciente());
        if (btnAgendar != null) btnAgendar.setOnAction(ev -> acaoAgendar());
        if (btnCancelar != null) btnCancelar.setOnAction(ev -> acaoCancelar());

        if (checkSincronizar != null) checkSincronizar.setSelected(true);
    }

    public void setUsuarioLogado(Usuario usuario) {
        this.usuarioLogado = usuario;
        if (usuario != null && usuario.getTipoUsuario() == TipoUsuario.MEDICO) {
            Long pessoaId = usuario.getPessoa() != null ? usuario.getPessoa().getIdPessoa() : null;
            if (pessoaId != null) {
                Medico m = medicoDAO.buscarPorId(pessoaId);
                if (m != null) {
                    this.medicoSelecionado = m;
                    campoBuscaMedico.setText(m.getNome());
                    if (btnSelecionarMedico != null) btnSelecionarMedico.setDisable(true);
                    carregarServicosDoMedico(m);
                    atualizarHorariosDisponiveis();
                }
            }
        } else {
            if (btnSelecionarMedico != null) btnSelecionarMedico.setDisable(false);
        }
    }

    @FXML
    public void abrirDialogoMedico() {
        try {
            List<Medico> medicos = medicoDAO.listarTodos();
            if (medicos == null || medicos.isEmpty()) {
                labelMensagem.setStyle("-fx-text-fill:orange;");
                labelMensagem.setText("Nenhum médico cadastrado.");
                return;
            }
            List<Medico> ativos = new ArrayList<>();
            for (Medico m : medicos) if (m != null && m.isAtivo()) ativos.add(m);
            if (ativos.isEmpty()) {
                labelMensagem.setStyle("-fx-text-fill:orange;");
                labelMensagem.setText("Nenhum médico ativo disponível.");
                return;
            }

            String filtro = campoBuscaMedico != null ? campoBuscaMedico.getText() : null;
            List<Medico> filtrados = ativos;
            if (filtro != null && !filtro.trim().isEmpty()) {
                filtrados = new ArrayList<>();
                for (Medico m : ativos) {
                    if (m.getNome() != null && m.getNome().toLowerCase(Locale.ROOT).contains(filtro.toLowerCase(Locale.ROOT))) filtrados.add(m);
                }
            }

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
                carregarServicosDoMedico(sel);
                atualizarHorariosDisponiveis();
            }
        } catch (Exception e) {
            e.printStackTrace();
            labelMensagem.setStyle("-fx-text-fill:red;");
            labelMensagem.setText("Erro ao abrir diálogo de médicos: " + e.getMessage());
        }
    }

    @FXML
    public void abrirDialogoServico() {
        try {
            List<Servico> servs;
            if (medicoSelecionado != null) servs = servicoDAO.listarPorMedico(medicoSelecionado.getIdPessoa());
            else servs = servicoDAO.listarTodos();

            if (servs == null || servs.isEmpty()) {
                labelMensagem.setStyle("-fx-text-fill:orange;");
                labelMensagem.setText("Nenhum serviço disponível.");
                return;
            }

            String filtro = campoBuscaServico != null ? campoBuscaServico.getText() : null;
            List<Servico> filtrados = filtrarServicosPorNome(servs, filtro);

            TableColumn<Servico, String> colNome = new TableColumn<>("Serviço");
            colNome.setCellValueFactory(new PropertyValueFactory<>("nome"));
            colNome.setPrefWidth(260);

            TableColumn<Servico, String> colDur = new TableColumn<>("Duração (min)");
            colDur.setCellValueFactory(cell -> new javafx.beans.property.SimpleStringProperty(
                    cell.getValue().getDuracaoMinutos() != null ? String.valueOf(cell.getValue().getDuracaoMinutos()) : "-"));
            colDur.setPrefWidth(100);

            Servico sel = SelectionDialogUtil.abrirDialogoSelecao("Selecionar Serviço", filtrados, List.of(colNome, colDur));
            if (sel != null) {
                this.servicoSelecionado = sel;
                campoBuscaServico.setText(sel.getNome());
                atualizarHorariosDisponiveis();
            }
        } catch (Exception e) {
            e.printStackTrace();
            labelMensagem.setStyle("-fx-text-fill:red;");
            labelMensagem.setText("Erro ao abrir diálogo de serviços: " + e.getMessage());
        }
    }

    @FXML
    public void abrirDialogoPaciente() {
        try {
            List<Paciente> pacientes = pacienteDAO.listarTodos();
            if (pacientes == null || pacientes.isEmpty()) {
                labelMensagem.setStyle("-fx-text-fill:orange;");
                labelMensagem.setText("Nenhum paciente cadastrado.");
                return;
            }

            String filtro = campoBuscaPaciente != null ? campoBuscaPaciente.getText() : null;
            List<Paciente> filtrados = filtrarPacientesPorNome(pacientes, filtro);

            TableColumn<Paciente, String> colNome = new TableColumn<>("Nome");
            colNome.setCellValueFactory(cell -> new javafx.beans.property.SimpleStringProperty(cell.getValue().getNome()));
            colNome.setPrefWidth(260);

            TableColumn<Paciente, String> colCpf = new TableColumn<>("CPF/CNPJ");
            colCpf.setCellValueFactory(cell -> new javafx.beans.property.SimpleStringProperty(cell.getValue().getCpfCnpj() != null ? cell.getValue().getCpfCnpj() : ""));
            colCpf.setPrefWidth(140);

            Paciente sel = SelectionDialogUtil.abrirDialogoSelecao("Selecionar Paciente", filtrados, List.of(colNome, colCpf));
            if (sel != null) {
                this.pacienteSelecionado = sel;
                campoBuscaPaciente.setText(sel.getNome());
            }
        } catch (Exception e) {
            e.printStackTrace();
            labelMensagem.setStyle("-fx-text-fill:red;");
            labelMensagem.setText("Erro ao abrir diálogo de pacientes: " + e.getMessage());
        }
    }

    private List<Servico> filtrarServicosPorNome(List<Servico> lista, String filtro) {
        if (filtro == null || filtro.trim().isEmpty()) return lista;
        String f = filtro.toLowerCase(Locale.ROOT).trim();
        List<Servico> out = new ArrayList<>();
        for (Servico s : lista) {
            if (s == null) continue;
            String nome = s.getNome() != null ? s.getNome().toLowerCase(Locale.ROOT) : "";
            if (nome.contains(f)) out.add(s);
        }
        return out;
    }

    private List<Paciente> filtrarPacientesPorNome(List<Paciente> lista, String filtro) {
        if (filtro == null || filtro.trim().isEmpty()) return lista;
        String f = filtro.toLowerCase(Locale.ROOT).trim();
        List<Paciente> out = new ArrayList<>();
        for (Paciente p : lista) {
            if (p == null) continue;
            String nome = p.getNome() != null ? p.getNome().toLowerCase(Locale.ROOT) : "";
            String cpf = p.getCpfCnpj() != null ? p.getCpfCnpj().toLowerCase(Locale.ROOT) : "";
            if (nome.contains(f) || cpf.contains(f)) out.add(p);
        }
        return out;
    }

    private void carregarServicosDoMedico(Medico m) {
        if (m == null) {
            servicoSelecionado = null;
            if (campoBuscaServico != null) campoBuscaServico.setText("");
            return;
        }
        List<Servico> servs = servicoDAO.listarPorMedico(m.getIdPessoa());
        if (servs == null || servs.isEmpty()) {
            if (campoBuscaServico != null) campoBuscaServico.setText("");
        }
    }

    /**
     * Separa a lista de agendas, se houver pelo menos uma exceção (dataExcecao != null)
     * para a data consultada, ela substitui totalmente o registro padrão do dia da semana.
     */
    private List<com.emed.model.AgendaMedico> filtrarAplicaveis(List<com.emed.model.AgendaMedico> agendas) {
        List<com.emed.model.AgendaMedico> excecoes = new ArrayList<>();
        List<com.emed.model.AgendaMedico> padrao = new ArrayList<>();
        for (com.emed.model.AgendaMedico a : agendas) {
            if (a == null) continue;
            if (a.getDataExcecao() != null) excecoes.add(a);
            else padrao.add(a);
        }
        return !excecoes.isEmpty() ? excecoes : padrao;
    }

    private void atualizarHorariosDisponiveis() {
        if (listHorarios == null) return;
        listHorarios.getItems().clear();
        labelMensagem.setText("");

        if (medicoSelecionado == null) {
            labelMensagem.setStyle("-fx-text-fill:orange;");
            labelMensagem.setText("Selecione um médico antes de ver horários.");
            return;
        }
        LocalDate data = campoData != null ? campoData.getValue() : null;
        if (data == null) {
            labelMensagem.setStyle("-fx-text-fill:orange;");
            labelMensagem.setText("Selecione uma data.");
            return;
        }

        LocalDate hoje = LocalDate.now();
        if (data.isBefore(hoje)) {
            labelMensagem.setStyle("-fx-text-fill:red;");
            labelMensagem.setText("Não é permitido agendar em datas anteriores.");
            return;
        }

        int duracao = 30;
        if (servicoSelecionado != null && servicoSelecionado.getDuracaoMinutos() != null) {
            duracao = servicoSelecionado.getDuracaoMinutos();
        }

        List<com.emed.model.AgendaMedico> agendasBrutas = agendaMedicoService.listarPorMedicoEData(medicoSelecionado.getIdPessoa(), data);
        if (agendasBrutas == null || agendasBrutas.isEmpty()) {
            labelMensagem.setStyle("-fx-text-fill:orange;");
            labelMensagem.setText("Médico sem agenda para a data selecionada. Cadastre a agenda em 'Agenda do Médico'.");
            return;
        }

        // Exceção sobrescreve totalmente o registro padrão do dia da semana para essa data.
        List<com.emed.model.AgendaMedico> agendas = filtrarAplicaveis(agendasBrutas);

        boolean temExcecaoAtiva = false;
        boolean temExcecaoInativa = false;
        for (com.emed.model.AgendaMedico a : agendas) {
            if (a.getDataExcecao() != null) {
                if (Boolean.FALSE.equals(a.isAtivo())) temExcecaoInativa = true;
                else temExcecaoAtiva = true;
            }
        }
        if (temExcecaoInativa && !temExcecaoAtiva) {
            labelMensagem.setStyle("-fx-text-fill:orange;");
            labelMensagem.setText("Neste dia o médico não atende (exceção marcada como inativa).");
            return;
        }

        List<String> slotsVisiveis = new ArrayList<>();

        for (com.emed.model.AgendaMedico a : agendas) {
            if (!a.isAtivo()) continue;
            if (a.getInicio() == null || a.getFim() == null) continue;
            java.time.LocalTime inicio = a.getInicio();
            java.time.LocalTime fim = a.getFim();
            java.time.LocalTime intervaloInicio = a.getIntervaloInicio();
            java.time.LocalTime intervaloFim = a.getIntervaloFim();

            java.time.LocalDateTime cursor = java.time.LocalDateTime.of(data, inicio);
            java.time.LocalDateTime fimExpediente = java.time.LocalDateTime.of(data, fim);

            while (!cursor.plusMinutes(duracao).isAfter(fimExpediente)) {
                java.time.LocalTime slotTime = cursor.toLocalTime();

                if (data.equals(LocalDate.now())) {
                    java.time.LocalTime agora = java.time.LocalTime.now();
                    if (slotTime.isBefore(agora)) {
                        cursor = cursor.plusMinutes(passoMinutos);
                        continue;
                    }
                }

                boolean dentroIntervalo = false;
                if (intervaloInicio != null && intervaloFim != null) {
                    if (!slotTime.isBefore(intervaloInicio) && slotTime.isBefore(intervaloFim)) {
                        dentroIntervalo = true;
                    }
                }

                if (!dentroIntervalo) {
                    boolean conflito = false;
                    try {
                        conflito = agendamentoDAO.existeConflito(medicoSelecionado.getIdPessoa(), cursor, duracao);
                    } catch (Throwable t) {
                        conflito = false;
                    }
                    if (!conflito) {
                        String txt = String.format("%02d:%02d", slotTime.getHour(), slotTime.getMinute());
                        if (!slotsVisiveis.contains(txt)) slotsVisiveis.add(txt);
                    }
                }

                cursor = cursor.plusMinutes(passoMinutos);
            }
        }

        if (slotsVisiveis.isEmpty()) {
            labelMensagem.setStyle("-fx-text-fill:orange;");
            labelMensagem.setText("Nenhum horário disponível para a data/serviço selecionado.");
        } else {
            listHorarios.setItems(FXCollections.observableArrayList(slotsVisiveis));
        }
    }

    @FXML
    public void acaoCancelar() {
        try {
            Stage st = (Stage) btnCancelar.getScene().getWindow();
            st.close();
        } catch (Exception ignored) {}
    }

    @FXML
    public void acaoAgendar() {
        try {
            if (medicoSelecionado == null || servicoSelecionado == null) {
                labelMensagem.setStyle("-fx-text-fill:red;");
                labelMensagem.setText("Preencha médico e serviço.");
                return;
            }

            if (pacienteSelecionado == null) {
                String textoPaciente = campoBuscaPaciente != null ? campoBuscaPaciente.getText() : null;
                if (textoPaciente == null || textoPaciente.trim().isEmpty()) {
                    labelMensagem.setStyle("-fx-text-fill:red;");
                    labelMensagem.setText("Informe o paciente (digite ou selecione).");
                    return;
                } else {
                    labelMensagem.setStyle("-fx-text-fill:orange;");
                    labelMensagem.setText("Selecione um paciente existente ou cadastre antes.");
                    return;
                }
            }

            LocalDate data = campoData != null ? campoData.getValue() : null;
            if (data == null) {
                labelMensagem.setStyle("-fx-text-fill:red;");
                labelMensagem.setText("Selecione uma data.");
                return;
            }

            String horarioTxt = listHorarios.getSelectionModel().getSelectedItem();
            if (horarioTxt == null || horarioTxt.trim().isEmpty()) {
                labelMensagem.setStyle("-fx-text-fill:red;");
                labelMensagem.setText("Selecione um horário disponível.");
                return;
            }

            String[] parts = horarioTxt.split(":");
            int h = Integer.parseInt(parts[0]);
            int m = Integer.parseInt(parts[1]);
            LocalDateTime dataHora = LocalDateTime.of(data, LocalTime.of(h, m));

            if (data.equals(LocalDate.now()) && dataHora.isBefore(LocalDateTime.now())) {
                labelMensagem.setStyle("-fx-text-fill:red;");
                labelMensagem.setText("Não é permitido agendar em horário passado.");
                return;
            }

            int duracao = servicoSelecionado.getDuracaoMinutos() != null ? servicoSelecionado.getDuracaoMinutos() : 30;

            Agendamento a = new Agendamento();
            a.setMedico(medicoSelecionado);
            a.setPaciente(pacienteSelecionado);
            a.setServico(servicoSelecionado);
            a.setDataHora(dataHora);
            a.setDuracaoMinutos(duracao);
            a.setObservacoes(campoObservacoes != null ? campoObservacoes.getText() : null);

            // usuário obrigatório
            if (usuarioLogado == null) {
                labelMensagem.setStyle("-fx-text-fill:red;");
                labelMensagem.setText("Erro: usuário não autenticado. Faça login novamente.");
                return;
            }

            // aflag de sincronização
            boolean sync = checkSincronizar == null ? true : checkSincronizar.isSelected();
            a.setSincronizarComGoogle(sync);

            // se não sincronizar, marcar NAO_SINCRONIZAR localmente 
            if (!sync) {
                a.setStatusSincronizacao(SyncStatus.NAO_SINCRONIZAR);
            }

            Agendamento salvo = agendamentoService.agendar(a, usuarioLogado);

            labelMensagem.setStyle("-fx-text-fill:green;");
            labelMensagem.setText("Agendamento criado.");
            Stage st = (Stage) btnAgendar.getScene().getWindow();
            st.close();

        } catch (IllegalArgumentException iae) {
            labelMensagem.setStyle("-fx-text-fill:red;");
            labelMensagem.setText("Erro: " + iae.getMessage());
        } catch (Exception e) {
            e.printStackTrace();
            labelMensagem.setStyle("-fx-text-fill:red;");
            labelMensagem.setText("Erro ao agendar: " + e.getMessage());
        }
    }
}