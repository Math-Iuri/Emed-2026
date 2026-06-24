package com.emed.controller;

import com.emed.config.DBConfig;
import com.emed.dao.AgendaMedicoDAO;
import com.emed.dao.AgendamentoDAO;
import com.emed.dao.MedicoDAO;
import com.emed.dao.ServicoDAO;
import com.emed.dao.UsuarioDAO;
import com.emed.model.Agendamento;
import com.emed.model.AgendamentoStatus;
import com.emed.model.Medico;
import com.emed.model.Paciente;
import com.emed.model.Servico;
import com.emed.model.Usuario;
import com.emed.service.UsuarioService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.FlowPane;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public class CadastroMedicoController {

    @FXML private TableView<Medico> tabelaMedicos;
    @FXML private TableColumn<Medico, Long> colMedId;
    @FXML private TableColumn<Medico, String> colMedNome;
    @FXML private TableColumn<Medico, String> colMedCrm;
    @FXML private TableColumn<Medico, String> colMedEmail;
    @FXML private TableColumn<Medico, Boolean> colMedAtivo;
    @FXML private TableColumn<Medico, String> colMedEspecialidade;

    @FXML private TextField campoNome;
    @FXML private TextField campoCrm;
    @FXML private TextField campoEspecialidade;
    @FXML private TextField campoEmail;
    @FXML private TextField campoCpf;
    @FXML private TextField campoTelefone;
    @FXML private TextField campoEndereco;
    @FXML private FlowPane flowServicos;
    @FXML private CheckBox checkAtivo;
    @FXML private Label labelMensagem;

    private final EntityManagerFactory emf;
    private final MedicoDAO medicoDAO;
    private final ServicoDAO servicoDAO;
    private final UsuarioDAO usuarioDAO;
    private final UsuarioService usuarioService;
    private final AgendamentoDAO agendamentoDAO;
    private final AgendaMedicoDAO agendaMedicoDAO;
    private final ObservableList<Medico> dados = FXCollections.observableArrayList();

    private Medico medicoEmEdicao = null;
    private Usuario usuarioEmEdicao = null;
    private List<Servico> listaServicos;

    public CadastroMedicoController() {
        this.emf = DBConfig.criarEntityManagerFactory();
        this.medicoDAO = new MedicoDAO(emf);
        this.servicoDAO = new ServicoDAO(emf);
        this.usuarioDAO = new UsuarioDAO(emf);
        this.usuarioService = new UsuarioService();
        this.agendamentoDAO = new AgendamentoDAO(emf);
        this.agendaMedicoDAO = new AgendaMedicoDAO(emf);
    }

    @FXML
    public void initialize() {
        colMedId.setCellValueFactory(new javafx.scene.control.cell.PropertyValueFactory<>("idPessoa"));
        colMedNome.setCellValueFactory(new javafx.scene.control.cell.PropertyValueFactory<>("nome"));
        colMedCrm.setCellValueFactory(new javafx.scene.control.cell.PropertyValueFactory<>("crm"));
        colMedEspecialidade.setCellValueFactory(new javafx.scene.control.cell.PropertyValueFactory<>("especialidade"));

        colMedEmail.setCellValueFactory(cell -> {
            Medico m = cell.getValue();
            Usuario u = usuarioDAO.buscarPorPessoaId(m.getIdPessoa());
            String email = u != null ? u.getEmail() : "";
            return new javafx.beans.property.SimpleStringProperty(email);
        });

        colMedAtivo.setCellValueFactory(cell -> {
            Medico m = cell.getValue();
            Usuario u = usuarioDAO.buscarPorPessoaId(m.getIdPessoa());
            boolean ativo = u != null && Boolean.TRUE.equals(u.getAtivo());
            return new javafx.beans.property.SimpleBooleanProperty(ativo);
        });
        colMedAtivo.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(Boolean ativo, boolean empty) {
                super.updateItem(ativo, empty);
                if (empty || ativo == null) setText(null);
                else setText(ativo ? "Ativo" : "Inativo");
            }
        });

        tabelaMedicos.setItems(dados);
        tabelaMedicos.getSelectionModel().selectedItemProperty().addListener((obs, oldV, newV) -> {
            if (newV != null) carregarParaEdicao(newV);
        });

        carregarServicos();
        carregarTodos();
    }

    private String validarNome(String nome) {
        if (nome == null || nome.trim().isEmpty()) return "Nome é obrigatório.";
        if (nome.trim().length() < 2) return "Nome deve ter ao menos 2 caracteres.";
        return null;
    }

    private String validarCrm(String crm) {
        if (crm == null || crm.trim().isEmpty()) return "CRM é obrigatório.";
        String soDigitos = crm.replaceAll("[^0-9]", "");
        if (soDigitos.length() != 6) return "CRM deve conter exatamente 6 dígitos numéricos.";
        return null;
    }

    private boolean crmJaCadastrado(String crm, Long idAtual) {
        if (crm == null || crm.trim().isEmpty()) return false;
        List<Medico> todos = medicoDAO.listarTodos();
        for (Medico m : todos) {
            if (m.getCrm() != null && m.getCrm().equalsIgnoreCase(crm.trim())) {
                if (idAtual == null || !idAtual.equals(m.getIdPessoa())) return true;
            }
        }
        return false;
    }

    private String validarEmail(String email) {
        if (email == null || email.trim().isEmpty()) return "E-mail é obrigatório.";
        if (!email.trim().matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) return "E-mail inválido.";
        return null;
    }

    private boolean emailJaCadastrado(String email, Long idPessoaAtual) {
        if (email == null || email.trim().isEmpty()) return false;
        Usuario u = usuarioDAO.buscarPorEmail(email.trim());
        if (u != null) {
            if (u.getPessoa() == null || idPessoaAtual == null || !idPessoaAtual.equals(u.getPessoa().getIdPessoa())) {
                return true;
            }
        }
        return false;
    }

    private String validarCpfCnpj(String valor, boolean obrigatorio) {
        if (valor == null || valor.trim().isEmpty()) {
            return obrigatorio ? "CPF/CNPJ é obrigatório." : null;
        }
        String soDigitos = valor.replaceAll("[^0-9]", "");
        if (soDigitos.length() == 11 || soDigitos.length() == 14) return null;
        return "CPF deve ter 11 dígitos ou CNPJ 14 dígitos.";
    }

    private boolean cpfJaCadastrado(String cpfCnpj, Long idAtual) {
        if (cpfCnpj == null || cpfCnpj.trim().isEmpty()) return false;
        List<Medico> todos = medicoDAO.listarTodos();
        for (Medico p : todos) {
            if (p.getCpfCnpj() != null && p.getCpfCnpj().equalsIgnoreCase(cpfCnpj.trim())) {
                if (idAtual == null || !idAtual.equals(p.getIdPessoa())) return true;
            }
        }
        return false;
    }

    private String validarTelefone(String valor) {
        if (valor == null || valor.trim().isEmpty()) return null;
        String soDigitos = valor.replaceAll("[^0-9]", "");
        if (soDigitos.length() == 10 || soDigitos.length() == 11) return null;
        return "Telefone deve ter 10 dígitos (fixo) ou 11 dígitos (celular).";
    }

    private boolean temAgendamentoFuturo(Long medicoId) {
        List<Agendamento> lista = agendamentoDAO.listarPorMedicoEntre(
                medicoId, LocalDateTime.now(), LocalDateTime.now().plusYears(10));
        for (Agendamento a : lista) {
            if (a.getStatus() != AgendamentoStatus.CANCELADO) return true;
        }
        return false;
    }

    private boolean temAgendaCadastrada(Long medicoId) {
        return !agendaMedicoDAO.listarPorMedicoEData(medicoId, java.time.LocalDate.now().plusYears(10)).isEmpty()
                || !agendaMedicoDAO.listarTodos().stream()
                        .filter(a -> a.getMedico() != null && medicoId.equals(a.getMedico().getIdPessoa()))
                        .collect(Collectors.toList()).isEmpty();
    }

    private boolean temServicosVinculados(Medico medico) {
        return medico.getServicos() != null && !medico.getServicos().isEmpty();
    }

    private void carregarServicos() {
        flowServicos.getChildren().clear();
        listaServicos = servicoDAO.listarTodos();
        for (Servico s : listaServicos) {
            CheckBox cb = new CheckBox(s.getNome());
            cb.setUserData(s);
            flowServicos.getChildren().add(cb);
        }
    }

    @FXML
    public void acaoCarregarTodos() {
        carregarTodos();
    }

    private void carregarTodos() {
        dados.clear();
        List<Medico> lista = medicoDAO.listarTodos();
        dados.addAll(lista);
    }

    private void carregarParaEdicao(Medico m) {
        try {
            medicoEmEdicao = medicoDAO.buscarPorId(m.getIdPessoa());
            usuarioEmEdicao = usuarioDAO.buscarPorPessoaId(medicoEmEdicao.getIdPessoa());

            campoNome.setText(medicoEmEdicao.getNome());
            campoCrm.setText(medicoEmEdicao.getCrm());
            campoCrm.setDisable(true);
            campoEspecialidade.setText(medicoEmEdicao.getEspecialidade());
            campoCpf.setText(medicoEmEdicao.getCpfCnpj());
            campoCpf.setDisable(true);
            campoTelefone.setText(medicoEmEdicao.getTelefone());
            campoEndereco.setText(medicoEmEdicao.getEndereco());
            campoEmail.setText(usuarioEmEdicao != null ? usuarioEmEdicao.getEmail() : "");
            checkAtivo.setSelected(usuarioEmEdicao != null ? Boolean.TRUE.equals(usuarioEmEdicao.getAtivo()) : true);

            Set<Servico> servicos = medicoEmEdicao.getServicos() != null ? medicoEmEdicao.getServicos() : new HashSet<>();
            Set<Long> ids = servicos.stream()
                    .filter(x -> x.getIdServico() != null)
                    .map(Servico::getIdServico)
                    .collect(Collectors.toSet());

            for (var node : flowServicos.getChildren()) {
                if (node instanceof CheckBox cb) {
                    Servico s = (Servico) cb.getUserData();
                    cb.setSelected(s != null && s.getIdServico() != null && ids.contains(s.getIdServico()));
                }
            }
            labelMensagem.setText("");
        } catch (Exception e) {
            labelMensagem.setStyle("-fx-text-fill:red;");
            labelMensagem.setText("Erro ao carregar médico: " + e.getMessage());
            e.printStackTrace();
        }
    }

    @FXML
    public void acaoNovo() {
        medicoEmEdicao = null;
        usuarioEmEdicao = null;
        campoNome.clear();
        campoCrm.clear();
        campoCrm.setDisable(false);
        campoEspecialidade.clear();
        campoEmail.clear();
        campoCpf.clear();
        campoCpf.setDisable(false);
        campoTelefone.clear();
        campoEndereco.clear();
        checkAtivo.setSelected(true);
        for (var node : flowServicos.getChildren()) if (node instanceof CheckBox cb) cb.setSelected(false);
        labelMensagem.setText("");
        tabelaMedicos.getSelectionModel().clearSelection();
    }

    @FXML
    public void acaoSalvar() {
        try {
            String nome = safe(campoNome.getText());
            String crm = safe(campoCrm.getText());
            String especialidade = safe(campoEspecialidade.getText());
            String email = safe(campoEmail.getText());
            String cpf = safe(campoCpf.getText());
            String telefone = safe(campoTelefone.getText());
            String endereco = safe(campoEndereco.getText());
            boolean ativo = checkAtivo.isSelected();

            Long idAtual = (medicoEmEdicao != null) ? medicoEmEdicao.getIdPessoa() : null;

            String erroNome = validarNome(nome);
            if (erroNome != null) {
                labelMensagem.setStyle("-fx-text-fill:red;");
                labelMensagem.setText(erroNome);
                return;
            }

            String erroCrm = validarCrm(crm);
            if (erroCrm != null) {
                labelMensagem.setStyle("-fx-text-fill:red;");
                labelMensagem.setText(erroCrm);
                return;
            }

            if (crmJaCadastrado(crm, idAtual)) {
                labelMensagem.setStyle("-fx-text-fill:red;");
                labelMensagem.setText("Já existe um médico cadastrado com este CRM.");
                return;
            }

            String erroEmail = validarEmail(email);
            if (erroEmail != null) {
                labelMensagem.setStyle("-fx-text-fill:red;");
                labelMensagem.setText(erroEmail);
                return;
            }

            if (emailJaCadastrado(email, idAtual)) {
                labelMensagem.setStyle("-fx-text-fill:red;");
                labelMensagem.setText("Já existe um usuário cadastrado com este E-mail.");
                return;
            }

            String erroCpf = validarCpfCnpj(cpf, true);
            if (erroCpf != null) {
                labelMensagem.setStyle("-fx-text-fill:red;");
                labelMensagem.setText(erroCpf);
                return;
            }

            if (cpfJaCadastrado(cpf, idAtual)) {
                labelMensagem.setStyle("-fx-text-fill:red;");
                labelMensagem.setText("Já existe um médico cadastrado com este CPF.");
                return;
            }

            String erroTel = validarTelefone(telefone);
            if (erroTel != null) {
                labelMensagem.setStyle("-fx-text-fill:red;");
                labelMensagem.setText(erroTel);
                return;
            }

            Medico medico;
            Usuario usuario;
            boolean isNovo = (medicoEmEdicao == null);
            if (!isNovo) {
                medico = medicoEmEdicao;
                usuario = usuarioEmEdicao != null ? usuarioEmEdicao : new Usuario();
            } else {
                medico = new Medico();
                usuario = new Usuario();
            }

            medico.setNome(nome);
            medico.setCrm(crm);
            medico.setEspecialidade(especialidade);
            medico.setCpfCnpj(cpf);
            medico.setTelefone(telefone);
            medico.setEndereco(endereco);
            medico.setAtivo(ativo);

            Set<Servico> servicosSelecionados = new HashSet<>();
            for (var node : flowServicos.getChildren()) {
                if (node instanceof CheckBox cb && cb.isSelected()) {
                    Servico s = (Servico) cb.getUserData();
                    servicosSelecionados.add(s);
                }
            }
            medico.setServicos(servicosSelecionados);

            usuario.setEmail(email);
            if (usuario.getSenhaHash() == null || usuario.getSenhaHash().isEmpty()) {
                String temp = "sistemaemed";
                usuario.setSenhaHash(com.emed.util.SenhaUtil.gerarHash(temp));
                usuario.setPrimeiroAcesso(Boolean.TRUE);
            }
            usuario.setTipoUsuario(com.emed.model.TipoUsuario.MEDICO);
            usuario.setPessoa(medico);
            usuario.setAtivo(ativo);

            // BUG CORRIGIDO: criarUsuario() força ativo=TRUE internamente (é método
            // de criação, pensado para cadastro novo). Usá-lo também na edição
            // sobrescrevia o checkbox "Ativo" sempre para true, fazendo o tick
            // "voltar" depois de salvar. Agora só chamamos criarUsuario quando é
            // médico novo; ao editar, usamos atualizarUsuario(), que respeita o
            // valor do checkbox.
            if (isNovo) {
                usuario = usuarioService.criarUsuario(usuario, null);
            } else {
                usuario = usuarioService.atualizarUsuario(usuario);
            }

            medicoEmEdicao = medicoDAO.buscarPorId(usuario.getPessoa().getIdPessoa());
            usuarioEmEdicao = usuario;
            carregarTodos();
            labelMensagem.setStyle("-fx-text-fill:green;");
            labelMensagem.setText("Médico salvo. Usuário ID: " + usuario.getIdUsuario());
        } catch (Exception e) {
            labelMensagem.setStyle("-fx-text-fill:red;");
            labelMensagem.setText("Erro ao salvar médico: " + e.getMessage());
            e.printStackTrace();
        }
    }

    @FXML
    public void acaoBuscar() {
        try {
            String crm = safe(campoCrm.getText());
            String email = safe(campoEmail.getText());

            Medico encontrado = null;
            Usuario u = null;
            if (!crm.isEmpty()) {
                encontrado = medicoDAO.buscarPorCrm(crm);
            }
            if (encontrado == null && !email.isEmpty()) {
                u = usuarioDAO.buscarPorEmail(email);
                if (u != null && u.getPessoa() instanceof Medico) {
                    encontrado = medicoDAO.buscarPorId(u.getPessoa().getIdPessoa());
                }
            }

            if (encontrado != null) {
                carregarParaEdicao(encontrado);
                labelMensagem.setStyle("-fx-text-fill:green;");
                labelMensagem.setText("Médico carregado: " + encontrado.getNome());
            } else {
                labelMensagem.setStyle("-fx-text-fill:orange;");
                labelMensagem.setText("Nenhum médico encontrado.");
            }
        } catch (Exception e) {
            labelMensagem.setStyle("-fx-text-fill:red;");
            labelMensagem.setText("Erro na busca: " + e.getMessage());
            e.printStackTrace();
        }
    }

    @FXML
    public void acaoToggleAtivo() {
        try {
            if (usuarioEmEdicao == null) {
                labelMensagem.setText("Carregue um médico antes de alterar o status.");
                return;
            }

            boolean estaAtivo = Boolean.TRUE.equals(usuarioEmEdicao.getAtivo());

            if (estaAtivo && medicoEmEdicao != null) {
                if (temAgendamentoFuturo(medicoEmEdicao.getIdPessoa())) {
                    Alert alert = new Alert(Alert.AlertType.WARNING);
                    alert.setTitle("Inativação bloqueada");
                    alert.setHeaderText("Este médico possui agendamentos futuros.");
                    alert.setContentText(
                            "Cancele todos os agendamentos futuros deste médico antes de inativá-lo.");
                    alert.showAndWait();
                    return;
                }
            }

            usuarioEmEdicao.setAtivo(!estaAtivo);
            usuarioService.atualizarUsuario(usuarioEmEdicao);

            // Mantém o campo Medico/Pessoa.ativo coerente com o status do Usuario,
            // já que acaoSalvar() agora também persiste medico.setAtivo(...).
            if (medicoEmEdicao != null) {
                medicoEmEdicao.setAtivo(!estaAtivo);
                medicoDAO.salvar(medicoEmEdicao);
            }

            carregarTodos();
            checkAtivo.setSelected(!estaAtivo);
            labelMensagem.setStyle("-fx-text-fill:green;");
            labelMensagem.setText("Status atualizado para: " + (!estaAtivo ? "Ativo" : "Inativo"));
        } catch (Exception e) {
            labelMensagem.setStyle("-fx-text-fill:red;");
            labelMensagem.setText("Erro ao atualizar status: " + e.getMessage());
            e.printStackTrace();
        }
    }

    @FXML
    public void acaoLimpar() {
        acaoNovo();
    }

    @FXML
    public void acaoExcluir() {
        try {
            if (medicoEmEdicao == null) {
                labelMensagem.setText("Selecione um médico para excluir.");
                return;
            }

            if (temServicosVinculados(medicoEmEdicao)) {
                Alert alert = new Alert(Alert.AlertType.WARNING);
                alert.setTitle("Exclusão bloqueada");
                alert.setHeaderText("Este médico possui serviços vinculados.");
                alert.setContentText("Remova os serviços vinculados ao médico antes de excluí-lo.");
                alert.showAndWait();
                return;
            }

            if (temAgendaCadastrada(medicoEmEdicao.getIdPessoa())) {
                Alert alert = new Alert(Alert.AlertType.WARNING);
                alert.setTitle("Exclusão bloqueada");
                alert.setHeaderText("Este médico possui agenda cadastrada.");
                alert.setContentText("Remova a agenda do médico antes de excluí-lo.");
                alert.showAndWait();
                return;
            }

            List<Agendamento> agendamentos = agendamentoDAO.listarPorMedicoEntre(
                    medicoEmEdicao.getIdPessoa(),
                    LocalDateTime.now().minusYears(100),
                    LocalDateTime.now().plusYears(10));
            if (!agendamentos.isEmpty()) {
                Alert alert = new Alert(Alert.AlertType.WARNING);
                alert.setTitle("Exclusão bloqueada");
                alert.setHeaderText("Este médico possui agendamentos vinculados.");
                alert.setContentText("Cancele ou remova os agendamentos antes de excluir o médico.");
                alert.showAndWait();
                return;
            }

            Long id = medicoEmEdicao.getIdPessoa();
            excluirMedicoEmCascata(id);
            carregarTodos();
            acaoNovo();
            labelMensagem.setStyle("-fx-text-fill:green;");
            labelMensagem.setText("Médico excluído.");
        } catch (Exception e) {
            labelMensagem.setStyle("-fx-text-fill:red;");
            labelMensagem.setText("Erro ao excluir: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void excluirMedicoEmCascata(Long idPessoa) {
        EntityManager em = emf.createEntityManager();
        try {
            em.getTransaction().begin();

            Usuario usuario = em.createQuery(
                            "SELECT u FROM Usuario u WHERE u.pessoa.idPessoa = :pid", Usuario.class)
                    .setParameter("pid", idPessoa)
                    .getResultStream()
                    .findFirst()
                    .orElse(null);
            if (usuario != null) {
                em.remove(usuario);
                em.flush();
            }

            Medico medico = em.find(Medico.class, idPessoa);
            if (medico != null) {
                em.remove(medico);
                em.flush();
            }

            com.emed.model.Pessoa pessoa = em.find(com.emed.model.Pessoa.class, idPessoa);
            if (pessoa != null) {
                em.remove(pessoa);
            }

            em.getTransaction().commit();
        } catch (RuntimeException ex) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw ex;
        } finally {
            em.close();
        }
    }

    private String safe(String s) {
        return s == null ? "" : s.trim();
    }
}