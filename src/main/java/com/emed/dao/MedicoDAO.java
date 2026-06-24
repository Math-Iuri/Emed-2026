package com.emed.dao;

import com.emed.model.Medico;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.NoResultException;
import jakarta.persistence.TypedQuery;

import java.util.ArrayList;
import java.util.List;

public class MedicoDAO {
    private final EntityManagerFactory emf;

    public MedicoDAO(EntityManagerFactory emf) {
        this.emf = emf;
    }

    public Medico salvar(Medico medico) {
        EntityManager em = emf.createEntityManager();
        try {
            em.getTransaction().begin();
            if (medico.getIdPessoa() == null) em.persist(medico);
            else medico = em.merge(medico);
            em.getTransaction().commit();
            return medico;
        } catch (RuntimeException ex) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw ex;
        } finally {
            em.close();
        }
    }

    public Medico buscarPorId(Long id) {
        EntityManager em = emf.createEntityManager();
        try {
            TypedQuery<Medico> q = em.createQuery(
                "SELECT m FROM Medico m LEFT JOIN FETCH m.servicos WHERE m.idPessoa = :id", Medico.class);
            q.setParameter("id", id);
            return q.getSingleResult();
        } catch (NoResultException ex) {
            return null;
        } finally {
            em.close();
        }
    }

    public Medico buscarPorCrm(String crm) {
        EntityManager em = emf.createEntityManager();
        try {
            TypedQuery<Medico> q = em.createQuery(
                "SELECT m FROM Medico m LEFT JOIN FETCH m.servicos WHERE m.crm = :crm", Medico.class);
            q.setParameter("crm", crm);
            return q.getSingleResult();
        } catch (NoResultException ex) {
            return null;
        } finally {
            em.close();
        }
    }

    public List<Medico> listarTodos() {
        EntityManager em = emf.createEntityManager();
        try {
            TypedQuery<Medico> q = em.createQuery(
                "SELECT DISTINCT m FROM Medico m LEFT JOIN FETCH m.servicos ORDER BY m.nome", Medico.class);
            return q.getResultList();
        } finally {
            em.close();
        }
    }

    public void remover(Long id) {
        EntityManager em = emf.createEntityManager();
        try {
            em.getTransaction().begin();
            Medico m = em.find(Medico.class, id);
            if (m != null) em.remove(m);
            em.getTransaction().commit();
        } catch (RuntimeException ex) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw ex;
        } finally {
            em.close();
        }
    }

    public List<Medico> buscarPorNomeParcial(String nomeParcial) {
        if (nomeParcial == null || nomeParcial.trim().isEmpty()) return listarTodos();
        EntityManager em = emf.createEntityManager();
        try {
            TypedQuery<Medico> q = em.createQuery(
                    "SELECT DISTINCT m FROM Medico m LEFT JOIN FETCH m.servicos WHERE LOWER(m.nome) LIKE :p ORDER BY m.nome",
                    Medico.class);
            q.setParameter("p", "%" + nomeParcial.toLowerCase() + "%");
            return q.getResultList();
        } finally {
            em.close();
        }
    }

    public List<Medico> filtrarPorNome(List<Medico> lista, String filtro) {
        if (lista == null) return new ArrayList<>();
        if (filtro == null || filtro.trim().isEmpty()) return new ArrayList<>(lista);
        String f = filtro.toLowerCase().trim();
        List<Medico> out = new ArrayList<>();
        for (Medico m : lista) {
            if (m == null) continue;
            String nome = m.getNome() != null ? m.getNome().toLowerCase() : "";
            if (nome.contains(f)) out.add(m);
        }
        return out;
    }
}
