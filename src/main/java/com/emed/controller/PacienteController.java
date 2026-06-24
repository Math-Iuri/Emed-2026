package com.emed.controller;

import com.emed.config.DBConfig;
import com.emed.dao.AgendamentoDAO;
import com.emed.dao.PacienteDAO;
import com.emed.model.Paciente;
import com.emed.model.Pessoa;
import com.emed.service.PacienteService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.*;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

public class PacienteController {

    @FXML private TableView<Paciente> tabelaPacientes;
    @FXML private TableColumn<Paciente, Long>   colId;
    @FXML private TableColumn<Paciente, String> colNome;
    @FXML private TableColumn<Paciente, String> colCpf;
    @FXML private TableColumn<Paciente, String> colTelefone;
    @FXML private TableColumn<Paciente, String> colEmail;
    @FXML private TableColumn<Paciente, String> colResponsavel;

    @FXML private TextField  campoNome;
    @FXML private TextField  campoEmail;
    @FXML private DatePicker campoDataNasc;
    @FXML private TextField  campoCpf;
    @FXML private TextField  campoTelefone;
    @FXML private TextField  campoEndereco;
    @FXML private TextField  campoResponsavelId;
    @FXML private TextField  campoBuscaResponsavel;
    @FXML private TextField  campoBuscaTabela;
    @FXML private Label      labelMensagem;

    private final PacienteService    pacienteService;
    private final PacienteDAO        pacienteDAO;
    private final AgendamentoDAO     agendamentoDAO;
    private final EntityManagerFactory emf;
    private final ObservableList<Paciente> dados = FXCollections.observableArrayList();

    public PacienteController() {
        this.emf             = DBConfig.criarEntityManagerFactory();
        this.pacienteService = new PacienteService();
        this.pacienteDAO     = new PacienteDAO(emf);
        this.agendamentoDAO  = new AgendamentoDAO(emf);
    }

    @FXML
    public void initialize() {
        colId.setCellValueFactory(new javafx.scene.control.cell.PropertyValueFactory<>("idPessoa"));
        colNome.setCellValueFactory(new javafx.scene.control.cell.PropertyValueFactory<>("nome"));
        colCpf.setCellValueFactory(new javafx.scene.control.cell.PropertyValueFactory<>("cpfCnpj"));
        colTelefone.setCellValueFactory(new javafx.scene.control.cell.PropertyValueFactory<>("telefone"));
        colEmail.setCellValueFactory(new javafx.scene.control.cell.PropertyValueFactory<>("email"));
        colResponsavel.setCellValueFactory(cell -> {
            try {
                Pessoa r = cell.getValue().getResponsavel();
                String nome = (r != null) ? r.getNome() : "";
                return new javafx.beans.property.SimpleStringProperty(nome != null ? nome : "");
            } catch (Exception e) {
                return new javafx.beans.property.SimpleStringProperty("");
            }
        });

        tabelaPacientes.setItems(dados);
        tabelaPacientes.getSelectionModel().selectedItemProperty().addListener((obs, oldV, newV) -> {
            if (newV != null) {
                try { carregarParaEdicao(newV); }
                catch (Exception e) { erro("Erro ao carregar paciente: " + e.getMessage()); e.printStackTrace(); }
            }
        });

        carregarTabela();
    }

 
    /** Nome obrigatório, mínimo 6 caracteres, apenas letras, espaços e pontuação */
    private String validarNome(String nome) {
        if (nome == null || nome.trim().isEmpty()) return "Nome é obrigatório.";
        if (nome.trim().length() < 6) return "Nome deve ter pelo menos 6 caracteres.";
        if (!nome.trim().matches("[\\p{L} .'-]+")) return "Nome deve conter apenas letras.";
        if (!nome.trim().contains(" ")) return "Informe o nome completo (nome e sobrenome).";
        return null;
    }



    /** Email obrigatório para maiores, formato básico. */
    private String validarEmail(String email, boolean obrigatorio) {
        if (email == null || email.trim().isEmpty()) {
            return obrigatorio ? "E-mail é obrigatório." : null;
        }
        if (!email.trim().matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) return "E-mail inválido.";
        return null;
    }

    /** CPF (11 dígitos) ou CNPJ (14 dígitos) apenas tamanho. */
    private String validarCpfCnpj(String valor, boolean obrigatorio) {
        if (valor == null || valor.trim().isEmpty()) {
            return obrigatorio ? "CPF/CNPJ é obrigatório." : null;
        }
        String soDigitos = valor.replaceAll("[^0-9]", "");
        if (soDigitos.length() == 11 || soDigitos.length() == 14) return null;
        return "CPF deve ter 11 dígitos ou CNPJ 14 dígitos.";
    }


