package com.emed.dao;

import com.emed.model.Paciente;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.TypedQuery;

import java.util.List;

public class PacienteDAO {

    private final EntityManagerFactory emf;

    public PacienteDAO(EntityManagerFactory emf) {
        this.emf = emf;
    }

    public Paciente salvar(Paciente p) {
        EntityManager em = emf.createEntityManager();
        try {
            em.getTransaction().begin();
            if (p.getIdPessoa() == null) em.persist(p);
            else p = em.merge(p);
            em.getTransaction().commit();
            return p;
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
            Paciente p = em.find(Paciente.class, id);
            if (p != null) em.remove(p);
            em.getTransaction().commit();
        } catch (RuntimeException ex) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw ex;
        } finally {
            em.close();
        }
    }

    public Paciente buscarPorId(Long id) {
        EntityManager em = emf.createEntityManager();
        try {
            return em.find(Paciente.class, id);
        } finally {
            em.close();
        }
    }

    public List<Paciente> listarTodos() {
        EntityManager em = emf.createEntityManager();
        try {
            TypedQuery<Paciente> q = em.createQuery(
                "SELECT DISTINCT p FROM Paciente p LEFT JOIN FETCH p.responsavel ORDER BY p.nome",
                Paciente.class);
            return q.getResultList();
        } finally {
            em.close();
        }
    }
}