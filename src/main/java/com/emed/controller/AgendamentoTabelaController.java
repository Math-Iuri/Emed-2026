package com.emed.controller;

import com.emed.config.DBConfig;
import com.emed.dao.MedicoDAO;
import com.emed.model.Agendamento;
import com.emed.model.Medico;
import com.emed.model.Usuario;
import com.emed.model.TipoUsuario;
import com.emed.service.AgendamentoService;
import com.emed.service.AgendaMedicoService;
import jakarta.persistence.EntityManagerFactory;
import javafx.application.Platform;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.input.MouseButton;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;
import java.util.function.Consumer;
import java.util.stream.Collectors;

public class AgendamentoTabelaController {

    @FXML public TabPane tabPane;
    @FXML public TableView<HorarioLinha> tabelaManha;
    @FXML public TableView<HorarioLinha> tabelaTarde;
    @FXML public TableView<HorarioLinha> tabelaNoite;

    private final AgendamentoService agendamentoService;
    private final AgendaMedicoService agendaMedicoService;
    private final MedicoDAO medicoDAO;

    private Usuario usuarioLogado;
    private Consumer<Agendamento> onAgendamentoSelecionado;

    private final int stepMinutos = 30;
    private final int maxMedicosToLoad = 200;
    private double larguraColMedico = 220.0;

    private boolean mostrarCancelados = false;

    private final List<LocalTime> horariosManha = List.of(
            LocalTime.of(6,0), LocalTime.of(6,30), LocalTime.of(7,0), LocalTime.of(7,30),
            LocalTime.of(8,0), LocalTime.of(8,30), LocalTime.of(9,0), LocalTime.of(9,30),
            LocalTime.of(10,0), LocalTime.of(10,30), LocalTime.of(11,0), LocalTime.of(11,30)
    );

    private final List<LocalTime> horariosTarde = List.of(
            LocalTime.of(12,0), LocalTime.of(12,30), LocalTime.of(13,0), LocalTime.of(13,30),
            LocalTime.of(14,0), LocalTime.of(14,30), LocalTime.of(15,0), LocalTime.of(15,30),
            LocalTime.of(16,0), LocalTime.of(16,30), LocalTime.of(17,0), LocalTime.of(17,30)
    );

    private final List<LocalTime> horariosNoite = List.of(
            LocalTime.of(18,0), LocalTime.of(18,30), LocalTime.of(19,0),
            LocalTime.of(19,30), LocalTime.of(20,0), LocalTime.of(20,30), LocalTime.of(21,0),
            LocalTime.of(21,30), LocalTime.of(22,0), LocalTime.of(22,30), LocalTime.of(23,0),
            LocalTime.of(23,30), LocalTime.of(0,0), LocalTime.of(0,30), LocalTime.of(1,0),
            LocalTime.of(1,30), LocalTime.of(2,0), LocalTime.of(2,30), LocalTime.of(3,0),
            LocalTime.of(3,30), LocalTime.of(4,0), LocalTime.of(4,30), LocalTime.of(5,0),
            LocalTime.of(5,30)
    );

    private LocalDate dataProvider = LocalDate.now();
    private Long filtroMedicoId = null;

    public AgendamentoTabelaController() {
        EntityManagerFactory emf = DBConfig.criarEntityManagerFactory();
        this.agendamentoService = new AgendamentoService(emf);
        this.agendaMedicoService = new AgendaMedicoService();
        this.medicoDAO = new MedicoDAO(emf);
    }

    @FXML
    public void initialize() {
        configurarTabelaBase(tabelaManha);
        configurarTabelaBase(tabelaTarde);
        configurarTabelaBase(tabelaNoite);

        if (tabPane != null) {
            tabPane.getSelectionModel().selectedItemProperty().addListener((obs, oldT, newT) -> {
                if (newT != null) carregarAbaAtiva();
            });
        }
        Platform.runLater(this::carregarAbaAtiva);
    }