    /** Data de nascimento obrigatória, não pode ser futura. */
    private String validarDataNascimento(LocalDate data) {
        if (data == null) return "Data de nascimento é obrigatória.";
        if (data.isAfter(LocalDate.now())) return "Data de nascimento não pode ser futura.";
        return null;
    }

    /** Retorna true se a data indica menor de idade < 18 anos */
    private boolean eMenorDeIdade(LocalDate dataNasc) {
        if (dataNasc == null) return false;
        return dataNasc.plusYears(18).isAfter(LocalDate.now());
    }

    /** Verifica se CPF/CNPJ já existe no banco em outro paciente */
    private boolean cpfJaCadastrado(String cpfCnpj, Long idAtual) {
        if (cpfCnpj == null || cpfCnpj.trim().isEmpty()) return false;
        List<Paciente> todos = pacienteDAO.listarTodos();
        for (Paciente p : todos) {
            if (p.getCpfCnpj() != null && p.getCpfCnpj().equalsIgnoreCase(cpfCnpj.trim())) {
                if (idAtual == null || !idAtual.equals(p.getIdPessoa())) return true;
            }
        }
        return false;
    }

    /** Verifica se este paciente é responsável de outro. */
    private boolean eResponsavelDeOutro(Long pacienteId) {
        for (Paciente p : pacienteDAO.listarTodos()) {
            if (p.getResponsavel() != null
                    && p.getResponsavel().getIdPessoa() != null
                    && p.getResponsavel().getIdPessoa().equals(pacienteId)) return true;
        }
        return false;
    }

    /**
     * Verifica se o paciente possui QUALQUER agendamento vinculado (passado,
     * presente ou futuro, cancelado ou não). A exclusão precisa ser bloqueada
     * nesse caso porque a FK no banco não permite remover a pessoa referenciada.
     */
    private boolean temAgendamentoVinculado(Long pacienteId) {
        try {
            return agendamentoDAO.existeAgendamentoPorPaciente(pacienteId);
        } catch (Exception ex) {
            ex.printStackTrace();
            // Em caso de falha na verificação, é mais seguro bloquear a exclusão
            // do que arriscar deixar passar e quebrar na FK do banco.
            return true;
        }
    }

    private void carregarTabela() {
        dados.clear();
        List<Paciente> lista = pacienteService.listarTodos();
        if (lista != null) dados.addAll(lista);
    }

    private void carregarParaEdicao(Paciente p) {
        Paciente fresco = pacienteDAO.buscarPorId(p.getIdPessoa());
        if (fresco == null) fresco = p;

        safeSetText(campoNome,     fresco.getNome());
        safeSetText(campoEmail,    fresco.getEmail());
        safeSetText(campoCpf,      fresco.getCpfCnpj());
        safeSetText(campoTelefone, fresco.getTelefone());
        safeSetText(campoEndereco, fresco.getEndereco());
        if (campoDataNasc != null) campoDataNasc.setValue(fresco.getDataNascimento());
        if (campoResponsavelId != null) {
            campoResponsavelId.setText(
                fresco.getResponsavel() != null ? String.valueOf(fresco.getResponsavel().getIdPessoa()) : "");
        }
        labelMensagem.setText("");
    }

    @FXML
    public void acaoNovo() {
        tabelaPacientes.getSelectionModel().clearSelection();
        safeClear(campoNome, campoEmail, campoCpf, campoTelefone, campoEndereco, campoResponsavelId, campoBuscaResponsavel);
        if (campoDataNasc != null) campoDataNasc.setValue(null);
        labelMensagem.setText("");
    }

