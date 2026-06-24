package com.emed.service;

import com.emed.config.DBConfig;
import com.emed.dao.AgendamentoDAO;
import com.emed.dao.UsuarioDAO;
import com.emed.model.Agendamento;
import com.emed.model.SyncStatus;
import com.emed.model.Usuario;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.TypedQuery;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Serviço de sincronização que varre agendamentos pendentes e tenta sincronizar com Google Calendar.
 * Ignora agendamentos marcados como NAO_SINCRONIZAR.
 */
public class SyncService {

    private final EntityManagerFactory emf;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final AgendamentoDAO agendamentoDAO;
    private final UsuarioDAO usuarioDAO;

    public SyncService() {
        this.emf = DBConfig.criarEntityManagerFactory();
        this.agendamentoDAO = new AgendamentoDAO(emf);
        this.usuarioDAO = new UsuarioDAO(emf);
    }

    public void sincronizarPendentesAsync() {
        executor.submit(this::sincronizarPendentes);
    }

    public void sincronizarPendentes() {
        EntityManager em = emf.createEntityManager();
        try {
            TypedQuery<Agendamento> q = em.createQuery(
                    "SELECT a FROM Agendamento a WHERE (a.statusSincronizacao IN (:pendente, :falha)) OR (a.status = com.emed.model.AgendamentoStatus.CANCELADO)",
                    Agendamento.class);
            q.setParameter("pendente", SyncStatus.PENDENTE);
            q.setParameter("falha", SyncStatus.FALHA);
            List<Agendamento> lista = q.getResultList();

            GoogleCalendarService gcal = null;
            try { gcal = new GoogleCalendarService(); } catch (Exception ex) { gcal = null; }

            for (Agendamento a : lista) {
                try {
                    // Ignorar agendamentos marcados para não sincronizar
                    if (Boolean.FALSE.equals(a.getSincronizarComGoogle())) {
                        em.getTransaction().begin();
                        Agendamento managed = em.find(Agendamento.class, a.getIdAgendamento());
                        if (managed != null) managed.setStatusSincronizacao(SyncStatus.NAO_SINCRONIZAR);
                        em.getTransaction().commit();
                        continue;
                    }

                    boolean sucesso = false;

                    // CANCELADO: tentar remover do Google se tiver idGoogleEvent
                    if (a.getStatus() != null && a.getStatus().name().equalsIgnoreCase("CANCELADO")) {
                        if (a.getIdGoogleEvent() != null && gcal != null) {
                            if (a.getMedico() != null) {
                                Usuario usuarioMedico = usuarioDAO.buscarPorPessoaId(a.getMedico().getIdPessoa());
                                if (usuarioMedico != null) {
                                    try { sucesso = gcal.removerEventoParaUsuario(a.getIdGoogleEvent(), usuarioMedico); } catch (Exception ex) { sucesso = false; }
                                }
                            }
                            if (!sucesso && a.getPaciente() != null) {
                                Usuario usuarioPaciente = usuarioDAO.buscarPorPessoaId(a.getPaciente().getIdPessoa());
                                if (usuarioPaciente != null) {
                                    try { sucesso = gcal.removerEventoParaUsuario(a.getIdGoogleEvent(), usuarioPaciente); } catch (Exception ex) { sucesso = false; }
                                }
                            }
                            if (!sucesso && a.getPaciente() != null && a.getPaciente().getResponsavel() != null) {
                                Usuario usuarioResponsavel = usuarioDAO.buscarPorPessoaId(a.getPaciente().getResponsavel().getIdPessoa());
                                if (usuarioResponsavel != null) {
                                    try { sucesso = gcal.removerEventoParaUsuario(a.getIdGoogleEvent(), usuarioResponsavel); } catch (Exception ex) { sucesso = false; }
                                }
                            }
                        } else {
                            sucesso = true;
                        }

                        em.getTransaction().begin();
                        Agendamento managed = em.find(Agendamento.class, a.getIdAgendamento());
                        if (managed != null) {
                            managed.setStatusSincronizacao(sucesso ? SyncStatus.CANCELADO : SyncStatus.FALHA);
                            if (sucesso) managed.setIdGoogleEvent(null);
                        }
                        em.getTransaction().commit();
                        continue;
                    }

                    if (gcal == null) {
                        em.getTransaction().begin();
                        Agendamento managed = em.find(Agendamento.class, a.getIdAgendamento());
                        if (managed != null) managed.setStatusSincronizacao(SyncStatus.FALHA);
                        em.getTransaction().commit();
                        continue;
                    }

                    // Prioridade: usuário do médico -> paciente -> criador
                    if (a.getMedico() != null) {
                        Usuario usuarioMedico = usuarioDAO.buscarPorPessoaId(a.getMedico().getIdPessoa());
                        if (usuarioMedico != null) {
                            try {
                                String eventId = gcal.criarEventoParaUsuario(a, usuarioMedico);
                                sucesso = eventId != null;
                                if (sucesso) {
                                    em.getTransaction().begin();
                                    Agendamento managed = em.find(Agendamento.class, a.getIdAgendamento());
                                    if (managed != null) {
                                        managed.setIdGoogleEvent(eventId);
                                        managed.setStatusSincronizacao(SyncStatus.SINCRONIZADO);
                                    }
                                    em.getTransaction().commit();
                                    continue;
                                }
                            } catch (Exception ex) { sucesso = false; }
                        }
                    }

                    if (!sucesso && a.getPaciente() != null) {
                        Usuario usuarioPaciente = usuarioDAO.buscarPorPessoaId(a.getPaciente().getIdPessoa());
                        if (usuarioPaciente != null) {
                            try {
                                String eventId = gcal.criarEventoParaUsuario(a, usuarioPaciente);
                                sucesso = eventId != null;
                                if (sucesso) {
                                    em.getTransaction().begin();
                                    Agendamento managed = em.find(Agendamento.class, a.getIdAgendamento());
                                    if (managed != null) {
                                        managed.setIdGoogleEvent(eventId);
                                        managed.setStatusSincronizacao(SyncStatus.SINCRONIZADO);
                                    }
                                    em.getTransaction().commit();
                                    continue;
                                }
                            } catch (Exception ex) { sucesso = false; }
                        }
                    }

                    // Paciente menor/sem conta Google própria: tenta usar o calendário
                    // do responsável vinculado antes de cair no usuário que criou o agendamento.
                    if (!sucesso && a.getPaciente() != null && a.getPaciente().getResponsavel() != null) {
                        Usuario usuarioResponsavel = usuarioDAO.buscarPorPessoaId(a.getPaciente().getResponsavel().getIdPessoa());
                        if (usuarioResponsavel != null) {
                            try {
                                String eventId = gcal.criarEventoParaUsuario(a, usuarioResponsavel);
                                sucesso = eventId != null;
                                if (sucesso) {
                                    em.getTransaction().begin();
                                    Agendamento managed = em.find(Agendamento.class, a.getIdAgendamento());
                                    if (managed != null) {
                                        managed.setIdGoogleEvent(eventId);
                                        managed.setStatusSincronizacao(SyncStatus.SINCRONIZADO);
                                    }
                                    em.getTransaction().commit();
                                    continue;
                                }
                            } catch (Exception ex) { sucesso = false; }
                        }
                    }

                    if (!sucesso && a.getUsuario() != null) {
                        try {
                            String eventId = gcal.criarEventoParaUsuario(a, a.getUsuario());
                            sucesso = eventId != null;
                            if (sucesso) {
                                em.getTransaction().begin();
                                Agendamento managed = em.find(Agendamento.class, a.getIdAgendamento());
                                if (managed != null) {
                                    managed.setIdGoogleEvent(eventId);
                                    managed.setStatusSincronizacao(SyncStatus.SINCRONIZADO);
                                }
                                em.getTransaction().commit();
                                continue;
                            }
                        } catch (Exception ex) { sucesso = false; }
                    }

                    em.getTransaction().begin();
                    Agendamento managed = em.find(Agendamento.class, a.getIdAgendamento());
                    if (managed != null) managed.setStatusSincronizacao(SyncStatus.FALHA);
                    em.getTransaction().commit();

                } catch (Throwable ex) {
                    ex.printStackTrace();
                    try { if (em.getTransaction().isActive()) em.getTransaction().rollback(); } catch (Exception ignored) {}
                }
            }
        } finally {
            em.close();
        }
    }

    public void shutdown() {
        executor.shutdownNow();
    }
}