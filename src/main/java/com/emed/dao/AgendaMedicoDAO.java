package com.emed.dao;

import com.emed.model.AgendaMedico;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.TypedQuery;

import java.time.LocalDate;
import java.util.List;

public class AgendaMedicoDAO {

    private final EntityManagerFactory emf;

    public AgendaMedicoDAO(EntityManagerFactory emf) {
        this.emf = emf;
    }

    public AgendaMedico salvar(AgendaMedico a) {
        EntityManager em = emf.createEntityManager();
        try {
            em.getTransaction().begin();
            if (a.getIdAgenda() == null) em.persist(a);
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

    public void remover(Long id) {
        EntityManager em = emf.createEntityManager();
        try {
            em.getTransaction().begin();
            AgendaMedico a = em.find(AgendaMedico.class, id);
            if (a != null) em.remove(a);
            em.getTransaction().commit();
        } catch (RuntimeException ex) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw ex;
        } finally {
            em.close();
        }
    }

    public AgendaMedico buscarPorId(Long id) {
        EntityManager em = emf.createEntityManager();
        try {
            return em.find(AgendaMedico.class, id);
        } finally {
            em.close();
        }
    }

    public List<AgendaMedico> listarTodos() {
        EntityManager em = emf.createEntityManager();
        try {
            // traz medico com JOIN FETCH para evitar LazyInitializationException na UI
            TypedQuery<AgendaMedico> q = em.createQuery(
                    "SELECT a FROM AgendaMedico a JOIN FETCH a.medico m ORDER BY m.nome, a.diaSemana",
                    AgendaMedico.class);
            return q.getResultList();
        } finally {
            em.close();
        }
    }

    /**
     * Retorna agendas para um médico em uma data específica.
     * Inclui registros com dataExcecao igual à data (override) e registros semanais (diaSemana)
     */
    public List<AgendaMedico> listarPorMedicoEData(Long medicoId, LocalDate data) {
        EntityManager em = emf.createEntityManager();
        try {
            TypedQuery<AgendaMedico> q = em.createQuery(
                    "SELECT a FROM AgendaMedico a JOIN FETCH a.medico m " +
                            "WHERE m.idPessoa = :medicoId AND " +
                            " (a.dataExcecao = :data OR a.diaSemana = :diaSemana) " +
                            "ORDER BY a.dataExcecao DESC, a.diaSemana",
                    AgendaMedico.class);
            q.setParameter("medicoId", medicoId);
            q.setParameter("data", data);
            q.setParameter("diaSemana", data.getDayOfWeek().getValue()); // 1..7
            return q.getResultList();
        } finally {
            em.close();
        }
    }
}