    private void configurarTabelaBase(TableView<HorarioLinha> tabela) {
        if (tabela == null) return;
        tabela.getColumns().clear();
        TableColumn<HorarioLinha, LocalTime> colHorario = new TableColumn<>("Horário");
        colHorario.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getHorario()));
        colHorario.setPrefWidth(110);
        colHorario.setMinWidth(110);
        colHorario.setMaxWidth(110);
        colHorario.setSortable(false);
        tabela.getColumns().add(colHorario);
        tabela.setColumnResizePolicy(TableView.UNCONSTRAINED_RESIZE_POLICY);
    }

    private void carregarAbaAtiva() {
        if (tabPane == null || tabPane.getTabs().isEmpty()) return;
        Tab sel = tabPane.getSelectionModel().getSelectedItem();
        if (sel == null) sel = tabPane.getTabs().get(0);
        if (sel == null) return;
        String text = sel.getText() != null ? sel.getText().toLowerCase() : "";
        if (text.contains("manhã") || text.contains("manha")) carregarAba(tabelaManha, horariosManha);
        else if (text.contains("tarde")) carregarAba(tabelaTarde, horariosTarde);
        else carregarAba(tabelaNoite, horariosNoite);
    }

    public void setDataProvider(LocalDate data) { this.dataProvider = data != null ? data : LocalDate.now(); }
    public void setFiltroMedicoId(Long medicoId) { this.filtroMedicoId = medicoId; }
    public void setUsuarioLogado(Usuario usuario) { this.usuarioLogado = usuario; }
    public void setOnAgendamentoSelecionado(Consumer<Agendamento> callback) { this.onAgendamentoSelecionado = callback; }
    public void setLarguraColunaMedico(double px) { this.larguraColMedico = px; }
    public void setMostrarCancelados(boolean mostrar) { this.mostrarCancelados = mostrar; }
    public void recarregarGrade() { carregarAbaAtiva(); }

    private void carregarAba(TableView<HorarioLinha> tabela, List<LocalTime> horarios) {
        if (tabela == null || horarios == null) return;
        final LocalDate data = dataProvider != null ? dataProvider : LocalDate.now();

        List<Medico> medicos = medicoDAO.listarTodos();

        if (filtroMedicoId != null) {
            medicos = medicos.stream().filter(m -> Objects.equals(m.getIdPessoa(), filtroMedicoId)).collect(Collectors.toList());
        } else if (usuarioLogado != null && usuarioLogado.getTipoUsuario() == TipoUsuario.MEDICO) {
            Long pessoaId = usuarioLogado.getPessoa() != null ? usuarioLogado.getPessoa().getIdPessoa() : null;
            if (pessoaId != null) medicos = medicos.stream().filter(m -> Objects.equals(m.getIdPessoa(), pessoaId)).collect(Collectors.toList());
            else medicos = Collections.emptyList();
        }

        final List<Medico> medicosFinal = new ArrayList<>(medicos);
        if (medicosFinal.size() > maxMedicosToLoad) {
            Platform.runLater(() -> {
                tabela.getItems().clear();
                tabela.getColumns().removeIf(c -> !"Horário".equals(c.getText()));
            });
            return;
        }

        montarColunasMedicosComLarguraFixa(tabela, medicosFinal);

        new Thread(() -> {
            try {
                Map<Long, List<Agendamento>> agsPorMed = new HashMap<>();
                for (Medico m : medicosFinal) {
                    List<Agendamento> lista = agendamentoService.listarPorMedicoEntre(m.getIdPessoa(),
                            data.atStartOfDay(), data.atTime(23, 59), usuarioLogado);
                    agsPorMed.put(m.getIdPessoa(), lista != null ? lista : Collections.emptyList());
                }

                List<HorarioLinha> linhas = new ArrayList<>(horarios.size());
                for (LocalTime h : horarios) linhas.add(new HorarioLinha(h));

                for (HorarioLinha linha : linhas) {
                    LocalDateTime slotStart = LocalDateTime.of(data, linha.getHorario());
                    for (Medico m : medicosFinal) {
                        List<Agendamento> lista = agsPorMed.getOrDefault(m.getIdPessoa(), Collections.emptyList());
                        Agendamento encontrado = lista.stream()
                                .filter(a -> {
                                    if (a == null || a.getDataHora() == null) return false;
                                    if (a.getStatus() != null && a.getStatus().name().equalsIgnoreCase("CANCELADO") && !mostrarCancelados) {
                                        return false;
                                    }
                                    LocalDateTime ai = a.getDataHora();
                                    LocalDateTime af = ai.plusMinutes(a.getDuracaoMinutos() != null ? a.getDuracaoMinutos() : 0);
                                    return !slotStart.isBefore(ai) && slotStart.isBefore(af);
                                })
                                .findFirst()
                                .orElse(null);
                        linha.setAgendamentoParaMedico(m.getIdPessoa(), encontrado);
                    }
                }

                Platform.runLater(() -> tabela.setItems(FXCollections.observableArrayList(linhas)));
            } catch (OutOfMemoryError oom) {
                Platform.runLater(() -> {
                    tabela.getItems().clear();
                    tabela.getColumns().removeIf(c -> !"Horário".equals(c.getText()));
                });
            } catch (Throwable t) {
                t.printStackTrace();
            }
        }, "load-grade").start();
    }

    private void montarColunasMedicosComLarguraFixa(TableView<HorarioLinha> tabela, List<Medico> medicos) {
        Platform.runLater(() -> {
            tabela.getColumns().removeIf(c -> !"Horário".equals(c.getText()));
            for (Medico m : medicos) {
                TableColumn<HorarioLinha, Agendamento> col = new TableColumn<>(m.getNome());
                final long medicoId = m.getIdPessoa();
                col.setCellValueFactory(cell -> new SimpleObjectProperty<>(cell.getValue().getAgendamentoParaMedico(medicoId)));
                col.setSortable(false);
                col.setPrefWidth(larguraColMedico);
                col.setMinWidth(larguraColMedico);
                col.setMaxWidth(larguraColMedico);

                col.setCellFactory(tc -> new TableCell<>() {
                    @Override
                    protected void updateItem(Agendamento item, boolean empty) {
                        super.updateItem(item, empty);
                        setText(null);
                        setStyle("");
                        setOnMouseClicked(null);
                        if (empty) return;

                        if (item == null) {
                            LocalTime horario = getTableRow().getItem() != null ? getTableRow().getItem().getHorario() : null;
                            if (horario != null) {
                                LocalDate data = dataProvider != null ? dataProvider : LocalDate.now();
                                LocalDateTime inicio = LocalDateTime.of(data, horario);
                                LocalDateTime fim = inicio.plusMinutes(stepMinutos);
                                boolean disponivel = true;
                                try { disponivel = agendaMedicoService.estaDisponivel(medicoId, inicio, fim); }
                                catch (Exception e) { disponivel = true; }
                                if (!disponivel) setStyle("-fx-background-color:#ffd6d6; -fx-border-color:#e0bcbc;");
                                else setStyle("-fx-background-color:#f0f2f5; -fx-border-color:#e6e9ef;");
                            } else {
                                setStyle("-fx-background-color:#f0f2f5; -fx-border-color:#e6e9ef;");
                            }
                        } else {
                            String paciente = item.getPaciente() != null && item.getPaciente().getNome() != null ? item.getPaciente().getNome() : "";
                            String primeiroNome = paciente.isBlank() ? "—" : paciente.split("\\s+")[0];
                            String serv = item.getServico() != null && item.getServico().getNome() != null ? item.getServico().getNome() : "—";
                            String texto = primeiroNome + " / " + serv;
                            setText(texto);

                            String cor;
                            if (item.getStatus() != null && item.getStatus().name().equalsIgnoreCase("CANCELADO")) {
                                cor = "#ffd6d6";
                            } else if (item.getStatus() != null && item.getStatus().name().equalsIgnoreCase("CONCLUIDO")) {
                                cor = "#d6ffd6";
                            } else {
                                cor = corAzulAlternado(item);
                            }
                            setStyle("-fx-background-color:" + cor + "; -fx-border-color:#2b7fcf; -fx-text-fill:#000000;");

                            setOnMouseClicked(ev -> {
                                if (ev.getButton() == MouseButton.PRIMARY && ev.getClickCount() == 1) {
                                    if (onAgendamentoSelecionado != null) onAgendamentoSelecionado.accept(item);
                                }
                            });
                        }
                    }
                });
                tabela.getColumns().add(col);
            }
        });
    }

    /*private boolean agendamentosIguais(Agendamento a1, Agendamento a2) {
        if (a1 == null || a2 == null) return false;
        String k1 = (a1.getPaciente() != null ? a1.getPaciente().getNome() : "") + "|" + (a1.getServico() != null ? a1.getServico().getNome() : "");
        String k2 = (a2.getPaciente() != null ? a2.getPaciente().getNome() : "") + "|" + (a2.getServico() != null ? a2.getServico().getNome() : "");
        return Objects.equals(k1, k2);
    }*/

    private String corAzulAlternado(Agendamento a) {
        String chave = (a.getPaciente() != null ? a.getPaciente().getNome() : "") + "|" + (a.getServico() != null ? a.getServico().getNome() : "");
        int h = Math.abs(chave.hashCode());
        return (h % 2) == 0 ? "#c0e0ff" : "#7fbfff";
    }

    public static class HorarioLinha {
        private final LocalTime horario;
        private final Map<Long, Agendamento> mapa = new HashMap<>();
        public HorarioLinha(LocalTime horario) { this.horario = horario; }
        public LocalTime getHorario() { return horario; }
        public Agendamento getAgendamentoParaMedico(Long medicoId) { return mapa.get(medicoId); }
        public void setAgendamentoParaMedico(Long medicoId, Agendamento a) { mapa.put(medicoId, a); }
    }
}