    @FXML
    public void acaoSalvar() {
        try {
            String    nome      = txt(campoNome);
            String    email     = txt(campoEmail);
            LocalDate dataNasc  = campoDataNasc != null ? campoDataNasc.getValue() : null;
            String    cpf       = txt(campoCpf);
            String    telefone  = txt(campoTelefone);
            String    endereco  = txt(campoEndereco);
            String    respIdTxt = txt(campoResponsavelId);

            Paciente atual = tabelaPacientes.getSelectionModel().getSelectedItem();
            Long idAtual = atual != null ? atual.getIdPessoa() : null;

            String erroNome = validarNome(nome);
            if (erroNome != null) { erro(erroNome); return; }

            // Data de nascimento obrigatória
            String erroData = validarDataNascimento(dataNasc);
            if (erroData != null) { erro(erroData); return; }

            boolean menor = eMenorDeIdade(dataNasc);
            boolean semResponsavel = respIdTxt.isEmpty();

            // Responsável obrigatório para menor
            if (menor && semResponsavel) {
                erro("Paciente menor de idade deve ter um responsável informado.");
                return;
            }

            // CPF obrigatório apenas se NÃO tiver responsável informado
         
            boolean temResponsavel      = !respIdTxt.isEmpty();
            boolean cpfObrigatorio      = !temResponsavel;
            boolean emailObrigatorio    = true;
            if (menor) emailObrigatorio = false;

            String erroCpf = validarCpfCnpj(cpf, cpfObrigatorio);
            
            if (erroCpf != null) { erro(erroCpf); return; }
            
            String erroEmail = validarEmail(email, emailObrigatorio);
            
            if (erroEmail != null) { erro(erroEmail); return; }
            
            // CPF duplicado
            if (!cpf.isEmpty() && cpfJaCadastrado(cpf, idAtual)) {
                Alert alert = new Alert(Alert.AlertType.WARNING);
                alert.setTitle("CPF/CNPJ inválido");
                alert.setHeaderText("CPF/CNPJ já cadastrado ou inválido.");
                alert.setContentText("O CPF/CNPJ informado já está vinculado a outro cadastro. Verifique e tente novamente.");
                alert.showAndWait();
                return;
            }

            Paciente p = atual != null ? atual : new Paciente();
            p.setNome(nome);
            p.setEmail(email.isEmpty() ? null : email);
            p.setDataNascimento(dataNasc);
            p.setCpfCnpj(cpf.isEmpty() ? null : cpf);
            p.setTelefone(telefone.isEmpty() ? null : telefone);
            p.setEndereco(endereco.isEmpty() ? null : endereco);

            if (!respIdTxt.isEmpty()) {
                try {
                    Long respId = Long.parseLong(respIdTxt);

                    // Paciente não pode ser responsável de si mesmo
                    if (idAtual != null && idAtual.equals(respId)) {
                        Alert alert = new Alert(Alert.AlertType.WARNING);
                        alert.setTitle("Responsável inválido");
                        alert.setHeaderText("Um paciente não pode ser responsável de si mesmo.");
                        alert.setContentText("Selecione outro responsável ou deixe o campo vazio.");
                        alert.showAndWait();
                        return;
                    }

                    EntityManager em = emf.createEntityManager();
                    Pessoa responsavel;
                    try { responsavel = em.find(Pessoa.class, respId); }
                    finally { em.close(); }

                    if (responsavel == null) {
                        aviso("Responsável não encontrado com o ID informado.");
                        return;
                    }

                    // Responsável não pode ser menor de idade
                    if (responsavel instanceof Paciente respPac && eMenorDeIdade(respPac.getDataNascimento())) {
                        Alert alert = new Alert(Alert.AlertType.WARNING);
                        alert.setTitle("Responsável inválido");
                        alert.setHeaderText("O responsável informado é menor de idade.");
                        alert.setContentText("Apenas pessoas maiores de 18 anos podem ser responsáveis.\nO paciente não será salvo.");
                        alert.showAndWait();
                        p.setResponsavel(null);
                        if (campoResponsavelId != null) campoResponsavelId.clear();
                        carregarTabela();
                        acaoNovo();
                        return;
                    }

                    p.setResponsavel(responsavel);
                } catch (NumberFormatException nfe) {
                    aviso("ID do responsável inválido.");
                    return;
                }
            } else {
                p.setResponsavel(null);
            }

            pacienteService.salvar(p);
            sucesso("Paciente salvo com sucesso.");
            carregarTabela();
            acaoNovo();

        } catch (Exception e) {
            String msg = e.getMessage() != null ? e.getMessage() : "";
            if (msg.toLowerCase().contains("duplicate") || msg.toLowerCase().contains("unique")) {
                Alert alert = new Alert(Alert.AlertType.WARNING);
                alert.setTitle("CPF/CNPJ inválido");
                alert.setHeaderText("CPF/CNPJ já cadastrado ou inválido.");
                alert.setContentText("O CPF/CNPJ ou e-mail informado já existe no sistema.");
                alert.showAndWait();
            } else {
                erro("Erro ao salvar paciente: " + e.getMessage());
                e.printStackTrace();
            }
        }
    }

