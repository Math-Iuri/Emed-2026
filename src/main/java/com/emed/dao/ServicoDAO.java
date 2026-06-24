package com.emed.dao;

import com.emed.model.Servico;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.TypedQuery;

import java.util.List;

public class ServicoDAO {
    private final EntityManagerFactory emf;

    public ServicoDAO(EntityManagerFactory emf) {
        this.emf = emf;
    }

    public Servico salvar(Servico servico) {
        EntityManager em = emf.createEntityManager();
        try {
            em.getTransaction().begin();
            if (servico.getIdServico() == null) em.persist(servico);
            else servico = em.merge(servico);
            em.getTransaction().commit();
            return servico;
        } catch (RuntimeException ex) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw ex;
        } finally {
            em.close();
        }
    }

    public Servico buscarPorId(Long id) {
        EntityManager em = emf.createEntityManager();
        try {
            return em.find(Servico.class, id);
        } finally {
            em.close();
        }
    }

    public List<Servico> listarTodos() {
        EntityManager em = emf.createEntityManager();
        try {
            TypedQuery<Servico> q = em.createQuery("SELECT s FROM Servico s ORDER BY s.nome", Servico.class);
            return q.getResultList();
        } finally {
            em.close();
        }
    }

    /**
     * Lista serviços relacionados a um médico.
     * retorna apenas os serviços vinculados ao médico.
     */
    public List<Servico> listarPorMedico(Long medicoId) {
        EntityManager em = emf.createEntityManager();
        try {
            TypedQuery<Servico> q = em.createQuery(
                    "SELECT s FROM Medico m JOIN m.servicos s WHERE m.idPessoa = :medicoId ORDER BY s.nome",
                    Servico.class);
            q.setParameter("medicoId", medicoId);
            return q.getResultList();
        } finally {
            em.close();
        }
    }

    public void remover(Long id) {
        EntityManager em = emf.createEntityManager();
        try {
            // Verificar se existe associação com algum médico
            TypedQuery<Long> q = em.createQuery(
                "SELECT COUNT(m) FROM Medico m JOIN m.servicos s WHERE s.idServico = :sid", Long.class);
            q.setParameter("sid", id);
            Long count = q.getSingleResult();
            if (count != null && count > 0) {
                throw new IllegalStateException("Serviço está em uso por " + count + " médico(s).");
            }

            em.getTransaction().begin();
            Servico s = em.find(Servico.class, id);
            if (s != null) em.remove(s);
            em.getTransaction().commit();
        } catch (RuntimeException ex) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw ex;
        } finally {
            em.close();
        }
    }

}
