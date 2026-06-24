package com.emed.dao;

import com.emed.model.Agendamento;
import com.emed.model.SyncStatus;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.TypedQuery;

import java.time.LocalDateTime;
import java.util.List;

public class AgendamentoDAO {

    private final EntityManagerFactory emf;

    public AgendamentoDAO(EntityManagerFactory emf) {
        this.emf = emf;
    }

    public Agendamento salvar(Agendamento a) {
        EntityManager em = emf.createEntityManager();
        try {
            em.getTransaction().begin();
            if (a.getIdAgendamento() == null) em.persist(a);
            else a = em.merge(a);
            em.getTransaction().commit();
            return a;
        } catch (RuntimeException ex) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw ex;
        } finally {
            em.close();
        }
    }

    public Agendamento buscarPorId(Long id) {
        EntityManager em = emf.createEntityManager();
        try {
            return em.find(Agendamento.class, id);
        } finally {
            em.close();
        }
    }

    public void remover(Long id) {
        EntityManager em = emf.createEntityManager();
        try {
            em.getTransaction().begin();
            Agendamento a = em.find(Agendamento.class, id);
            if (a != null) em.remove(a);
            em.getTransaction().commit();
        } catch (RuntimeException ex) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw ex;
        } finally {
            em.close();
        }
    }

    public List<Agendamento> listarPorMedicoEntre(Long medicoId, LocalDateTime inicio, LocalDateTime fim) {
        EntityManager em = emf.createEntityManager();
        try {
            String jpql = "SELECT a FROM Agendamento a WHERE a.dataHora >= :inicio AND a.dataHora <= :fim";
            if (medicoId != null) jpql += " AND a.medico.idPessoa = :mid";
            jpql += " ORDER BY a.dataHora";
            TypedQuery<Agendamento> q = em.createQuery(jpql, Agendamento.class);
            q.setParameter("inicio", inicio);
            q.setParameter("fim", fim);
            if (medicoId != null) q.setParameter("mid", medicoId);
            return q.getResultList();
        } finally {
            em.close();
        }
    }

    public boolean existeConflito(Long medicoId, LocalDateTime dataHora, int duracaoMinutos) {
        EntityManager em = emf.createEntityManager();
        try {
            LocalDateTime fim = dataHora.plusMinutes(duracaoMinutos);
            TypedQuery<Agendamento> q = em.createQuery(
                "SELECT a FROM Agendamento a WHERE a.medico.idPessoa = :mid AND a.status <> com.emed.model.AgendamentoStatus.CANCELADO AND a.dataHora < :fim",
                Agendamento.class);
            q.setParameter("mid", medicoId);
            q.setParameter("fim", fim);
            List<Agendamento> lista = q.getResultList();
            for (Agendamento a : lista) {
                LocalDateTime aInicio = a.getDataHora();
                LocalDateTime aFim = aInicio.plusMinutes(a.getDuracaoMinutos() != null ? a.getDuracaoMinutos() : 0);
                if (aInicio.isBefore(fim) && aFim.isAfter(dataHora)) {
                    return true;
                }
            }
            return false;
        } finally {
            em.close();
        }
    }

    public boolean existePendentesOuFalhas() {
        EntityManager em = emf.createEntityManager();
        try {
            TypedQuery<Long> q = em.createQuery(
                    "SELECT COUNT(a) FROM Agendamento a WHERE a.statusSincronizacao = :pendente OR a.statusSincronizacao = :falha",
                    Long.class);
            q.setParameter("pendente", SyncStatus.PENDENTE);
            q.setParameter("falha", SyncStatus.FALHA);
            Long count = q.getSingleResult();
            return count != null && count > 0;
        } finally {
            em.close();
        }
    }

    /**
     * Verifica se existe QUALQUER agendamento vinculado ao paciente, independente
     * de data (passado, presente ou futuro) e de status (incluindo cancelados).
     * Usado para bloquear exclusão de paciente: a FK paciente->agendamento não
     * tem cascade, então excluir um paciente com histórico de agendamento
     * (mesmo que antigo/cancelado) quebraria a integridade referencial no banco.
     */
    public boolean existeAgendamentoPorPaciente(Long pacienteId) {
        if (pacienteId == null) return false;
        EntityManager em = emf.createEntityManager();
        try {
            TypedQuery<Long> q = em.createQuery(
                    "SELECT COUNT(a) FROM Agendamento a WHERE a.paciente.idPessoa = :pid",
                    Long.class);
            q.setParameter("pid", pacienteId);
            Long count = q.getSingleResult();
            return count != null && count > 0;
        } finally {
            em.close();
        }
    }
}