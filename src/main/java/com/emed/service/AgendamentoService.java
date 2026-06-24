package com.emed.service;

import com.emed.config.DBConfig;
import com.emed.dao.AgendamentoDAO;
import com.emed.dao.MedicoDAO;
import com.emed.dao.UsuarioDAO;
import com.emed.model.Agendamento;
import com.emed.model.Medico;
import com.emed.model.Usuario;
import com.emed.model.TipoUsuario;
import com.emed.model.AgendamentoStatus;
import com.emed.model.SyncStatus;
import jakarta.persistence.EntityManagerFactory;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

public class AgendamentoService {

    private final AgendamentoDAO agendamentoDAO;
    private final MedicoDAO medicoDAO;
    private final UsuarioDAO usuarioDAO;
    private final SyncService syncService;

    public AgendamentoService() {
        EntityManagerFactory emf = DBConfig.criarEntityManagerFactory();
        this.agendamentoDAO = new AgendamentoDAO(emf);
        this.medicoDAO = new MedicoDAO(emf);
        this.usuarioDAO = new UsuarioDAO(emf);
        this.syncService = new SyncService();
    }

    public AgendamentoService(EntityManagerFactory emf) {
        this.agendamentoDAO = new AgendamentoDAO(emf);
        this.medicoDAO = new MedicoDAO(emf);
        this.usuarioDAO = new UsuarioDAO(emf);
        this.syncService = new SyncService();
    }

    public Agendamento agendar(Agendamento a, Usuario usuarioLogado) {
        if (a == null) throw new IllegalArgumentException("Agendamento inválido.");
        if (a.getMedico() == null || a.getPaciente() == null || a.getServico() == null
                || a.getDataHora() == null || a.getDuracaoMinutos() == null) {
            throw new IllegalArgumentException("Dados incompletos para agendamento.");
        }

        // usuário obrigatório
        if (usuarioLogado == null) {
            throw new IllegalArgumentException("Usuário não autenticado. Faça login novamente.");
        }

        Medico medico = medicoDAO.buscarPorId(a.getMedico().getIdPessoa());
        if (medico == null) throw new IllegalArgumentException("Médico inválido.");

        // Verificar se existe Usuario associado ao médico e se está ativo
        Usuario usuarioDoMedico = usuarioDAO.buscarPorPessoaId(medico.getIdPessoa());
        if (usuarioDoMedico == null || !Boolean.TRUE.equals(usuarioDoMedico.getAtivo())) {
            throw new IllegalArgumentException("Médico inativo ou sem usuário associado.");
        }

        // se quem está criando for MEDICO, só pode agendar para si
        if (usuarioLogado != null && usuarioLogado.getTipoUsuario() == TipoUsuario.MEDICO) {
            Long medicoLogadoPessoaId = usuarioLogado.getPessoa() != null ? usuarioLogado.getPessoa().getIdPessoa() : null;
            if (medicoLogadoPessoaId == null || !medicoLogadoPessoaId.equals(medico.getIdPessoa())) {
                throw new IllegalArgumentException("Médico só pode agendar para si mesmo.");
            }
        }

        // Conflito de horário
        boolean conflito = agendamentoDAO.existeConflito(medico.getIdPessoa(), a.getDataHora(), a.getDuracaoMinutos());
        if (conflito) {
            throw new IllegalArgumentException("Conflito de horário para o médico selecionado.");
        }

        a.setMedico(medico);
        a.setStatus(AgendamentoStatus.AGENDADO);
        a.setUsuario(usuarioLogado);

        if (a.getSincronizarComGoogle() == null || Boolean.TRUE.equals(a.getSincronizarComGoogle())) {
            a.setStatusSincronizacao(SyncStatus.PENDENTE);
        } else {
            a.setStatusSincronizacao(SyncStatus.NAO_SINCRONIZAR);
        }

        Agendamento salvo = agendamentoDAO.salvar(a);

        if (Boolean.TRUE.equals(a.getSincronizarComGoogle())) {
            try {
                syncService.sincronizarPendentesAsync();
            } catch (Exception ex) {
                ex.printStackTrace();
            }
        }

        return salvo;
    }

    public void cancelar(Long id, Usuario usuarioLogado) {
        atualizarStatus(id, AgendamentoStatus.CANCELADO, usuarioLogado);
        try { syncService.sincronizarPendentesAsync(); } catch (Exception ignored) {}
    }

    public Agendamento atualizarStatus(Long idAgendamento, AgendamentoStatus novoStatus, Usuario usuarioLogado) {
        if (idAgendamento == null || novoStatus == null) throw new IllegalArgumentException("Parâmetros inválidos.");

        Agendamento a = agendamentoDAO.buscarPorId(idAgendamento);
        if (a == null) return null;

        if (usuarioLogado != null && usuarioLogado.getTipoUsuario() == TipoUsuario.MEDICO) {
            Long pessoaId = usuarioLogado.getPessoa() != null ? usuarioLogado.getPessoa().getIdPessoa() : null;
            if (pessoaId == null || a.getMedico() == null || !Objects.equals(a.getMedico().getIdPessoa(), pessoaId)) {
                throw new SecurityException("Acesso negado: só é possível alterar seus próprios agendamentos.");
            }
        }

        a.setStatus(novoStatus);

        if (Boolean.FALSE.equals(a.getSincronizarComGoogle())) {
            a.setStatusSincronizacao(SyncStatus.NAO_SINCRONIZAR);
        } else {
            a.setStatusSincronizacao(SyncStatus.PENDENTE);
        }

        Agendamento salvo = agendamentoDAO.salvar(a);

        if (Boolean.TRUE.equals(a.getSincronizarComGoogle())) {
            try { syncService.sincronizarPendentesAsync(); } catch (Exception ignored) {}
        }

        return salvo;
    }

    public List<Agendamento> listarPorMedicoEntre(Long medicoId, LocalDateTime inicio, LocalDateTime fim, Usuario usuarioLogado) {
        if (usuarioLogado != null && usuarioLogado.getTipoUsuario() == TipoUsuario.MEDICO) {
            medicoId = usuarioLogado.getPessoa() != null ? usuarioLogado.getPessoa().getIdPessoa() : medicoId;
        }
        return agendamentoDAO.listarPorMedicoEntre(medicoId, inicio, fim);
    }

    public Agendamento buscarPorId(Long id) {
        return agendamentoDAO.buscarPorId(id);
    }
}
