package com.emed.dao;

import com.emed.model.UsuarioGoogleToken;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.NoResultException;
import jakarta.persistence.TypedQuery;

public class UsuarioGoogleTokenDAO {

    private final EntityManagerFactory emf;

    public UsuarioGoogleTokenDAO(EntityManagerFactory emf) {
        this.emf = emf;
    }

    public UsuarioGoogleToken buscarPorUsuarioId(Long usuarioId) {
        EntityManager em = emf.createEntityManager();
        try {
            TypedQuery<UsuarioGoogleToken> q = em.createQuery(
                    "SELECT t FROM UsuarioGoogleToken t WHERE t.usuario.idUsuario = :uid", UsuarioGoogleToken.class);
            q.setParameter("uid", usuarioId);
            return q.getSingleResult();
        } catch (NoResultException ex) {
            return null;
        } finally {
            em.close();
        }
    }

    public UsuarioGoogleToken salvar(UsuarioGoogleToken token) {
        EntityManager em = emf.createEntityManager();
        try {
            em.getTransaction().begin();
            if (token.getIdToken() == null) em.persist(token);
            else token = em.merge(token);
            em.getTransaction().commit();
            return token;
        } catch (RuntimeException ex) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw ex;
        } finally {
            em.close();
        }
    }

    public void removerPorUsuarioId(Long usuarioId) {
        EntityManager em = emf.createEntityManager();
        try {
            em.getTransaction().begin();
            TypedQuery<UsuarioGoogleToken> q = em.createQuery(
                    "SELECT t FROM UsuarioGoogleToken t WHERE t.usuario.idUsuario = :uid", UsuarioGoogleToken.class);
            q.setParameter("uid", usuarioId);
            UsuarioGoogleToken t = null;
            try { t = q.getSingleResult(); } catch (NoResultException ignored) {}
            if (t != null) em.remove(em.contains(t) ? t : em.merge(t));
            em.getTransaction().commit();
        } catch (RuntimeException ex) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw ex;
        } finally {
            em.close();
        }
    }
}
