package com.emed.service;

import com.emed.config.DBConfig;
import com.emed.dao.UsuarioDAO;
import com.emed.model.Usuario;
import com.emed.util.SenhaUtil;
import jakarta.persistence.EntityManagerFactory;

import java.util.List;

public class UsuarioService {

    private final UsuarioDAO usuarioDAO;
    private static final String SENHA_INICIAL_PADRAO = "sistemaemed";

    public UsuarioService() {
        EntityManagerFactory emf = DBConfig.criarEntityManagerFactory();
        this.usuarioDAO = new UsuarioDAO(emf);
    }

    public UsuarioService(EntityManagerFactory emf) {
        this.usuarioDAO = new UsuarioDAO(emf);
    }

    public Usuario criarUsuario(Usuario u, String senhaTemporaria) {
        if (senhaTemporaria == null || senhaTemporaria.trim().isEmpty()) {
            senhaTemporaria = SENHA_INICIAL_PADRAO;
        }
        String hash = SenhaUtil.gerarHash(senhaTemporaria);
        u.setSenhaHash(hash);
        u.setPrimeiroAcesso(Boolean.TRUE);
        u.setAtivo(Boolean.TRUE);
        return usuarioDAO.salvar(u);
    }

    public Usuario atualizarUsuario(Usuario u) {
        return usuarioDAO.salvar(u);
    }

    public String resetarSenhaParaPrimeiroAcesso(Usuario u) {
        String nova = SENHA_INICIAL_PADRAO;
        u.setSenhaHash(SenhaUtil.gerarHash(nova));
        u.setPrimeiroAcesso(Boolean.TRUE);
        usuarioDAO.salvar(u);
        return nova;
    }

    public Usuario buscarPorEmail(String email) {
        return usuarioDAO.buscarPorEmail(email);
    }

    public Usuario buscarPorId(Long id) {
        return usuarioDAO.buscarPorId(id);
    }
    public Usuario buscarPorPessoaId(Long pessoaId) {
        return usuarioDAO.buscarPorPessoaId(pessoaId);
    }

    public List<Usuario> listarTodos() {
        return usuarioDAO.listarTodos();
    }

    public void remover(Long id) {
        usuarioDAO.remover(id);
    }
}