    @FXML
    public void acaoExcluir() {
        Paciente p = tabelaPacientes.getSelectionModel().getSelectedItem();
        if (p == null) { aviso("Selecione um paciente para excluir."); return; }

        if (eResponsavelDeOutro(p.getIdPessoa())) {
            Alert alert = new Alert(Alert.AlertType.WARNING);
            alert.setTitle("Exclusão bloqueada");
            alert.setHeaderText("Este paciente é responsável de outro paciente.");
            alert.setContentText("Remova o vínculo de responsável antes de excluir.");
            alert.showAndWait();
            return;
        }

        if (temAgendamentoVinculado(p.getIdPessoa())) {
            Alert alert = new Alert(Alert.AlertType.WARNING);
            alert.setTitle("Exclusão bloqueada");
            alert.setHeaderText("Este paciente possui agendamento(s) vinculado(s).");
            alert.setContentText("Não é possível excluir um paciente que já possui agendamentos no sistema, mesmo que antigos ou cancelados. Se necessário, mantenha o cadastro e apenas inative o paciente.");
            alert.showAndWait();
            return;
        }

        try {
            pacienteService.remover(p.getIdPessoa());
            sucesso("Paciente excluído.");
            carregarTabela();
            acaoNovo();
        } catch (Exception e) {
            String msg = e.getMessage() != null ? e.getMessage().toLowerCase() : "";
            if (msg.contains("constraint") || msg.contains("foreign key") || msg.contains("integrity")) {
                Alert alert = new Alert(Alert.AlertType.WARNING);
                alert.setTitle("Exclusão bloqueada");
                alert.setHeaderText("Este paciente possui registros vinculados.");
                alert.setContentText("Não é possível excluir: existem agendamentos ou outros registros associados a este paciente.");
                alert.showAndWait();
            } else {
                erro("Erro ao excluir paciente: " + e.getMessage());
            }
            e.printStackTrace();
        }
    }

    @FXML
    public void acaoBuscarResponsavel() {
        String termo = txt(campoBuscaResponsavel);
        if (termo.isEmpty()) { aviso("Informe nome ou CPF para buscar responsável."); return; }

        List<Paciente> todos = pacienteDAO.listarTodos();
        List<Pessoa> candidatos = new ArrayList<>();
        String t = termo.toLowerCase();
        for (Paciente p : todos) {
            if (p.getNome() != null && p.getNome().toLowerCase().contains(t)) candidatos.add(p);
            else if (p.getCpfCnpj() != null && p.getCpfCnpj().equalsIgnoreCase(termo)) candidatos.add(p);
        }

        if (candidatos.isEmpty()) { aviso("Nenhum responsável encontrado."); return; }

        if (candidatos.size() == 1) {
            Pessoa r = candidatos.get(0);
            if (campoResponsavelId != null) campoResponsavelId.setText(String.valueOf(r.getIdPessoa()));
            sucesso("Responsável selecionado: " + r.getNome());
            return;
        }

        List<String> nomes = candidatos.stream()
                .map(c -> c.getNome() + " — " + (c.getCpfCnpj() != null ? c.getCpfCnpj() : ""))
                .collect(Collectors.toList());
        ChoiceDialog<String> dialog = new ChoiceDialog<>(nomes.get(0), nomes);
        dialog.setTitle("Selecionar Responsável");
        dialog.setHeaderText("Vários candidatos encontrados. Selecione um:");
        dialog.showAndWait().ifPresent(sel -> {
            int idx = nomes.indexOf(sel);
            if (idx >= 0) {
                Pessoa escolhido = candidatos.get(idx);
                if (campoResponsavelId != null) campoResponsavelId.setText(String.valueOf(escolhido.getIdPessoa()));
                sucesso("Responsável selecionado: " + escolhido.getNome());
            }
        });
    }

    @FXML public void acaoLimparResponsavel() {
        safeClear(campoResponsavelId, campoBuscaResponsavel);
    }

    @FXML
    public void acaoBuscarTabela() {
        String termo = txt(campoBuscaTabela);
        if (termo.isEmpty()) { carregarTabela(); return; }
        List<Paciente> filtrados = new ArrayList<>();
        String t = termo.toLowerCase();
        for (Paciente p : pacienteService.listarTodos()) {
            if (p.getNome() != null && p.getNome().toLowerCase().contains(t)) filtrados.add(p);
            else if (p.getCpfCnpj() != null && p.getCpfCnpj().equalsIgnoreCase(termo)) filtrados.add(p);
        }
        dados.clear();
        dados.addAll(filtrados);
    }

    @FXML public void acaoLimparBusca() {
        if (campoBuscaTabela != null) campoBuscaTabela.clear();
        carregarTabela();
    }


    private String txt(TextField f) { return f != null && f.getText() != null ? f.getText().trim() : ""; }
    private void safeSetText(TextField f, String v) { if (f != null) f.setText(v != null ? v : ""); }
    private void safeClear(TextField... fields) { for (TextField f : fields) if (f != null) f.clear(); }

    private void erro(String msg) {
        labelMensagem.setStyle("-fx-text-fill:red;");
        labelMensagem.setText(msg);
    }
    private void aviso(String msg) {
        labelMensagem.setStyle("-fx-text-fill:orange;");
        labelMensagem.setText(msg);
    }
    private void sucesso(String msg) {
        labelMensagem.setStyle("-fx-text-fill:green;");
        labelMensagem.setText(msg);
    }
}